package com.tahadeab.noorplayer.security

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.tahadeab.noorplayer.data.db.AppDatabase
import java.io.FileNotFoundException

/**
 * Read-only content provider that streams decrypted vault bytes to the in-app player.
 * Not exported: no other application can query it. No plaintext temp file is created.
 */
class VaultContentProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String {
        val id = uri.lastPathSegment ?: return "application/octet-stream"
        val ctx = context ?: return "application/octet-stream"
        return runCatching {
            AppDatabase.getInstance(ctx).mediaDao().getVaultEntryByIdSync(id)?.mimeType
        }.getOrNull() ?: "application/octet-stream"
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val ctx = context ?: throw FileNotFoundException("No context")
        val id = uri.lastPathSegment ?: throw FileNotFoundException("Missing vault id")
        val entry = AppDatabase.getInstance(ctx).mediaDao().getVaultEntryByIdSync(id)
            ?: throw FileNotFoundException("Unknown vault entry")
        if (!"r".equals(mode, true)) throw SecurityException("Vault is read-only")
        val store = VaultStore(ctx)
        if (!store.exists(id)) throw FileNotFoundException("Missing vault file")
        val pipe = ParcelFileDescriptor.createPipe()
        val readEnd = pipe[0]
        val writeEnd = pipe[1]
        Thread {
            try {
                ParcelFileDescriptor.AutoCloseOutputStream(writeEnd).use { out ->
                    store.decryptTo(id, out)
                }
            } catch (_: Throwable) {
                runCatching { writeEnd.close() }
            }
        }.apply { name = "noor-vault-stream"; isDaemon = true }.start()
        return readEnd
    }

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor {
        val ctx = context ?: throw FileNotFoundException("No context")
        val id = uri.lastPathSegment ?: throw FileNotFoundException("Missing vault id")
        val entry = AppDatabase.getInstance(ctx).mediaDao().getVaultEntryByIdSync(id)
            ?: throw FileNotFoundException("Unknown vault entry")
        val pfd = openFile(uri, mode)
        return AssetFileDescriptor(pfd, 0, entry.sizeBytes)
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
