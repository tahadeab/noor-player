package com.tahadeab.noorplayer.playback.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {
    @Test
    fun parsesTimestampsMetadataAndOffset() {
        val doc = LrcParser.parse(
            """
            [ti:قصيدة]
            [ar:فنان]
            [offset:500]
            [00:01.50]First line
            [00:12.05][01:02.5]Repeated line
            [01:30]Last
            invalid line
            """.trimIndent()
        )
        assertEquals("قصيدة", doc.title)
        assertEquals("فنان", doc.artist)
        assertEquals(500L, doc.offsetMs)
        assertEquals(4, doc.lines.size)
        assertEquals(1500L, doc.lines[0].timeMs)
        assertEquals("First line", doc.lines[0].text)
        assertEquals(12050L, doc.lines[1].timeMs)
        assertEquals(62500L, doc.lines[2].timeMs)
        assertEquals("Repeated line", doc.lines[2].text)
        assertEquals(90000L, doc.lines[3].timeMs)
    }

    @Test
    fun activeLineIndexRespectsOffset() {
        val doc = LrcParser.parse("[00:10.00]A\n[00:20.00]B")
        assertEquals(-1, doc.activeLineIndex(9_000L))
        assertEquals(0, doc.activeLineIndex(10_000L))
        assertEquals(0, doc.activeLineIndex(19_999L))
        assertEquals(1, doc.activeLineIndex(20_000L))
        val shifted = doc.copy(offsetMs = 2_000L)
        assertEquals(-1, shifted.activeLineIndex(11_000L))
        assertEquals(0, shifted.activeLineIndex(12_000L))
    }

    @Test
    fun emptyContentProducesNoLines() {
        val doc = LrcParser.parse("[ti:Title]\nplain text")
        assertTrue(doc.lines.isEmpty())
        assertEquals(-1, doc.activeLineIndex(1_000L))
    }
}
