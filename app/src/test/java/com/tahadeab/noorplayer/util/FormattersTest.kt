package com.tahadeab.noorplayer.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class FormattersTest {

    @Test
    fun isolateLtrWrapsNonBlankWithUnicodeIsolates() {
        val wrapped = Formatters.isolateLtr("14.9 MB")
        assertEquals("\u206614.9 MB\u2069", wrapped)
        assertTrue(wrapped.startsWith(Formatters.LRI))
        assertTrue(wrapped.endsWith(Formatters.PDI))
    }

    @Test
    fun isolateLtrLeavesEmptyStringUntouched() {
        assertEquals("", Formatters.isolateLtr(""))
    }

    @Test
    fun formatFileSizeUsesBinaryUnits() {
        assertEquals("14.9 MB", Formatters.formatFileSize(15_620_000L))
        assertEquals("1.20 GB", Formatters.formatFileSize(1_288_490_189L))
        assertEquals("512.0 KB", Formatters.formatFileSize(524_288L))
        assertEquals("512 B", Formatters.formatFileSize(512L))
        assertEquals("0 B", Formatters.formatFileSize(0L))
    }

    @Test
    fun qualityLabelMapsCommonResolutions() {
        assertEquals("4K", Formatters.qualityLabel("3840x2160"))
        assertEquals("4K", Formatters.qualityLabel("3840×2160"))
        assertEquals("2K", Formatters.qualityLabel("2560x1440"))
        assertEquals("FHD", Formatters.qualityLabel("1920x1080"))
        assertEquals("FHD", Formatters.qualityLabel("1080x2320"))
        assertEquals("HD", Formatters.qualityLabel("1280x720"))
        assertEquals("HD", Formatters.qualityLabel("720x1280"))
        assertEquals("SD", Formatters.qualityLabel("640x360"))
        assertEquals("", Formatters.qualityLabel(""))
        assertEquals("", Formatters.qualityLabel("Unknown"))
    }

    @Test
    fun formatDimensionsNormalizesSeparator() {
        assertEquals("1080×2320", Formatters.formatDimensions("1080x2320"))
        assertEquals("not-a-size", Formatters.formatDimensions("not-a-size"))
    }

    @Test
    fun formatDurationUsesWesternDigitsUnderUsLocale() {
        withDefaultLocale(Locale.US) {
            assertEquals("03:26", Formatters.formatDuration(206_000L))
            assertEquals("01:02:03", Formatters.formatDuration(3_723_000L))
            assertEquals("00:00", Formatters.formatDuration(0L))
            assertEquals("00:00", Formatters.formatDuration(-500L))
        }
    }

    @Test
    fun formatDurationUsesWesternDigitsUnderArabicLocale() {
        withDefaultLocale(Locale("ar")) {
            assertEquals("13:43", Formatters.formatDuration(823_000L))
            assertEquals("01:02:03", Formatters.formatDuration(3_723_000L))
        }
    }

    private fun withDefaultLocale(locale: Locale, block: () -> Unit) {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(locale)
            block()
        } finally {
            Locale.setDefault(previous)
        }
    }
}
