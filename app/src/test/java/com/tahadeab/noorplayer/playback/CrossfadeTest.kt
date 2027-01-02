package com.tahadeab.noorplayer.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class CrossfadeTest {

    @Test
    fun offKeepsFullVolumeForGaplessPlayback() {
        assertEquals(0, CrossfadeOptions.DEFAULT_SECONDS)
        assertEquals(1f, CrossfadeOptions.gain(0, 1_000L, 2_000L, 0L), 0.0001f)
        assertEquals(1f, CrossfadeOptions.gain(0, 1_999L, 2_000L, 0L), 0.0001f)
    }

    @Test
    fun sanitizesUnsupportedDurations() {
        assertEquals(listOf(0, 2, 4, 6, 8, 12), CrossfadeOptions.DURATIONS_SECONDS)
        assertEquals(0, CrossfadeOptions.sanitize(-3))
        assertEquals(0, CrossfadeOptions.sanitize(5))
        assertEquals(12, CrossfadeOptions.sanitize(12))
        assertEquals(4, CrossfadeOptions.sanitize(4))
    }

    @Test
    fun fadesOutAtTrackEndAndInAtTrackStart() {
        // 4s crossfade, fully inside the track.
        assertEquals(1f, CrossfadeOptions.gain(4, 10_000L, 60_000L, 10_000L), 0.0001f)
        // 2s before the end -> halfway through fade-out.
        assertEquals(0.5f, CrossfadeOptions.gain(4, 58_000L, 60_000L, 10_000L), 0.0001f)
        // 2s after transition start -> halfway through fade-in.
        assertEquals(0.5f, CrossfadeOptions.gain(4, 10_000L, 60_000L, 2_000L), 0.0001f)
        // Gain never drops below the floor.
        assertEquals(0.05f, CrossfadeOptions.gain(4, 59_999L, 60_000L, 0L), 0.0001f)
        // Unknown duration still ramps in.
        assertEquals(1f, CrossfadeOptions.gain(4, 0L, 0L, 5_000L), 0.0001f)
    }
}
