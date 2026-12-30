package com.tahadeab.noorplayer.playback.subtitles

import com.tahadeab.noorplayer.data.model.SrtLine
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/**
 * Robust offline subtitle parser supporting SRT, WebVTT, ASS and SSA, with encoding detection
 * (UTF-8, UTF-16, Windows-1256 for legacy Arabic files) and Arabic/LTR mixed-direction text.
 */
object SubtitleParser {

    fun decodeBytes(bytes: ByteArray, overrideCharset: Charset? = null): String {
        if (overrideCharset != null) return String(bytes, overrideCharset)
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
        }
        strictDecode(bytes, StandardCharsets.UTF_8)?.let { return it }
        val windows1256 = runCatching { Charset.forName("windows-1256") }.getOrNull()
        if (windows1256 != null) return String(bytes, windows1256)
        return String(bytes, StandardCharsets.ISO_8859_1)
    }

    private fun strictDecode(bytes: ByteArray, charset: Charset): String? = runCatching {
        val decoder = charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        decoder.decode(ByteBuffer.wrap(bytes)).toString()
    }.getOrNull()

    fun parse(content: String, fileNameHint: String = ""): List<SrtLine> {
        val normalized = content.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        val name = fileNameHint.lowercase()
        return when {
            name.endsWith(".ass") || name.endsWith(".ssa") || normalized.contains("[Events]") -> parseAss(normalized)
            name.endsWith(".vtt") || normalized.trimStart().startsWith("WEBVTT") -> parseVtt(normalized)
            else -> parseSrt(normalized)
        }
    }

    fun parseSrt(content: String): List<SrtLine> {
        val normalized = content.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        val lines = mutableListOf<SrtLine>()
        val blocks = normalized.trim().split(Regex("\n[ \t]*\n+"))
        for (block in blocks) {
            val rows = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (rows.isEmpty()) continue
            val timeRowIndex = rows.indexOfFirst { it.contains("-->") }
            if (timeRowIndex < 0 || timeRowIndex >= rows.size - 1) continue
            val times = rows[timeRowIndex].split("-->")
            if (times.size < 2) continue
            val start = parseTimestamp(times[0].trim())
            val end = parseTimestamp(times[1].trim().substringBefore(' '))
            if (start < 0 || end <= start) continue
            val text = rows.subList(timeRowIndex + 1, rows.size).joinToString("\n")
            if (text.isBlank()) continue
            lines.add(SrtLine(start, end, cleanAssTags(text)))
        }
        return lines.sortedBy { it.startTimeMs }
    }

    fun parseVtt(content: String): List<SrtLine> {
        val normalized = content.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        val lines = mutableListOf<SrtLine>()
        val blocks = normalized.trim().split(Regex("\n[ \t]*\n+"))
        for (block in blocks) {
            val rows = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (rows.isEmpty()) continue
            if (rows.first().startsWith("WEBVTT") || rows.first().startsWith("NOTE") || rows.first().startsWith("STYLE")) continue
            val timeRowIndex = rows.indexOfFirst { it.contains("-->") }
            if (timeRowIndex < 0 || timeRowIndex >= rows.size - 1) continue
            val times = rows[timeRowIndex].split("-->")
            if (times.size < 2) continue
            val start = parseTimestamp(times[0].trim())
            val end = parseTimestamp(times[1].trim().split(Regex("\\s+")).firstOrNull().orEmpty())
            if (start < 0 || end <= start) continue
            val text = rows.subList(timeRowIndex + 1, rows.size).joinToString("\n")
                .replace(Regex("<[^>]+>"), "")
                .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
            if (text.isBlank()) continue
            lines.add(SrtLine(start, end, text))
        }
        return lines.sortedBy { it.startTimeMs }
    }

    fun parseAss(content: String): List<SrtLine> {
        val normalized = content.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        val lines = mutableListOf<SrtLine>()
        var inEvents = false
        var format = listOf("Layer", "Start", "End", "Style", "Name", "MarginL", "MarginR", "MarginV", "Effect", "Text")
        for (raw in normalized.lines()) {
            val line = raw.trim()
            if (line.startsWith("[")) {
                inEvents = line.equals("[Events]", ignoreCase = true)
                continue
            }
            if (!inEvents) continue
            if (line.startsWith("Format:", ignoreCase = true)) {
                format = line.substringAfter(':').split(',').map { it.trim() }
                continue
            }
            if (!line.startsWith("Dialogue:", ignoreCase = true)) continue
            val payload = line.substringAfter(':').trimStart()
            val parts = payload.split(",", limit = format.size)
            if (parts.size < format.size) continue
            val startIdx = format.indexOfFirst { it.equals("Start", true) }
            val endIdx = format.indexOfFirst { it.equals("End", true) }
            val textIdx = format.indexOfFirst { it.equals("Text", true) }
            if (startIdx < 0 || endIdx < 0 || textIdx < 0) continue
            val start = parseAssTimestamp(parts[startIdx].trim())
            val end = parseAssTimestamp(parts[endIdx].trim())
            if (start < 0 || end <= start) continue
            var text = parts[textIdx]
            text = text.replace("\\N", "\n").replace("\\n", "\n").replace("\\h", " ")
            text = cleanAssTags(text).trim()
            if (text.isBlank()) continue
            lines.add(SrtLine(start, end, text))
        }
        return lines.sortedBy { it.startTimeMs }
    }

    private fun cleanAssTags(text: String): String =
        text.replace(Regex("\\{[^}]*\\}"), "")
            .replace(Regex("<[^>]+>"), "")
            .replace("\\N", "\n").replace("\\n", "\n").replace("\\h", " ")

    fun parseTimestamp(raw: String): Long {
        val clean = raw.trim().replace(',', '.')
        val parts = clean.split(':')
        return try {
            when (parts.size) {
                3 -> {
                    val h = parts[0].toLong()
                    val m = parts[1].toLong()
                    val secMs = parts[2].split('.')
                    val s = secMs[0].toLong()
                    val ms = secMs.getOrNull(1)?.padEnd(3, '0')?.take(3)?.toLong() ?: 0L
                    ((h * 60 + m) * 60 + s) * 1000 + ms
                }
                2 -> {
                    val m = parts[0].toLong()
                    val secMs = parts[1].split('.')
                    val s = secMs[0].toLong()
                    val ms = secMs.getOrNull(1)?.padEnd(3, '0')?.take(3)?.toLong() ?: 0L
                    (m * 60 + s) * 1000 + ms
                }
                else -> -1L
            }
        } catch (_: Exception) {
            -1L
        }
    }

    private fun parseAssTimestamp(raw: String): Long = try {
        val parts = raw.split(':')
        if (parts.size == 3) {
            val h = parts[0].toLong()
            val m = parts[1].toLong()
            val secCs = parts[2].split('.')
            val s = secCs[0].toLong()
            val cs = secCs.getOrNull(1)?.padEnd(2, '0')?.take(2)?.toLong() ?: 0L
            ((h * 60 + m) * 60 + s) * 1000 + cs * 10
        } else -1L
    } catch (_: Exception) { -1L }

    fun toSrt(lines: List<SrtLine>): String = buildString {
        lines.forEachIndexed { index, line ->
            append(index + 1).append('\n')
            append(formatTimestamp(line.startTimeMs, ',')).append(" --> ").append(formatTimestamp(line.endTimeMs, ',')).append('\n')
            append(line.text).append("\n\n")
        }
    }

    fun toVtt(lines: List<SrtLine>): String = buildString {
        append("WEBVTT\n\n")
        lines.forEach { line ->
            append(formatTimestamp(line.startTimeMs, '.')).append(" --> ").append(formatTimestamp(line.endTimeMs, '.')).append('\n')
            append(line.text).append("\n\n")
        }
    }

    fun formatTimestamp(ms: Long, separator: Char): String {
        val safe = ms.coerceAtLeast(0L)
        val h = safe / 3_600_000
        val m = (safe % 3_600_000) / 60_000
        val s = (safe % 60_000) / 1000
        val milli = safe % 1000
        return String.format(java.util.Locale.US, "%02d:%02d:%02d%c%03d", h, m, s, separator, milli)
    }
}
