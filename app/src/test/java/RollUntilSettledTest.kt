package com.fortemate.picochess.ui

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RollUntilSettledTest {
    @Test
    fun onlyRetriesShowNotice() = runBlocking {
        for (success in 1..5) {
            var visible = false
            val faces = listOf(6, 6, 4)
            val result =
                rollUntilSettled({ visible = it }) { attempt ->
                    assertEquals(attempt > 1, visible)
                    faces.takeIf { attempt == success }
                }
            assertEquals(faces, result)
            assertFalse(visible)
        }
    }

    @Test
    fun clearsNoticeAfterFiveFailures() = runBlocking {
        val changes = mutableListOf<Boolean>()
        var attempts = 0
        val error =
            runCatching {
                    rollUntilSettled({ changes.add(it) }) {
                        attempts++
                        null
                    }
                }
                .exceptionOrNull()
        assertTrue(error is IllegalStateException)
        assertEquals(5, attempts)
        assertEquals(listOf(true, false), changes)
    }
}
