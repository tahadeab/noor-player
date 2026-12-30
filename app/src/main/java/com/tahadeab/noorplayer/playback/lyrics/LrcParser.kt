package com.tahadeab.noorplayer.playback.lyrics

/** One timed lyric line parsed from an LRC file. */
data class LrcLine(val timeMs: Long, val text: String)

data class LrcDocument(
    val lines: List<LrcLine>,
    val offsetMs: Long = 0L,
    val title: String? = null,
    val artist: String? = null
) {
    /** Index of the line active at [positionMs], or -1 before the first line. */
    fun activeLineIndex(positionMs: Long): Int {
        val effective = positionMs - offsetMs
        var active = -1
        for (index in lines.indices) {
            if (lines[index].timeMs <= effective) active = index else break
        }
        return active
    }
}

/**
 * Parser for the LRC lyrics format: `[mm:ss.xx]text`, multiple timestamps per line,
 * `[offset:+/-ms]` and simple `[ti:...]` / `[ar:...]` metadata tags. Unparseable lines are ignored.
 */
object LrcParser {
    private val tagPattern = Regex("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?\\]")
    private val offsetPattern = Regex("\\[offset:([+-]?\\d+)\\]", RegexOption.IGNORE_CASE)
    private val titlePattern = Regex("\\[ti:([^\\]]*)\\]", RegexOption.IGNORE_CASE)
    private val artistPattern = Regex("\\[ar:([^\\]]*)\\]", RegexOption.IGNORE_CASE)

    fun parse(content: String): LrcDocument {
        val offset = offsetPattern.find(content)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val title = titlePattern.find(content)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
        val artist = artistPattern.find(content)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
        val lines = mutableListOf<LrcLine>()

        content.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach
            val matches = tagPattern.findAll(line).toList()
            if (matches.isEmpty()) return@forEach
            val text = tagPattern.replace(line, "").trim()
            if (text.isEmpty()) return@forEach
            matches.forEach { match ->
                val minutes = match.groupValues[1].toLongOrNull() ?: return@forEach
                val seconds = match.groupValues[2].toLongOrNull() ?: return@forEach
                val fractionRaw = match.groupValues[3]
                val millis = when (fractionRaw.length) {
                    0 -> 0L
                    1 -> fractionRaw.toLong() * 100L
                    2 -> fractionRaw.toLong() * 10L
                    else -> fractionRaw.take(3).toLong()
                }
                lines += LrcLine(minutes * 60_000L + seconds * 1_000L + millis, text)
            }
        }
        return LrcDocument(
            lines = lines.sortedWith(compareBy<LrcLine> { it.timeMs }.thenBy { it.text }),
            offsetMs = offset,
            title = title,
            artist = artist
        )
    }
}
