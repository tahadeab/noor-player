package com.tahadeab.noorplayer.playback

/** Crossfade setting values persisted in noor_playback_prefs (seconds; 0 = Off = gapless). */
object CrossfadeOptions {
    val DURATIONS_SECONDS = listOf(0, 2, 4, 6, 8, 12)
    const val DEFAULT_SECONDS = 0

    fun sanitize(seconds: Int): Int =
        if (seconds in DURATIONS_SECONDS) seconds else DEFAULT_SECONDS

    /**
     * Gain applied to the player at a given position. Fade-out happens in the final
     * [crossfadeSeconds] of a track; fade-in ramps up over [elapsedSinceStartMs] after a
     * transition. Returns 1.0 when caption is Off so playback stays gapless.
     */
    fun gain(
        crossfadeSeconds: Int,
        positionMs: Long,
        durationMs: Long,
        elapsedSinceStartMs: Long
    ): Float {
        if (crossfadeSeconds <= 0) return 1f
        val crossfadeMs = crossfadeSeconds * 1000L
        var gainOut = 1f
        if (durationMs > 0L && positionMs >= 0L) {
            val remaining = durationMs - positionMs
            if (remaining in 0 until crossfadeMs) {
                gainOut = (remaining.toFloat() / crossfadeMs.toFloat()).coerceIn(0.05f, 1f)
            }
        }
        var gainIn = 1f
        if (elapsedSinceStartMs in 0 until crossfadeMs) {
            gainIn = (elapsedSinceStartMs.toFloat() / crossfadeMs.toFloat()).coerceIn(0.05f, 1f)
        }
        return minOf(gainOut, gainIn)
    }
}
