package com.tahadeab.noorplayer.util

import java.io.File

/**
 * Coordinates cache clearing for the thumbnail pipeline. Keeps the side effects injectable so the
 * behavior can be unit-tested without an Android runtime.
 */
class CacheManager(
    private val memoryCacheClear: () -> Unit,
    private val diskCacheClear: () -> Unit,
    private val legacyCacheClear: () -> Unit,
    private val cacheDir: File?
) {
    fun clear() {
        runCatching { memoryCacheClear() }
        runCatching { diskCacheClear() }
        runCatching { legacyCacheClear() }
        runCatching {
            cacheDir?.listFiles()?.forEach { it.deleteRecursively() }
        }
    }
}
