package com.fortemate.picochess.ui

import kotlin.time.Duration
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class PlayClockTest {
    @Test
    fun interruptedRollResumesOnSameAttempt() = runBlocking {
        val clock = PlayClock()
        clock.setActive(true)
        val faces = listOf(1, 5, 6)
        var attempts = 0
        val roll =
            async(start = CoroutineStart.UNDISPATCHED) {
                rollUntilSettled({ assertFalse("Unexpected retry", it) }) {
                    attempts++
                    clock.setActive(false)
                    clock.step(Duration.ZERO)
                    faces
                }
            }
        assertFalse(roll.isCompleted)
        clock.setActive(true)
        assertEquals(faces, withTimeout(1000L) { roll.await() })
        assertEquals(1, attempts)
    }

    @Test
    fun leavingWhilePausedDoesNotRestartOldTurn() = runBlocking {
        val clock = PlayClock()
        var continued = false
        val oldTurn =
            launch(start = CoroutineStart.UNDISPATCHED) {
                clock.awaitActive()
                continued = true
            }
        assertTrue(oldTurn.isActive)
        oldTurn.cancelAndJoin()
        clock.setActive(true)
        clock.awaitActive()
        assertFalse(continued)
    }
}
