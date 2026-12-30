package com.tahadeab.noorplayer.security

import android.app.PendingIntent
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore

/**
 * Safe media deletion: on Android 11+ we always route through MediaStore.deleteRequest so the
 * system shows a confirmation dialog and the app never removes files it does not own silently.
 * The database is only updated after the caller confirms success.
 */
object MediaDeleter {
    fun isLocalMediaUri(uri: String): Boolean =
        uri.startsWith("content://media/") || uri.startsWith("file://")

    fun createDeleteRequest(context: Context, uris: List<Uri>): IntentSender? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && uris.isNotEmpty()) {
            return runCatching {
                MediaStore.createDeleteRequest(context.contentResolver, uris).intentSender
            }.getOrNull()
        }
        return null
    }

    /** Used on Android 10 and below (no system delete dialog) and as fallback. */
    fun deleteDirect(context: Context, uri: Uri): Boolean = runCatching {
        val rows = context.contentResolver.delete(uri, null, null)
        rows > 0
    }.getOrDefault(false)
}
