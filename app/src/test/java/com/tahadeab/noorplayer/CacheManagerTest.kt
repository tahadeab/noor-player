package com.tahadeab.noorplayer

import com.tahadeab.noorplayer.util.CacheManager

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class CacheManagerTest {

    @Test
    fun clearInvokesAllThreeCacheLayers() {
        var memory = 0
        var disk = 0
        var legacy = 0
        val manager = CacheManager(
            memoryCacheClear = { memory++ },
            diskCacheClear = { disk++ },
            legacyCacheClear = { legacy++ },
            cacheDir = null
        )
        manager.clear()
        assertTrue(memory == 1 && disk == 1 && legacy == 1)
    }

    @Test
    fun clearDeletesCacheDirectoryContentsAndKeepsGoingAfterFailure() {
        val dir = Files.createTempDirectory("noor-cache-test").toFile()
        val nested = File(dir, "image_cache").apply { mkdirs() }
        val nestedFile = File(nested, "thumb.jpg").apply { writeText("x") }
        val topFile = File(dir, "audio.bin").apply { writeText("y") }

        var legacyCalled = false
        val manager = CacheManager(
            memoryCacheClear = { error("memory cache failure") },
            diskCacheClear = {},
            legacyCacheClear = { legacyCalled = true },
            cacheDir = dir
        )
        manager.clear()

        assertTrue(legacyCalled)
        assertFalse(nestedFile.exists())
        assertFalse(nested.exists())
        assertFalse(topFile.exists())
        assertTrue(dir.exists())
        dir.deleteRecursively()
    }

    @Test
    fun clearDoesNotThrowWhenCacheDirMissing() {
        val manager = CacheManager(
            memoryCacheClear = {},
            diskCacheClear = {},
            legacyCacheClear = {},
            cacheDir = File("does-not-exist-${System.nanoTime()}")
        )
        manager.clear()
    }
}
