package com.tahadeab.noorplayer.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionUtilsTest {

    @Test
    fun normalizesPrefixesAndSuffixes() {
        assertEquals("1.2.3", VersionUtils.normalize("v1.2.3"))
        assertEquals("1.2.3", VersionUtils.normalize("V1.2.3-beta+4"))
        assertEquals("2.0", VersionUtils.normalize(" 2.0 "))
    }

    @Test
    fun comparesNumericSegments() {
        assertTrue(VersionUtils.compare("1.10.0", "1.9.9") > 0)
        assertTrue(VersionUtils.compare("1.2", "1.2.0") == 0)
        assertTrue(VersionUtils.compare("1.0.0", "1.0.1") < 0)
    }

    @Test
    fun detectsNewerReleases() {
        assertTrue(VersionUtils.isNewer("v1.1.0", "1.0.0"))
        assertFalse(VersionUtils.isNewer("v1.0.0", "1.0.0"))
        assertFalse(VersionUtils.isNewer("v0.9.9", "1.0.0"))
    }
}
