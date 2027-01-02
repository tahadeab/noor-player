package com.tahadeab.noorplayer.study

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PomodoroTimerTest {

    @Test
    fun countsDownAndSwitchesToBreakAfterFocus() {
        var state = PomodoroLogic.setPreset(PomodoroState(), PomodoroPreset.FOCUS_25_5)
        assertEquals(25 * 60_000L, state.remainingMs)
        assertEquals(PomodoroPhase.FOCUS, state.phase)
        assertFalse(state.running)

        state = PomodoroLogic.start(state)
        val midway = PomodoroLogic.tick(state, 60_000L)
        assertEquals(24 * 60_000L, midway.state.remainingMs)
        assertFalse(midway.focusCompleted)

        val finished = PomodoroLogic.tick(midway.state, 24 * 60_000L)
        assertTrue(finished.focusCompleted)
        assertFalse(finished.breakCompleted)
        assertEquals(PomodoroPhase.BREAK, finished.state.phase)
        assertEquals(5 * 60_000L, finished.state.remainingMs)
        assertEquals(1, finished.state.completedFocusSessions)
        assertTrue(finished.state.running)
    }

    @Test
    fun breakCompletionReturnsToFocusAndStops() {
        var state = PomodoroState(
            preset = PomodoroPreset.FOCUS_50_10,
            phase = PomodoroPhase.BREAK,
            remainingMs = 10 * 60_000L,
            running = true
        )
        val result = PomodoroLogic.tick(state, 10 * 60_000L)
        assertTrue(result.breakCompleted)
        assertFalse(result.focusCompleted)
        assertEquals(PomodoroPhase.FOCUS, result.state.phase)
        assertEquals(50 * 60_000L, result.state.remainingMs)
        assertFalse(result.state.running)
        state = result.state
        assertEquals(state, PomodoroLogic.tick(state, 1000L).state)
    }

    @Test
    fun pauseResetPresetAndTickGuardsBehave() {
        var state = PomodoroLogic.start(PomodoroState())
        state = PomodoroLogic.tick(state, 5000L).state
        val paused = PomodoroLogic.pause(state)
        assertFalse(paused.running)
        assertEquals(state.remainingMs, PomodoroLogic.tick(paused, 5000L).state.remainingMs)
        assertEquals(state.remainingMs, PomodoroLogic.tick(state, 0L).state.remainingMs)

        val reset = PomodoroLogic.reset(paused)
        assertEquals(25 * 60_000L, reset.remainingMs)
        assertFalse(reset.running)
        assertEquals(PomodoroPhase.FOCUS, reset.phase)

        val switched = PomodoroLogic.setPreset(reset, PomodoroPreset.FOCUS_50_10)
        assertEquals(50 * 60_000L, switched.remainingMs)
        assertFalse(switched.running)
    }
}
