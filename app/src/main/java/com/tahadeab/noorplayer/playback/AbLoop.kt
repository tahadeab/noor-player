package com.tahadeab.noorplayer.playback

/** State of the A-B repeat segment. Both points are set once [isActive] is true. */
data class AbLoopState(
    val aMs: Long? = null,
    val bMs: Long? = null
) {
    val isActive: Boolean get() = aMs != null && bMs != null
    val hasPointA: Boolean get() = aMs != null

    enum class Phase { OFF, A_SET, ACTIVE }

    val phase: Phase
        get() = when {
            aMs == null -> Phase.OFF
            bMs == null -> Phase.A_SET
            else -> Phase.ACTIVE
        }
}

/** Pure A-B loop state machine so the behaviour is unit-testable without a player. */
object AbLoopLogic {

    /** Minimum accepted segment length so a double tap cannot create a zero-length loop. */
    const val MIN_SEGMENT_MS = 500L

    /**
     * Cycles the loop state from a user tap at [positionMs]:
     * OFF -> set A -> set B (active) -> clear.
     */
    fun next(state: AbLoopState, positionMs: Long): AbLoopState {
        val pos = positionMs.coerceAtLeast(0L)
        return when {
            state.aMs == null -> AbLoopState(aMs = pos, bMs = null)
            state.bMs == null -> {
                if (pos >= state.aMs + MIN_SEGMENT_MS) AbLoopState(aMs = state.aMs, bMs = pos)
                else state
            }
            else -> AbLoopState()
        }
    }

    /** Returns the A point when playback has reached or passed B, otherwise null. */
    fun jumpTarget(state: AbLoopState, positionMs: Long): Long? {
        val a = state.aMs ?: return null
        val b = state.bMs ?: return null
        if (b <= a) return null
        return if (positionMs >= b) a else null
    }
}
