package com.fortemate.picochess.ui

import org.junit.Assert.*
import org.junit.Test

class LessonTest {
    @Test
    fun panelExamplesFinishAllSixLessons() {
        for (lesson in Lesson.entries) {
            val game = lesson.newGame()
            var turn = game.roll(lesson.dice)
            while (game.legal().isNotEmpty()) {
                val choice = Choice(game.legal())
                val picked = choice.pick(lesson.suggest(choice)).first
                assertEquals(choice, picked.pick("Back").first)
                val move = requireNotNull(picked.pick(lesson.suggest(picked)).second)
                turn = game.choose(turn.position, move)
                assertTrue(turn.moves.size <= 3)
            }
            assertTrue("$lesson: ${turn.trace()}", lesson.achieved(turn))
        }
    }

    @Test
    fun pawnOpensTheBishopAndQueenInTheSameTurn() {
        val game = Lesson.OPEN.newGame()
        val start = game.roll(Lesson.OPEN.dice)
        val before = start.feedback(Choice(game.legal()))
        assertEquals(
            listOf(DieState.READY, DieState.BLOCKED, DieState.BLOCKED),
            before.map { it.state }
        )
        val moved = game.choose(start.position, "e2e4")
        val after = moved.feedback(Choice(game.legal()), previous = before)
        assertEquals(listOf(DieState.USED, DieState.READY, DieState.READY), after.map { it.state })
    }

    @Test
    fun blockedRollHasNoTargetsAndThreeGreyCards() {
        val game = Lesson.PASS.newGame()
        val turn = game.roll(Lesson.PASS.dice)
        assertTrue(game.legal().isEmpty())
        assertEquals(List(3) { DieState.BLOCKED }, turn.feedback().map { it.state })
    }

    @Test
    fun retryAfterMissingACaptureRestoresBothPiecesAndTheRookDie() {
        for ((lesson, miss) in listOf(Lesson.CAPTURE to "d1d2", Lesson.KING to "a1a2")) {
            val game = lesson.newGame()
            val initial = game.roll(lesson.dice)
            val missed = game.choose(initial.position, miss)
            assertFalse(lesson.achieved(missed))
            assertTrue(game.legal().isEmpty())

            val retry = lesson.newGame()
            val restored = retry.roll(lesson.dice)
            assertEquals(initial.position, restored.position)
            assertEquals(DieState.READY, restored.feedback(Choice(retry.legal())).first().state)
            val capture = miss.take(2) + requireNotNull(lesson.target)
            assertTrue(lesson.achieved(retry.choose(restored.position, capture)))
        }
    }

    @Test
    fun everyLegalPathFinishesOrOffersAnotherTry() {
        for (lesson in Lesson.entries) {
            fun checkPath(path: List<String>) {
                val game = lesson.newGame()
                var turn = game.roll(lesson.dice)
                for (move in path) turn = game.choose(turn.position, move)
                val moves = game.legal()
                if (moves.isEmpty()) {
                    val hit = lesson.target == null || path.last().endsWith(lesson.target)
                    assertEquals("$lesson $path", hit, lesson.achieved(turn))
                } else {
                    assertTrue(path.size < 3)
                    for (move in moves) checkPath(path + move)
                }
            }
            checkPath(emptyList())
        }
    }
}
