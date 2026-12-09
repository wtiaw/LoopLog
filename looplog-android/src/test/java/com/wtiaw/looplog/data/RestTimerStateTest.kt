package com.wtiaw.looplog.data

import com.wtiaw.looplog.service.RestTimerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RestTimerStateTest {
    @Test fun countdownClampsAtZeroAndCompletes() {
        val started = RestTimerState.start(30, "Squat")
        val running = started.countDown(12)
        assertTrue(running.isRunning)
        assertEquals(18, running.remainingSec)
        assertEquals(30, running.totalSec)
        val completed = running.countDown(20)
        assertFalse(completed.isRunning)
        assertEquals(0, completed.remainingSec)
        assertEquals("Squat", completed.exerciseName)
    }

    @Test fun adjustmentChangesRemainingAndTotalAndKeepsElapsedTime() {
        val adjusted = RestTimerState.start(30, "Squat").countDown(10).adjust(15)
        assertEquals(35, adjusted.remainingSec)
        assertEquals(45, adjusted.totalSec)
        val shortened = adjusted.adjust(-99)
        assertFalse(shortened.isRunning)
        assertEquals(0, shortened.remainingSec)
        assertEquals(10, shortened.totalSec)
        assertEquals(shortened, shortened.adjust(15))
    }
}
