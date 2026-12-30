package com.tahadeab.noorplayer.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class TimelinePreviewCacheTest {
    @Test
    fun quantizesToQuarterSecondBuckets() {
        assertEquals(0L, quantizePreviewTime(-500L))
        assertEquals(0L, quantizePreviewTime(249L))
        assertEquals(250L, quantizePreviewTime(250L))
        assertEquals(250L, quantizePreviewTime(499L))
        assertEquals(15_000L, quantizePreviewTime(15_100L))
    }
}
