package com.tahadeab.noorplayer

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.tahadeab.noorplayer.ui.components.AudioArtworkFetcher
import java.io.File

/**
 * Application entry point. Owns the manual DI container and configures the single Coil
 * image pipeline (local video frames + embedded audio artwork, memory/disk caches).
 */
class NoorApplication : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(): ImageLoader {
        val memoryClassMb = (getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)
            ?.memoryClass ?: 192
        // 18% of the app's available heap for decoded bitmaps, bounded sensibly for low-RAM devices.
        val memoryCacheBytes = (memoryClassMb * 1024L * 1024L * 0.18f).toLong()
            .coerceIn(8L * 1024L * 1024L, 64L * 1024L * 1024L)
        return ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
                add(AudioArtworkFetcher.Factory(this@NoorApplication))
            }
            .memoryCache {
                MemoryCache.Builder(this@NoorApplication)
                    .maxSizeBytes(memoryCacheBytes.toInt())
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, IMAGE_CACHE_DIR))
                    .maxSizeBytes(50L * 1024L * 1024L)
                    .build()
            }
            .crossfade(true)
            .build()
    }

    companion object {
        const val IMAGE_CACHE_DIR = "image_cache"
    }
}
