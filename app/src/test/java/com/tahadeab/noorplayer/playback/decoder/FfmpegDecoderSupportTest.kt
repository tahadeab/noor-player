package com.tahadeab.noorplayer.playback.decoder

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FfmpegDecoderSupportTest {

    @After
    fun tearDown() {
        FfmpegDecoderSupport.resetCacheForTests()
    }

    @Test
    fun detectsMissingRendererClass() {
        val loader = javaClass.classLoader
        assertFalse(
            FfmpegDecoderSupport.hasClass(
                "com.tahadeab.noorplayer.playback.decoder.DoesNotExistRenderer",
                loader
            )
        )
    }

    @Test
    fun detectsPresentClass() {
        assertTrue(FfmpegDecoderSupport.hasClass("java.lang.String", javaClass.classLoader))
    }

    @Test
    fun bundledFfmpegAudioRendererIsDetectedOnClasspath() {
        assertTrue(FfmpegDecoderSupport.isAvailable())
    }

    @Test
    fun isAvailableIsStableAndCached() {
        val first = FfmpegDecoderSupport.isAvailable()
        val second = FfmpegDecoderSupport.isAvailable()
        assertTrue(first)
        assertTrue(second)
    }
}
