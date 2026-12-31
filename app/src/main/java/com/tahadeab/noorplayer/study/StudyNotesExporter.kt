package com.tahadeab.noorplayer.study

import com.tahadeab.noorplayer.data.db.StudyNoteEntity

/** Formats study notes as a readable Markdown outline with timestamps. Pure, unit-tested. */
object StudyNotesExporter {
    fun formatTimestamp(positionMs: Long): String {
        val totalSeconds = positionMs.coerceAtLeast(0L) / 1000L
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return String.format(java.util.Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun toMarkdown(mediaTitle: String, notes: List<StudyNoteEntity>): String = buildString {
        appendLine("# ${mediaTitle.ifBlank { "Study notes" }}")
        appendLine()
        if (notes.isEmpty()) {
            appendLine("_No notes yet._")
            return@buildString
        }
        notes.sortedWith(compareBy<StudyNoteEntity> { it.positionMs }.thenBy { it.createdAt }).forEach { note ->
            append("- [")
            append(formatTimestamp(note.positionMs))
            append("] ")
            appendLine(note.note.lines().joinToString(" ") { it.trim() }.ifBlank { "(bookmark)" })
        }
    }
}
