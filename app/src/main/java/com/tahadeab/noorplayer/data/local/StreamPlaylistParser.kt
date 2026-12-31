package com.tahadeab.noorplayer.data.local

data class StreamPlaylistEntry(val title: String, val url: String)

/**
 * Parser for M3U / M3U8 stream playlists. Supports `#EXTINF` titles (including `tvg-name`
 * attributes), ignores comments/blank lines and accepts only http(s)/rtsp/rtmp(s) URLs.
 * Entries are de-duplicated by URL while preserving order.
 */
object StreamPlaylistParser {
    private val tvgName = Regex("tvg-name=\"([^\"]*)\"", RegexOption.IGNORE_CASE)
    private val attrTitle = Regex("([^,]*)$")

    fun isSupportedUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.startsWith("http://", true) ||
            trimmed.startsWith("https://", true) ||
            trimmed.startsWith("rtsp://", true) ||
            trimmed.startsWith("rtmp://", true) ||
            trimmed.startsWith("rtmps://", true)
    }

    fun parseM3u(content: String, fallbackName: String = "Stream"): List<StreamPlaylistEntry> {
        val entries = LinkedHashMap<String, StreamPlaylistEntry>()
        var pendingTitle: String? = null
        val lines = content.removePrefix("\uFEFF").lineSequence().map { it.trim() }.toList()
        val baseName = lines.firstOrNull { it.isNotEmpty() }?.let { first ->
            if (first.startsWith("#EXTM3U")) null else first.takeIf { isSupportedUrl(it) }
        }
        if (baseName != null) {
            entries[baseName] = StreamPlaylistEntry(fallbackName, baseName)
        }
        lines.forEach { line ->
            when {
                line.isEmpty() -> Unit
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    val afterComma = line.substringAfter(',', "").trim()
                    val named = tvgName.find(line)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                    pendingTitle = afterComma.ifEmpty { named }.takeIf { it.isNotEmpty() }
                }
                line.startsWith("#") -> Unit
                isSupportedUrl(line) -> {
                    if (!entries.containsKey(line)) {
                        entries[line] = StreamPlaylistEntry(pendingTitle ?: fallbackName, line)
                    }
                    pendingTitle = null
                }
                else -> pendingTitle = null
            }
        }
        return entries.values.toList()
    }
}
