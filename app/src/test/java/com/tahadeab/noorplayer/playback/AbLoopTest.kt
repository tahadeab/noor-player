package com.tahadeab.noorplayer.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AbLoopTest {

    @Test
    fun cyclesOffToASetToActiveToOff() {
        val start = AbLoopState()
        assertEquals(AbLoopState.Phase.OFF, start.phase)

        val aSet = AbLoopLogic.next(start, 10_000L)
        assertEquals(AbLoopState.Phase.A_SET, aSet.phase)
        assertEquals(10_000L, aSet.aMs)
        assertNull(aSet.bMs)
        assertFalse(aSet.isActive)

        val active = AbLoopLogic.next(aSet, 14_000L)
        assertEquals(AbLoopState.Phase.ACTIVE, active.phase)
        assertEquals(10_000L, active.aMs)
        assertEquals(14_000L, active.bMs)
        assertTrue(active.isActive)

        val cleared = AbLoopLogic.next(active, 20_000L)
        assertEquals(AbLoopState.Phase.OFF, cleared.phase)
    }

    @Test
    fun ignoresTooShortSegmentForBPoint() {
        val aSet = AbLoopState(aMs = 5_000L)
        val result = AbLoopLogic.next(aSet, 5_200L)
        assertEquals(aSet, result)
    }

    @Test
    fun jumpTargetReturnsAOnlyAfterPassingB() {
        val active = AbLoopState(aMs = 2_000L, bMs = 4_000L)
        assertNull(AbLoopLogic.jumpTarget(active, 3_999L))
        assertEquals(2_000L, AbLoopLogic.jumpTarget(active, 4_000L))
        assertEquals(2_000L, AbLoopLogic.jumpTarget(active, 5_000L))
        assertNull(AbLoopLogic.jumpTarget(AbLoopState(aMs = 2_000L), 9_000L))
        assertNull(AbLoopLogic.jumpTarget(AbLoopState(), 9_000L))
    }
}
