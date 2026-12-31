package com.tahadeab.noorplayer.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tahadeab.noorplayer.data.db.MediaItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Small in-memory thumbnail cache. Thumbnails are generated locally from the user's own media
 * (MediaStore thumbnail or a single decoded frame); nothing is written to disk or uploaded.
 */
object ThumbnailCache {
    private val cache = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun get(key: String): Bitmap? = cache.get(key)

    fun put(key: String, bitmap: Bitmap) {
        cache.put(key, bitmap)
    }

    fun clear() = cache.evictAll()
}

private fun loadVideoFrame(context: Context, uriString: String): Bitmap? {
    val uri = Uri.parse(uriString)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        runCatching {
            return context.contentResolver.loadThumbnail(uri, Size(480, 270), null)
        }
    }
    runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            if (uri.scheme == "content" || uri.scheme == "android.resource") {
                retriever.setDataSource(context, uri)
            } else {
                retriever.setDataSource(uri.path ?: uriString)
            }
            return retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } finally {
            runCatching { retriever.release() }
        }
    }
    return null
}

/** Loads a local video frame (or cover art for audio) off the main thread with memory caching. */
@Composable
fun rememberMediaThumbnail(item: MediaItemEntity): ImageBitmap? {
    val context = LocalContext.current
    val key = item.thumbnailUri ?: item.uri
    val state by produceState<ImageBitmap?>(
        initialValue = ThumbnailCache.get(key)?.asImageBitmap(),
        key1 = key,
        key2 = item.isVideo
    ) {
        if (value != null) return@produceState
        val bitmap = withContext(Dispatchers.IO) {
            val source = item.thumbnailUri ?: item.uri
            if (item.isVideo) {
                loadVideoFrame(context, source)
            } else {
                runCatching {
                    val uri = Uri.parse(source)
                    val retriever = MediaMetadataRetriever()
                    try {
                        if (uri.scheme == "content") retriever.setDataSource(context, uri)
                        else retriever.setDataSource(uri.path ?: source)
                        retriever.embeddedPicture?.let { bytes ->
                            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        }
                    } finally {
                        runCatching { retriever.release() }
                    }
                }.getOrNull()
            }
        }
        if (bitmap != null) {
            ThumbnailCache.put(key, bitmap)
            value = bitmap.asImageBitmap()
        }
    }
    return state
}

/**
 * Rounded media preview used by Home, Videos, Music and Library rows. Falls back to a calm
 * tonal tile with a genre-appropriate icon while the frame loads or when it is unavailable.
 */
@Composable
fun NoorThumbnail(
    item: MediaItemEntity,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp
) {
    val shape = RoundedCornerShape(cornerRadius)
    val bitmap = rememberMediaThumbnail(item)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.surfaceContainer
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = if (item.isVideo) Icons.Outlined.Movie else Icons.Outlined.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                modifier = Modifier.size(30.dp)
            )
        }
    }
}
