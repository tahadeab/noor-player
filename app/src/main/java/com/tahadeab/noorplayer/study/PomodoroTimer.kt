package com.tahadeab.noorplayer.study

/** Pomodoro presets exposed in Study Mode. */
enum class PomodoroPreset(val focusMinutes: Int, val breakMinutes: Int) {
    FOCUS_25_5(25, 5),
    FOCUS_50_10(50, 10)
}

enum class PomodoroPhase { FOCUS, BREAK }

data class PomodoroState(
    val preset: PomodoroPreset = PomodoroPreset.FOCUS_25_5,
    val phase: PomodoroPhase = PomodoroPhase.FOCUS,
    val remainingMs: Long = PomodoroPreset.FOCUS_25_5.focusMinutes * 60_000L,
    val running: Boolean = false,
    val completedFocusSessions: Int = 0
)

/** Pure Pomodoro state machine so the timer logic is fully unit-testable. */
object PomodoroLogic {
    fun setPreset(state: PomodoroState, preset: PomodoroPreset): PomodoroState =
        state.copy(
            preset = preset,
            phase = PomodoroPhase.FOCUS,
            remainingMs = preset.focusMinutes * 60_000L,
            running = false
        )

    fun start(state: PomodoroState): PomodoroState = state.copy(running = true)

    fun pause(state: PomodoroState): PomodoroState = state.copy(running = false)

    fun reset(state: PomodoroState): PomodoroState =
        state.copy(
            phase = PomodoroPhase.FOCUS,
            remainingMs = state.preset.focusMinutes * 60_000L,
            running = false
        )

    /**
     * Advances the timer by [deltaMs]. Returns the new state plus whether a focus phase just
     * finished (so callers can optionally pause playback) or a break just finished.
     */
    data class TickResult(
        val state: PomodoroState,
        val focusCompleted: Boolean = false,
        val breakCompleted: Boolean = false
    )

    fun tick(state: PomodoroState, deltaMs: Long): TickResult {
        if (!state.running || deltaMs <= 0L) return TickResult(state)
        val remaining = state.remainingMs - deltaMs
        if (remaining > 0L) {
            return TickResult(state.copy(remainingMs = remaining))
        }
        return when (state.phase) {
            PomodoroPhase.FOCUS -> {
                val next = state.copy(
                    phase = PomodoroPhase.BREAK,
                    remainingMs = state.preset.breakMinutes * 60_000L,
                    completedFocusSessions = state.completedFocusSessions + 1
                )
                TickResult(next, focusCompleted = true)
            }
            PomodoroPhase.BREAK -> {
                val next = state.copy(
                    phase = PomodoroPhase.FOCUS,
                    remainingMs = state.preset.focusMinutes * 60_000L,
                    running = false
                )
                TickResult(next, breakCompleted = true)
            }
        }
    }
}
