package com.tahadeab.noorplayer.playback.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.Charset

class SubtitleParserTest {

    @Test
    fun parsesSrtWithBomAndCrlf() {
        val srt = "\uFEFF1\r\n00:00:01,000 --> 00:00:03,500\r\nمرحبا Hello\r\n\r\n2\r\n00:00:04,000 --> 00:00:05,000\r\nSecond line\r\n"
        val lines = SubtitleParser.parse(srt, "movie.srt")
        assertEquals(2, lines.size)
        assertEquals(1000L, lines[0].startTimeMs)
        assertEquals(3500L, lines[0].endTimeMs)
        assertEquals("مرحبا Hello", lines[0].text)
        assertEquals(4000L, lines[1].startTimeMs)
    }

    @Test
    fun malformedBlocksAreSkippedWithoutCrashing() {
        val srt = "garbage\n\n1\nnot a timestamp\ntext\n\n2\n00:00:02,000 --> 00:00:01,000\nreversed\n\n3\n00:00:06,000 --> 00:00:07,000\nok"
        val lines = SubtitleParser.parseSrt(srt)
        assertEquals(1, lines.size)
        assertEquals("ok", lines[0].text)
    }

    @Test
    fun parsesWebVttCueSettingsAndTags() {
        val vtt = "WEBVTT\n\nNOTE comment\n\ncue-1\n00:01.000 --> 00:03.500 align:start\n<v Speaker>Hello &amp; welcome</v>\n"
        val lines = SubtitleParser.parseVtt(vtt)
        assertEquals(1, lines.size)
        assertEquals(1000L, lines[0].startTimeMs)
        assertEquals(3500L, lines[0].endTimeMs)
        assertEquals("Hello & welcome", lines[0].text)
    }

    @Test
    fun parsesAssDialogueAndStripsOverrideTags() {
        val ass = """
            [Script Info]
            Title: test
            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:01.20,0:00:03.40,Default,,0,0,0,,{\pos(10,10)}مرحبا\Nالعالم
        """.trimIndent()
        val lines = SubtitleParser.parseAss(ass)
        assertEquals(1, lines.size)
        assertEquals(1200L, lines[0].startTimeMs)
        assertEquals(3400L, lines[0].endTimeMs)
        assertEquals("مرحبا\nالعالم", lines[0].text)
    }

    @Test
    fun decodesWindows1256ArabicSubtitles() {
        val charset = Charset.forName("windows-1256")
        val arabic = "1\n00:00:01,000 --> 00:00:02,000\nمرحبا بالعالم\n"
        val bytes = arabic.toByteArray(charset)
        val decoded = SubtitleParser.decodeBytes(bytes)
        val lines = SubtitleParser.parse(decoded, "ar.srt")
        assertEquals(1, lines.size)
        assertEquals("مرحبا بالعالم", lines[0].text)
    }

    @Test
    fun roundTripsSrtAndVttExport() {
        val lines = SubtitleParser.parseSrt("1\n00:00:01,000 --> 00:00:02,000\nHello\n")
        val srt = SubtitleParser.toSrt(lines)
        assertTrue(srt.contains("00:00:01,000 --> 00:00:02,000"))
        val vtt = SubtitleParser.toVtt(lines)
        assertTrue(vtt.startsWith("WEBVTT"))
        assertEquals(1, SubtitleParser.parseVtt(vtt).size)
    }

    @Test
    fun exportsAndReparsesSrtAndVtt() {
        val lines = listOf(
            com.tahadeab.noorplayer.data.model.SrtLine(1000L, 3500L, "مرحبا بالعالم"),
            com.tahadeab.noorplayer.data.model.SrtLine(4000L, 6000L, "Second line")
        )
        val srt = SubtitleParser.toSrt(lines)
        assertTrue(srt.contains("00:00:01,000 --> 00:00:03,500"))
        val reparsedSrt = SubtitleParser.parseSrt(srt)
        assertEquals(2, reparsedSrt.size)
        assertEquals("مرحبا بالعالم", reparsedSrt[0].text)
        assertEquals(4000L, reparsedSrt[1].startTimeMs)
        val vtt = SubtitleParser.toVtt(lines)
        assertTrue(vtt.startsWith("WEBVTT"))
        val reparsedVtt = SubtitleParser.parseVtt(vtt)
        assertEquals(2, reparsedVtt.size)
        assertEquals("Second line", reparsedVtt[1].text)
    }
}
