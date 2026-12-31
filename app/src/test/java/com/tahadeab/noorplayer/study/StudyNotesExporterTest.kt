package com.tahadeab.noorplayer.study

import com.tahadeab.noorplayer.data.db.StudyNoteEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyNotesExporterTest {
    @Test
    fun formatsTimestampWithHours() {
        assertEquals("00:00:00", StudyNotesExporter.formatTimestamp(-10L))
        assertEquals("00:01:05", StudyNotesExporter.formatTimestamp(65_999L))
        assertEquals("01:02:03", StudyNotesExporter.formatTimestamp(3_723_000L))
    }

    @Test
    fun exportsMarkdownSortedByPositionWithMultilineNotes() {
        val notes = listOf(
            StudyNoteEntity(id = 1, mediaId = "v1", mediaTitle = "Lecture", positionMs = 90_000L, note = "Second"),
            StudyNoteEntity(id = 2, mediaId = "v1", mediaTitle = "Lecture", positionMs = 5_000L, note = "First\nline"),
            StudyNoteEntity(id = 3, mediaId = "v1", mediaTitle = "Lecture", positionMs = 30_000L, note = "   ")
        )
        val md = StudyNotesExporter.toMarkdown("Lecture", notes)
        val first = md.indexOf("00:00:05")
        val second = md.indexOf("00:00:30")
        val third = md.indexOf("00:01:30")
        assertTrue(first in 0 until second)
        assertTrue(second in 0 until third)
        assertTrue(md.contains("- [00:00:05] First line"))
        assertTrue(md.contains("- [00:00:30] (bookmark)"))
        assertTrue(md.contains("- [00:01:30] Second"))
    }

    @Test
    fun emptyNotesStillProduceHeading() {
        val md = StudyNotesExporter.toMarkdown("Clip", emptyList())
        assertTrue(md.startsWith("# Clip"))
        assertTrue(md.contains("_No notes yet._"))
    }
}
