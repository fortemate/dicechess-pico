package com.fortemate.picochess.ui

import org.junit.Assert.*
import org.junit.Test

class LayoutTest {
    @Test
    fun orientation() {
        val board = layout(START)
        assertEquals(32, board.size)
        assertEquals(0, square("a8"))
        assertEquals(63, square("h1"))
        assertEquals('K', board[square("e1")])
        assertEquals('q', board[square("d8")])
        assertThrows(IllegalArgumentException::class.java) { layout("8/8/8/8/8/8/8/7") }
    }

    @Test
    fun everyFrameMatchesMove() {
        val lines =
            javaClass.getResourceAsStream("/physical-first.trace")!!.bufferedReader().use {
                it.readLines()
            }
        val game = Match(42)
        var before = layout(START)
        for (line in lines.filter { it.startsWith("ROLL|") }) {
            val (_, i, d) = line.split('|')
            val t = game.advance(i.toInt(), d.map { it.digitToInt() })
            assertEquals(before, layout(t.frames.first()))
            t.moves.forEachIndexed { j, move ->
                val after = layout(t.frames[j + 1])
                assertNotNull(before[square(move.take(2))])
                assertNull(after[square(move.take(2))])
                assertNotNull(after[square(move.substring(2, 4))])
                before = after
            }
        }
        assertFalse('K' in before.values)
        assertTrue('k' in before.values)
    }
}
