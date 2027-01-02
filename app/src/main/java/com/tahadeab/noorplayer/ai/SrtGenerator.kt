package com.tahadeab.noorplayer.ai

import android.content.Context
import android.os.Environment
import java.io.File
import java.util.Locale

/** A single timed transcript line produced by an on-device speech recognizer. */
data class TranscriptSegment(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

/** Formats transcript segments as SRT/WebVTT and writes them to Documents/NoorTranscripts. */
object SrtGenerator {

    fun formatTimestamp(ms: Long, separator: Char = ','): String {
        val safe = ms.coerceAtLeast(0L)
        val h = safe / 3_600_000L
        val m = (safe % 3_600_000L) / 60_000L
        val s = (safe % 60_000L) / 1000L
        val milli = safe % 1000L
        return String.format(Locale.US, "%02d:%02d:%02d%c%03d", h, m, s, separator, milli)
    }

    fun toSrt(segments: List<TranscriptSegment>): String = buildString {
        val valid = segments.filter { it.text.isNotBlank() }
        valid.forEachIndexed { index, segment ->
            val start = segment.startMs.coerceAtLeast(0L)
            val end = segment.endMs.coerceAtLeast(start)
            append(index + 1).append('\n')
            append(formatTimestamp(start, ',')).append(" --> ").append(formatTimestamp(end, ',')).append('\n')
            append(segment.text.trim()).append("\n\n")
        }
    }

    fun toVtt(segments: List<TranscriptSegment>): String = buildString {
        append("WEBVTT\n\n")
        segments.filter { it.text.isNotBlank() }.forEach { segment ->
            val start = segment.startMs.coerceAtLeast(0L)
            val end = segment.endMs.coerceAtLeast(start)
            append(formatTimestamp(start, '.')).append(" --> ").append(formatTimestamp(end, '.')).append('\n')
            append(segment.text.trim()).append("\n\n")
        }
    }

    fun sanitizeBaseName(raw: String): String =
        raw.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().take(80).ifBlank { "transcript" }

    /** Directory used for exported transcripts: app Documents/NoorTranscripts (or files fallback). */
    fun outputDir(context: Context): File {
        val docs = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
        return File(docs, "NoorTranscripts")
    }

    fun save(
        context: Context,
        baseName: String,
        format: String = "SRT",
        segments: List<TranscriptSegment>
    ): File = saveToDir(outputDir(context), baseName, format, segments)

    fun saveToDir(
        dir: File,
        baseName: String,
        format: String = "SRT",
        segments: List<TranscriptSegment>
    ): File {
        if (!dir.exists()) dir.mkdirs()
        val normalized = format.trim().uppercase(Locale.US).let { if (it == "VTT" || it == "WEBVTT") "vtt" else "srt" }
        val content = if (normalized == "vtt") toVtt(segments) else toSrt(segments)
        val file = File(dir, "${sanitizeBaseName(baseName)}.$normalized")
        file.writeText(content, Charsets.UTF_8)
        return file
    }
}
