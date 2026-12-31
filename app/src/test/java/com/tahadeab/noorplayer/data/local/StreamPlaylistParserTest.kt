package com.tahadeab.noorplayer.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamPlaylistParserTest {
    @Test
    fun parsesExtinfTitleAndFallback() {
        val m3u = """
            #EXTM3U
            #EXTINF:-1 tvg-name="Alt",Channel One
            https://example.com/one.m3u8
            #EXTINF:-1 tvg-name="Alt Name",
            http://localhost:8080/live
            #EXTINF:-1 rtsp,RTSP Cam
            rtsp://192.168.1.10/stream
            #EXTINF:-1,Dropped
            not-a-url
            #comment
            https://example.com/one.m3u8
        """.trimIndent()
        val entries = StreamPlaylistParser.parseM3u(m3u)
        assertEquals(3, entries.size)
        assertEquals("Channel One", entries[0].title)
        assertEquals("https://example.com/one.m3u8", entries[0].url)
        assertEquals("Alt Name", entries[1].title)
        assertEquals("RTSP Cam", entries[2].title)
    }

    @Test
    fun deduplicatesAndHandlesBomAndEmpty() {
        val entries = StreamPlaylistParser.parseM3u("\uFEFFhttps://a.example/x\nhttps://a.example/x\nhttps://b.example/y")
        assertEquals(2, entries.size)
        assertEquals("Stream", entries[0].title)
        assertTrue(StreamPlaylistParser.parseM3u("").isEmpty())
    }

    @Test
    fun rejectsUnsupportedSchemes() {
        val entries = StreamPlaylistParser.parseM3u("file:///etc/passwd\njavascript:alert(1)\nhttps://ok.example/live")
        assertEquals(1, entries.size)
        assertEquals("https://ok.example/live", entries[0].url)
    }
}
