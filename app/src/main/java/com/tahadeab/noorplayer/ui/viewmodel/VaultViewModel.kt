package com.tahadeab.noorplayer.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tahadeab.noorplayer.data.db.AppSettingsEntity
import com.tahadeab.noorplayer.data.db.MediaItemEntity
import com.tahadeab.noorplayer.data.db.VaultEntryEntity
import com.tahadeab.noorplayer.data.repository.MediaRepository
import com.tahadeab.noorplayer.security.PinCheck
import com.tahadeab.noorplayer.security.VaultRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Shared unlocked-session flag so Player can guard vault media playback. */
class VaultSession {
    val isUnlocked = MutableStateFlow(false)
}

/**
 * Owns private-vault state: PIN/biometric auth, lock/unlock, vault entries, encrypted
 * import/export/delete and legacy hidden-item migration.
 */
class VaultViewModel(
    application: Application,
    private val repository: MediaRepository,
    private val vaultRepository: VaultRepository,
    private val vaultSession: VaultSession
) : AndroidViewModel(application) {

    private var latestSettings: AppSettingsEntity? = null
    private val appSettings = repository.appSettings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _vaultMessage = MutableStateFlow<String?>(null)
    val vaultMessage: StateFlow<String?> = _vaultMessage.asStateFlow()

    private val _pendingVaultOriginalDelete = MutableStateFlow<MediaItemEntity?>(null)
    val pendingVaultOriginalDelete: StateFlow<MediaItemEntity?> = _pendingVaultOriginalDelete.asStateFlow()
    private var pendingVaultEntryId: String? = null

    private val _showVaultPinDialog = MutableStateFlow(false)
    val showVaultPinDialog: StateFlow<Boolean> = _showVaultPinDialog.asStateFlow()

    val isVaultUnlocked: StateFlow<Boolean> = vaultSession.isUnlocked

    val hasVaultPin: StateFlow<Boolean> = repository.appSettings
        .map { vaultRepository.isPinConfigured(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val vaultEntries: StateFlow<List<VaultEntryEntity>> = vaultRepository.entries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Legacy hidden items (pre-v1.5 flag) kept visible as a migration list. */
    val vaultMedia: StateFlow<List<MediaItemEntity>> = repository.vaultMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Saves an encrypted copy; the original is untouched until the user confirms. */
    fun moveToVault(item: MediaItemEntity) {
        viewModelScope.launch {
            val uri = runCatching { Uri.parse(item.uri) }.getOrNull()
            if (uri == null) {
                _vaultMessage.value = "Cannot read this item"
                return@launch
            }
            _vaultMessage.value = null
            val result = vaultRepository.importFromUri(
                sourceUri = uri,
                title = item.title,
                mimeType = item.mimeType,
                durationMs = item.durationMs,
                isVideo = item.isVideo,
                displayName = item.title
            )
            result.onSuccess { entry ->
                pendingVaultEntryId = entry.id
                _pendingVaultOriginalDelete.value = item
            }.onFailure {
                _vaultMessage.value = "Vault import failed: ${it.message ?: "unknown error"}"
            }
        }
    }

    fun migrateLegacyHidden(item: MediaItemEntity) {
        viewModelScope.launch {
            val result = vaultRepository.importLegacyHidden(item)
            result.onSuccess { entry ->
                pendingVaultEntryId = entry.id
                _pendingVaultOriginalDelete.value = item
            }.onFailure {
                _vaultMessage.value = "Vault migration failed: ${it.message ?: "unknown error"}"
            }
        }
    }

    fun dismissVaultOriginalDelete() {
        val item = _pendingVaultOriginalDelete.value
        _pendingVaultOriginalDelete.value = null
        pendingVaultEntryId = null
        // If a legacy hidden item was migrated and the user keeps the original, it becomes visible again.
        if (item != null && item.isHiddenInVault) {
            viewModelScope.launch { repository.toggleVaultHidden(item.id, false) }
        }
    }

    /** Returns the original item plus the pending vault entry id so the library can delete it. */
    fun takeVaultOriginalDelete(): Pair<MediaItemEntity, String?>? {
        val item = _pendingVaultOriginalDelete.value ?: return null
        val entryId = pendingVaultEntryId
        _pendingVaultOriginalDelete.value = null
        pendingVaultEntryId = null
        return item to entryId
    }

    /** Restores a vault entry as a decrypted copy in the app's external Movies/Music folder. */
    fun exportVaultEntry(entry: VaultEntryEntity) {
        viewModelScope.launch {
            val base = getApplication<Application>().getExternalFilesDir(if (entry.isVideo) "Movies" else "Music")
            if (base == null) {
                _vaultMessage.value = "External storage unavailable"
                return@launch
            }
            val dir = java.io.File(base, "NoorExports").apply { mkdirs() }
            val outFile = java.io.File(dir, entry.fileName.ifBlank { entry.title })
            val ok = outFile.outputStream().use { out -> vaultRepository.exportTo(entry, out) }
            if (ok) {
                _vaultMessage.value = "Exported to ${outFile.absolutePath}"
            } else {
                outFile.delete()
                _vaultMessage.value = "Export failed"
            }
        }
    }

    fun deleteVaultEntry(
        entry: VaultEntryEntity,
        deleteEncryptedFile: Boolean = true,
        onEntryDeleted: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            vaultRepository.deleteEntry(entry.id, deleteEncryptedFile)
            onEntryDeleted("vault_${entry.id}")
        }
    }

    fun clearVaultMessage() { _vaultMessage.value = null }

    /** Returns a PinCheck synchronously; on success the vault session is unlocked. */
    fun attemptUnlockVault(pin: String): PinCheck {
        val settings = latestSettings ?: appSettings.value
        val check = vaultRepository.verifyPin(settings, pin)
        if (check is PinCheck.Ok) {
            vaultSession.isUnlocked.value = true
            _showVaultPinDialog.value = false
        }
        return check
    }

    fun createVaultPin(pin: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val settings = latestSettings ?: repository.appSettings.filterNotNull().first()
            val ok = vaultRepository.createPin(settings, pin)
            if (ok) {
                latestSettings = settings.copy(vaultPin = "", vaultPinSalt = "", vaultPinHash = "set")
                vaultSession.isUnlocked.value = true
                _showVaultPinDialog.value = false
            }
            onDone(ok)
        }
    }

    fun lockVault() {
        vaultSession.isUnlocked.value = false
    }

    fun setVaultBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val current = latestSettings ?: repository.appSettings.filterNotNull().first()
            val updated = current.copy(vaultBiometricEnabled = enabled)
            latestSettings = updated
            repository.updateSettings(updated)
        }
    }

    fun unlockVaultWithBiometric() {
        vaultSession.isUnlocked.value = true
        _showVaultPinDialog.value = false
    }

    fun openVaultPinDialog() { _showVaultPinDialog.value = true }
    fun closeVaultPinDialog() { _showVaultPinDialog.value = false }

    fun unhideLegacyItem(item: MediaItemEntity) {
        viewModelScope.launch { repository.toggleVaultHidden(item.id, false) }
    }

    init {
        viewModelScope.launch {
            repository.appSettings.filterNotNull().collect { settings ->
                latestSettings = settings
            }
        }
    }
}
