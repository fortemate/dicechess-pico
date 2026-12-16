package com.fortemate.picochess.ui

import org.junit.Assert.*
import org.junit.Test

class PlayerTest {
    @Test
    fun pawnUnlocksQueen() {
        val game = PlayerGame(42)
        val roll = game.roll(listOf(1, 5, 5))
        val choice = Choice(game.legal())
        assertEquals(DieState.BLOCKED, roll.feedback(choice)[1].state)
        val next = game.choose(roll.position, "d2d4")
        val queen = Choice(game.legal()).filterBy(5, next.position)
        assertEquals(listOf("d1"), queen.options)
        assertEquals(
            listOf(DieState.USED, DieState.SELECTED, DieState.READY),
            next.feedback(queen).map { it.state }
        )
        assertEquals(queen, queen.filterBy(5, next.position))
        assertEquals(Choice(game.legal()), queen.pick("Back").first)
    }

    @Test
    fun filterAndSpendDuplicates() {
        val game = PlayerGame(42)
        val roll = game.roll(listOf(1, 2, 1))
        val pawns = Choice(game.legal()).filterBy(1, roll.position)
        val chosen = roll.feedback(pawns, preferred = 2)
        assertEquals(DieState.SELECTED, chosen[2].state)
        val knights = Choice(game.legal()).filterBy(2, roll.position)
        assertEquals(setOf("b1", "g1"), knights.options.toSet())
        assertEquals(knights, knights.pick("d2").first)
        val next = game.choose(roll.position, "d2d4")
        val spent = next.feedback(Choice(game.legal()), previous = chosen)
        assertEquals(DieState.USED, spent[2].state)
        assertEquals(DieState.READY, spent[0].state)
        assertEquals(
            listOf(DieState.USED, DieState.READY, DieState.SELECTED),
            next.feedback(Choice(game.legal()).filterBy(1, next.position)).map { it.state }
        )
    }

    @Test
    fun legalOnly() {
        val game = PlayerGame(42)
        val first = game.roll(listOf(1, 1, 1))
        assertThrows(IllegalStateException::class.java) { game.roll(listOf(3, 3, 3)) }
        assertThrows(IllegalArgumentException::class.java) { game.choose(first.position, "a1a8") }
        val next = game.choose(first.position, "d2d4")
        assertThrows(IllegalStateException::class.java) { game.choose(first.position, "e2e4") }
        assertEquals(2, game.remaining().size)
        assertEquals(1, next.moves.size)
        var t = next
        while (game.legal().isNotEmpty()) t = game.choose(t.position, game.legal().first())
        assertEquals(3, t.moves.size)
        assertEquals(1, game.roll(listOf(1, 2, 3)).side)
    }

    @Test
    fun noMovesAndSelection() {
        val game = PlayerGame(42)
        assertTrue(game.roll(listOf(3, 4, 3)).moves.isEmpty())
        assertEquals(1, game.roll(listOf(1, 2, 3)).side)
        val c = Choice(listOf("b1c3", "b1a3", "e2e4"))
        val selected = c.pick("b1").first
        assertEquals(selected, selected.pick("b1").first)
        assertEquals(c, selected.pick("Back").first)
        assertEquals("b1c3", selected.pick("c3").second)
        assertNull(selected.pick("c4").second)
        val promote = Choice(listOf("a7a8q", "a7a8r")).pick("a7").first.pick("a8").first
        assertEquals("a7a8r", promote.pick("a7a8r").second)
    }

    @Test
    fun playerGameToKingCapture() {
        val game = PlayerGame(42)
        val random = java.util.Random(101)
        for (i in 1..300) {
            var t = game.roll(List(3) { 1 + random.nextInt(6) })
            while (game.legal().isNotEmpty()) {
                assertEquals(0, t.side)
                val move =
                    com.fortemate.picochess.engine.DiceEngine.botTurn(
                            t.position,
                            "greedy",
                            random.nextLong()
                        )
                        .first()
                var choice = Choice(game.legal()).pick(move.take(2)).first
                val (next, chosen) = choice.pick(move.substring(2, 4))
                val uci = chosen ?: next.pick(move).second
                assertEquals(move, uci)
                t = game.choose(t.position, uci!!)
            }
            if (t.result != null) {
                assertTrue(t.result in 0..1)
                assertThrows(IllegalStateException::class.java) { game.roll(listOf(1, 1, 1)) }
                return
            }
        }
        fail("No winner")
    }
}
