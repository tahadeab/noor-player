package com.tahadeab.noorplayer.security

import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore

/**
 * Best-effort MediaStore metadata sync for user-edited audio tags. On Android 11+ files that the
 * app does not own require the system write confirmation (MediaStore.createWriteRequest); the
 * dialog is launched by the caller and [apply] runs after the user approves.
 */
/** A MediaStore write request waiting for the user's system confirmation. */
data class PendingMediaTagSync(
    val uriString: String,
    val title: String,
    val artist: String,
    val album: String,
    val sender: IntentSender
)

object MediaTagSync {

    fun canSync(uriString: String): Boolean = uriString.startsWith("content://media/")

    fun values(title: String, artist: String, album: String): ContentValues = ContentValues().apply {
        put(MediaStore.Audio.Media.TITLE, title)
        put(MediaStore.Audio.Media.DISPLAY_NAME, title)
        put(MediaStore.Audio.Media.ARTIST, artist)
        put(MediaStore.Audio.Media.ALBUM, album)
    }

    /** Directly updates MediaStore; works when the app already has write access to the row. */
    fun applyDirect(context: Context, uriString: String, title: String, artist: String, album: String): Boolean {
        if (!canSync(uriString)) return false
        return runCatching {
            val uri = Uri.parse(uriString)
            context.contentResolver.update(uri, values(title, artist, album), null, null) > 0
        }.getOrDefault(false)
    }

    fun createWriteRequest(context: Context, uriString: String): IntentSender? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || !canSync(uriString)) return null
        return runCatching {
            MediaStore.createWriteRequest(
                context.contentResolver,
                listOf(Uri.parse(uriString))
            ).intentSender
        }.getOrNull()
    }
}
