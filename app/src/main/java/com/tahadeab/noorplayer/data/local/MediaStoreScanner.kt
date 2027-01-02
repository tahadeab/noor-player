package com.tahadeab.noorplayer.data.local

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import com.tahadeab.noorplayer.data.db.MediaItemEntity

/**
 * Reads the user's real video and audio files from MediaStore.
 * Nothing is fabricated: if the device has no files the result is empty.
 */
object MediaStoreScanner {

    suspend fun scanVideos(context: Context): List<MediaItemEntity>? {
        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.TITLE)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.DATE_MODIFIED)
            add(MediaStore.Video.Media.MIME_TYPE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.WIDTH)
                add(MediaStore.Video.Media.HEIGHT)
                add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Video.Media.DATA)
            }
        }.toTypedArray()

        val result = mutableListOf<MediaItemEntity>()
        val ok = runCatching {
            val cursor = context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            ) ?: error("No MediaStore cursor")
            cursor.use {
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                val titleIdx = cursor.getColumnIndex(MediaStore.Video.Media.TITLE)
                val durationIdx = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                val sizeIdx = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                val dateAddedIdx = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
                val dateModifiedIdx = cursor.getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED)
                val mimeIdx = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                val widthIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
                } else {
                    -1
                }
                val heightIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                } else {
                    -1
                }
                val bucketIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                } else {
                    @Suppress("DEPRECATION")
                    cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val displayName = nameIdx.takeIf { it >= 0 }?.let { cursor.getString(it) }.orEmpty()
                    val metaTitle = titleIdx.takeIf { it >= 0 }?.let { cursor.getString(it) }.orEmpty()
                    val cleanTitle = metaTitle.ifBlank {
                        displayName.substringBeforeLast('.').ifBlank { displayName }
                    }.ifBlank { "Video" }
                    val duration = durationIdx.takeIf { it >= 0 }?.let { cursor.getLong(it) } ?: 0L
                    val size = sizeIdx.takeIf { it >= 0 }?.let { cursor.getLong(it) } ?: 0L
                    val dateAddedSec = dateAddedIdx.takeIf { it >= 0 }?.let { cursor.getLong(it) } ?: 0L
                    val dateModifiedSec = dateModifiedIdx.takeIf { it >= 0 }?.let { cursor.getLong(it) } ?: 0L
                    val mime = mimeIdx.takeIf { it >= 0 }?.let { cursor.getString(it) }
                        ?: "video/mp4"
                    val width = widthIdx.takeIf { it >= 0 }?.let { cursor.getInt(it) } ?: 0
                    val height = heightIdx.takeIf { it >= 0 }?.let { cursor.getInt(it) } ?: 0
                    val rawFolder = bucketIdx.takeIf { it >= 0 }?.let { cursor.getString(it) }.orEmpty()
                    val folder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        rawFolder.ifBlank { "Videos" }
                    } else {
                        rawFolder.substringBeforeLast('/').substringAfterLast('/').ifBlank { "Videos" }
                    }
                    val timestamp = (if (dateModifiedSec > 0) dateModifiedSec else dateAddedSec) * 1000L

                    result += MediaItemEntity(
                        id = "local_video_$id",
                        title = cleanTitle,
                        uri = ContentUris.withAppendedId(collection, id).toString(),
                        folderName = folder,
                        durationMs = duration,
                        fileSize = size,
                        resolution = if (width > 0 && height > 0) "${width}×${height}" else "Video",
                        isVideo = true,
                        dateAdded = timestamp,
                        mimeType = mime
                    )
                }
            }
        }.isSuccess
        return if (ok) result else null
    }

    suspend fun scanAudio(context: Context): List<MediaItemEntity>? {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.DATE_MODIFIED)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.IS_MUSIC)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }
        }.toTypedArray()

        val result = mutableListOf<MediaItemEntity>()
        val ok = runCatching {
            val cursor = context.contentResolver.query(
                collection,
                projection,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0",
                null,
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
            ) ?: error("No MediaStore cursor")
            cursor.use {
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val titleIdx = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val durationIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val sizeIdx = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val dateAddedIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val dateModifiedIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
                val mimeIdx = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val albumIdx = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val artistIdx = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val bucketIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
                } else {
                    @Suppress("DEPRECATION")
                    cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val displayName = nameIdx.takeIf { it >= 0 }?.let { cursor.getString(it) }.orEmpty()
                    val metaTitle = titleIdx.takeIf { it >= 0 }?.let { cursor.getString(it) }.orEmpty()
                    val cleanTitle = metaTitle.ifBlank {
                        displayName.substringBeforeLast('.').ifBlank { displayName }
                    }.ifBlank { "Audio" }
                    val duration = durationIdx.takeIf { it >= 0 }?.let { cursor.getLong(it) } ?: 0L
                    val size = sizeIdx.takeIf { it >= 0 }?.let { cursor.getLong(it) } ?: 0L
                    val dateAddedSec = dateAddedIdx.takeIf { it >= 0 }?.let { cursor.getLong(it) } ?: 0L
                    val dateModifiedSec = dateModifiedIdx.takeIf { it >= 0 }?.let { cursor.getLong(it) } ?: 0L
                    val mime = mimeIdx.takeIf { it >= 0 }?.let { cursor.getString(it) }
                        ?: "audio/mpeg"
                    val album = albumIdx.takeIf { it >= 0 }?.let { cursor.getString(it) }.orEmpty()
                    val artist = artistIdx.takeIf { it >= 0 }?.let { cursor.getString(it) }.orEmpty()
                        .let { if (it.equals("<unknown>", ignoreCase = true)) "" else it }
                    val rawFolder = bucketIdx.takeIf { it >= 0 }?.let { cursor.getString(it) }.orEmpty()
                    val folder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        rawFolder.ifBlank { album.ifBlank { "Music" } }
                    } else {
                        rawFolder.substringBeforeLast('/').substringAfterLast('/').ifBlank { album.ifBlank { "Music" } }
                    }
                    val timestamp = (if (dateModifiedSec > 0) dateModifiedSec else dateAddedSec) * 1000L
                    val format = mime.substringAfter('/', "audio").substringBefore(';').uppercase()

                    result += MediaItemEntity(
                        id = "local_audio_$id",
                        title = cleanTitle,
                        uri = ContentUris.withAppendedId(collection, id).toString(),
                        folderName = folder,
                        durationMs = duration,
                        fileSize = size,
                        resolution = format,
                        isVideo = false,
                        dateAdded = timestamp,
                        mimeType = mime,
                        artist = artist,
                        album = album
                    )
                }
            }
        }.isSuccess
        return if (ok) result else null
    }
}
