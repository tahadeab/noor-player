package com.tahadeab.noorplayer.util

import java.util.Locale

/**
 * Pure-Kotlin formatting helpers shared by every screen.
 *
 * Technical values (durations, sizes, resolutions) are always rendered with Western digits and
 * Latin separators regardless of the active locale, and can be isolated as left-to-right runs so
 * they never flip inside an Arabic (RTL) sentence.
 */
object Formatters {
    const val LRI: Char = '\u2066'
    const val PDI: Char = '\u2069'

    /**
     * Wraps [value] in Unicode left-to-right isolate markers (LRI … PDI). Blank values are returned
     * unchanged so callers do not emit empty control characters.
     */
    fun isolateLtr(value: String): String {
        if (value.isEmpty()) return value
        return "$LRI$value$PDI"
    }

    /** Formats a duration in milliseconds as `MM:SS` or `H:MM:SS` using Western digits. */
    fun formatDuration(ms: Long): String {
        val safe = if (ms < 0L) 0L else ms
        val totalSecs = (safe / 1000L).toInt()
        val hours = totalSecs / 3600
        val mins = (totalSecs % 3600) / 60
        val secs = totalSecs % 60
        return if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    /** Formats a byte count with binary units (KB/MB/GB) using a Western decimal point. */
    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.1f KB", kb)
            else -> String.format(Locale.US, "%d B", bytes)
        }
    }

    private val dimensionRegex = Regex("(\\d+)\\s*[x×X]\\s*(\\d+)")

    /** Parses a "width x height" resolution string into a (longSide, shortSide) pair. */
    fun parseDimensions(resolution: String): Pair<Int, Int>? {
        val match = dimensionRegex.find(resolution) ?: return null
        val w = match.groupValues[1].toIntOrNull() ?: return null
        val h = match.groupValues[2].toIntOrNull() ?: return null
        if (w <= 0 || h <= 0) return null
        return maxOf(w, h) to minOf(w, h)
    }

    /**
     * Compact quality pill label for a resolution string: `4K`, `2K`, `FHD`, `HD`, `SD`.
     * Returns an empty string when the resolution cannot be parsed.
     */
    fun qualityLabel(resolution: String): String {
        val (longSide, shortSide) = parseDimensions(resolution) ?: return ""
        return when {
            longSide >= 3840 && shortSide >= 2160 -> "4K"
            longSide >= 2560 && shortSide >= 1440 -> "2K"
            shortSide >= 1080 -> "FHD"
            shortSide >= 720 -> "HD"
            else -> "SD"
        }
    }

    /** Normalizes a resolution to `width×height` using the Western multiplication sign. */
    fun formatDimensions(resolution: String): String {
        val match = dimensionRegex.find(resolution) ?: return resolution
        return "${match.groupValues[1]}×${match.groupValues[2]}"
    }
}
