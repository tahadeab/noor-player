package com.tahadeab.noorplayer.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.tahadeab.noorplayer.data.db.MediaItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Legacy in-memory thumbnail cache retained only so existing caches can be cleared from
 * Settings. New thumbnails are handled by Coil's memory/disk caches (see NoorApplication).
 */
object ThumbnailCache {
    private val legacyCache = object : LruCache<String, Bitmap>(2 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private val cleared = AtomicBoolean(false)

    fun get(key: String): Bitmap? = legacyCache.get(key)

    fun put(key: String, bitmap: Bitmap) {
        legacyCache.put(key, bitmap)
    }

    fun clear() {
        legacyCache.evictAll()
        cleared.set(true)
    }
}

/**
 * Rounded media preview used by Home, Videos, Music and Library rows. Video frames are decoded by
 * Coil's VideoFrameDecoder; embedded audio artwork goes through [AudioArtworkFetcher] with
 * downsampling and bounded concurrency. Missing thumbnails fall back to a tonal tile with a
 * genre-appropriate icon.
 */
@Composable
fun NoorThumbnail(
    item: MediaItemEntity,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(cornerRadius)
    val source = item.thumbnailUri?.takeIf { it.isNotBlank() } ?: item.uri
    val model: Any? = when {
        source.isBlank() -> null
        item.isVideo -> source
        else -> AudioArtwork(source)
    }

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
        if (model != null) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(context)
                    .data(model)
                    .crossfade(true)
                    .build(),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { ThumbnailFallback(item) },
                error = { ThumbnailFallback(item) }
            )
        } else {
            ThumbnailFallback(item)
        }
    }
}

@Composable
private fun ThumbnailFallback(item: MediaItemEntity) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (item.isVideo) Icons.Outlined.Movie else Icons.Outlined.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
            modifier = Modifier.size(30.dp)
        )
    }
}

/**
 * Coil fetcher for embedded audio artwork. Reads MediaMetadataRetriever.embeddedPicture off the
 * main thread with bounded parallelism and downsamples with BitmapFactory.Options.inSampleSize to
 * the requested display size.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AudioArtworkFetcher private constructor(
    private val context: Context,
    private val data: AudioArtwork,
    private val options: coil.request.Options
) : coil.fetch.Fetcher {

    override suspend fun fetch(): coil.fetch.FetchResult? {
        val bytes = kotlinx.coroutines.withContext(ioDispatcher) {
            runCatching {
                val uri = Uri.parse(data.uri)
                val retriever = MediaMetadataRetriever()
                try {
                    if (uri.scheme == "content" || uri.scheme == "android.resource") {
                        retriever.setDataSource(context, uri)
                    } else {
                        retriever.setDataSource(uri.path ?: data.uri)
                    }
                    retriever.embeddedPicture
                } finally {
                    runCatching { retriever.release() }
                }
            }.getOrNull()
        } ?: return null
        if (bytes.isEmpty()) return null

        val bitmap = kotlinx.coroutines.withContext(ioDispatcher) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                val targetWidth = (options.size.width as? coil.size.Dimension.Pixels)?.px ?: 512
                val targetHeight = (options.size.height as? coil.size.Dimension.Pixels)?.px ?: 512
                var sampleSize = 1
                if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                    while (
                        (bounds.outWidth / (sampleSize * 2)) >= targetWidth &&
                        (bounds.outHeight / (sampleSize * 2)) >= targetHeight
                    ) {
                        sampleSize *= 2
                    }
                }
                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
            }.getOrNull()
        } ?: return null

        val encoded = java.io.ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 88, encoded)
        bitmap.recycle()
        val outBytes = encoded.toByteArray()
        return coil.fetch.SourceResult(
            source = coil.decode.ImageSource(
                source = okio.Buffer().write(outBytes),
                context = context
            ),
            mimeType = "image/jpeg",
            dataSource = coil.decode.DataSource.DISK
        )
    }

    class Factory(private val context: Context) : coil.fetch.Fetcher.Factory<AudioArtwork> {
        override fun create(
            data: AudioArtwork,
            options: coil.request.Options,
            imageLoader: coil.ImageLoader
        ): coil.fetch.Fetcher = AudioArtworkFetcher(context, data, options)
    }

    companion object {
        private val ioDispatcher = Dispatchers.IO.limitedParallelism(4)
    }
}

/** Stable Coil cache key/model for embedded audio artwork. */
data class AudioArtwork(val uri: String)
