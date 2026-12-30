package com.tahadeab.noorplayer.playback

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lazily extracts seek-bar preview frames for a single media item.
 *
 * Frames are decoded on [Dispatchers.IO] with [MediaMetadataRetriever] and kept in a small
 * in-memory LRU cache; nothing is written to disk. Any failure (unsupported container, DRM,
 * live stream) simply returns null so the player falls back to the time label alone.
 */
fun quantizePreviewTime(positionMs: Long): Long = (positionMs.coerceAtLeast(0L) / 250L) * 250L

class TimelinePreviewCache(
    private val context: Context,
    private val uri: String,
    maxFrames: Int = 24
) {
    private val cache = object : LruCache<Long, Bitmap>(maxFrames) {
        override fun sizeOf(key: Long, value: Bitmap): Int = 1
    }

    private val retriever: MediaMetadataRetriever? by lazy {
        runCatching {
            MediaMetadataRetriever().apply {
                setDataSource(context, Uri.parse(uri))
            }
        }.getOrNull()
    }

    /** Returns a frame near [positionMs], or null when previews are not available. */
    suspend fun frameAt(positionMs: Long): Bitmap? = withContext(Dispatchers.IO) {
        if (positionMs < 0 || uri.startsWith("rtsp", true) || uri.startsWith("rtmp", true)) return@withContext null
        // Quantise to 250 ms buckets so scrubbing reuses cached frames.
        val bucket = quantizePreviewTime(positionMs)
        cache.get(bucket)?.let { return@withContext it }
        val r = retriever ?: return@withContext null
        runCatching {
            r.getFrameAtTime(bucket * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }.getOrNull()?.also { cache.put(bucket, it) }
    }

    fun release() {
        runCatching { retriever?.release() }
        cache.evictAll()
    }
}
