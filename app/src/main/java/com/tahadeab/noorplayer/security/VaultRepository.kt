package com.tahadeab.noorplayer.security

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tahadeab.noorplayer.data.db.AppDatabase
import com.tahadeab.noorplayer.data.db.AppSettingsEntity
import com.tahadeab.noorplayer.data.db.VaultEntryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.OutputStream

sealed interface PinCheck {
    data object Ok : PinCheck
    data class Wrong(val remainingAttempts: Int) : PinCheck
    data class LockedOut(val remainingMs: Long) : PinCheck
    data object NotConfigured : PinCheck
}

class VaultRepository(private val context: Context) {
    private val dao = AppDatabase.getInstance(context).mediaDao()
    val store = VaultStore(context)
    private val prefs = context.getSharedPreferences("noor_vault_auth", Context.MODE_PRIVATE)

    val entries: Flow<List<VaultEntryEntity>> = dao.getVaultEntries()

    /** Migrates a legacy plaintext PIN to a salted PBKDF2 hash, then clears the plaintext column. */
    suspend fun migrateLegacyPinIfNeeded(settings: AppSettingsEntity): AppSettingsEntity {
        if (settings.vaultPin.isNotBlank() && settings.vaultPinHash.isBlank()) {
            val salt = VaultAuth.newSalt()
            val hash = VaultAuth.derive(settings.vaultPin, salt)
            val updated = settings.copy(vaultPin = "", vaultPinSalt = salt, vaultPinHash = hash)
            dao.insertOrUpdateSettings(updated)
            return updated
        }
        if (settings.vaultPin.isNotBlank()) {
            val updated = settings.copy(vaultPin = "")
            dao.insertOrUpdateSettings(updated)
            return updated
        }
        return settings
    }

    fun isPinConfigured(settings: AppSettingsEntity?): Boolean =
        settings != null && settings.vaultPinHash.isNotBlank() && settings.vaultPinSalt.isNotBlank()

    suspend fun createPin(settings: AppSettingsEntity, pin: String): Boolean {
        if (!VaultAuth.isValidPin(pin)) return false
        val salt = VaultAuth.newSalt()
        val hash = VaultAuth.derive(pin, salt)
        dao.insertOrUpdateSettings(
            settings.copy(vaultPin = "", vaultPinSalt = salt, vaultPinHash = hash)
        )
        clearFailures()
        return true
    }

    fun verifyPin(settings: AppSettingsEntity?, pin: String): PinCheck {
        if (!isPinConfigured(settings)) return PinCheck.NotConfigured
        val now = System.currentTimeMillis()
        val lockUntil = prefs.getLong(KEY_LOCK_UNTIL, 0L)
        if (now < lockUntil) return PinCheck.LockedOut(lockUntil - now)
        val ok = settings != null && VaultAuth.verify(pin, settings.vaultPinSalt, settings.vaultPinHash)
        if (ok) {
            clearFailures()
            return PinCheck.Ok
        }
        val failures = prefs.getInt(KEY_FAILURES, 0) + 1
        val maxAttempts = 5
        if (failures >= maxAttempts) {
            val exponent = ((failures - maxAttempts) / 3).coerceIn(0, 4)
            val lockMs = 30_000L shl exponent
            prefs.edit()
                .putInt(KEY_FAILURES, 0)
                .putLong(KEY_LOCK_UNTIL, now + lockMs)
                .apply()
            return PinCheck.LockedOut(lockMs)
        }
        prefs.edit().putInt(KEY_FAILURES, failures).apply()
        return PinCheck.Wrong(maxAttempts - failures)
    }

    private fun clearFailures() {
        prefs.edit().remove(KEY_FAILURES).remove(KEY_LOCK_UNTIL).apply()
    }

    /**
     * Encrypts a copy of the source into the vault, verifies the encrypted copy by decrypting
     * and comparing size + SHA-256, and only then commits the vault metadata row.
     */
    suspend fun importFromUri(
        sourceUri: Uri,
        title: String,
        mimeType: String,
        durationMs: Long,
        isVideo: Boolean,
        displayName: String? = null
    ): Result<VaultEntryEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val id = store.newId()
            val resolvedName = displayName ?: queryDisplayName(sourceUri) ?: "$title.bin"
            val input = resolver.openInputStream(sourceUri) ?: error("Cannot open source file")
            val written = input.use { store.encryptFrom(it, id) }
            val verified = store.verify(id, written.sizeBytes, written.sha256)
            if (!verified) {
                store.delete(id)
                error("Encrypted copy failed verification")
            }
            val entry = VaultEntryEntity(
                id = id,
                title = title,
                mimeType = mimeType.ifBlank { "application/octet-stream" },
                fileName = resolvedName,
                sizeBytes = written.sizeBytes,
                durationMs = durationMs,
                isVideo = isVideo,
                originalUri = sourceUri.toString(),
                sha256 = written.sha256
            )
            runCatching { dao.insertVaultEntry(entry) }.onFailure { store.delete(id) }.getOrThrow()
            entry
        }
    }

    suspend fun exportTo(entry: VaultEntryEntity, destination: OutputStream): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            store.decryptTo(entry.id, destination)
            destination.flush()
            true
        }.getOrDefault(false)
    }

    suspend fun deleteEntry(id: String, deleteEncryptedFile: Boolean) = withContext(Dispatchers.IO) {
        dao.deleteVaultEntryById(id)
        if (deleteEncryptedFile) store.delete(id)
    }

    suspend fun markOriginalDeleted(id: String) = withContext(Dispatchers.IO) {
        dao.setVaultOriginalDeleted(id, true)
    }

    suspend fun getEntry(id: String): VaultEntryEntity? = withContext(Dispatchers.IO) {
        dao.getVaultEntryById(id)
    }

    suspend fun importLegacyHidden(item: com.tahadeab.noorplayer.data.db.MediaItemEntity): Result<VaultEntryEntity> {
        val uri = runCatching { Uri.parse(item.uri) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Invalid URI"))
        return importFromUri(
            sourceUri = uri,
            title = item.title,
            mimeType = item.mimeType,
            durationMs = item.durationMs,
            isVideo = item.isVideo,
            displayName = item.title
        )
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    companion object {
        private const val KEY_FAILURES = "failed_attempts"
        private const val KEY_LOCK_UNTIL = "lock_until_ms"
    }
}
