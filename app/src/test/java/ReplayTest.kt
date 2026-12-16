package com.fortemate.picochess.ui

import java.util.Random
import org.junit.Assert.*
import org.junit.Test

class ReplayTest {
    @Test
    fun replayEmulatorGames() {
        for (name in listOf("first", "second")) {
            val lines =
                javaClass.getResourceAsStream("/$name.trace")!!.bufferedReader().use {
                    it.readLines()
                }
            val seed = lines.first().substringAfter('|').toLong()
            val turns = play(seed).toList()
            for (turn in turns) {
                for ((i, frame) in turn.frames.withIndex()) {
                    val move = turn.moves.getOrNull(i)
                    val dice = turn.copy(position = frame).feedback(nextMove = move)
                    assertEquals(
                        if (move == null) 0 else 1,
                        dice.count { it.state == DieState.SELECTED }
                    )
                }
            }
            assertEquals(lines.drop(1).dropLast(1), turns.map { it.trace() })
            assertEquals(
                "DONE|" + seed + "|" + turns.size + "|" + turns.last().result,
                lines.last()
            )
            assertTrue(
                turns.all { it.frames.size == it.moves.size + 1 && it.frames.last() == it.position }
            )
        }
    }

    @Test
    fun boundary() {
        assertEquals(1, play(43, 2).last().result)
        assertThrows(IllegalStateException::class.java) { play(43, 1).forEach {} }
    }

    @Test
    fun triplePawn() {
        val seed =
            (0L..10000L).first {
                val r = Random(it)
                List(3) { r.nextInt(6) } == listOf(0, 0, 0)
            }
        val t = play(seed).first()
        assertEquals(listOf(1, 1, 1), t.dice)
        assertEquals(3, t.moves.size)
    }
}

private fun play(seed: Long, limit: Int = 300) = sequence {
    val game = Match(seed, limit)
    val random = java.util.Random(seed)
    for (i in 1..limit) {
        val turn = game.advance(i, List(3) { 1 + random.nextInt(6) }, random.nextLong())
        yield(turn)
        if (turn.result != null) return@sequence
    }
    error("Turn limit reached")
}
