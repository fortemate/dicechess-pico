package com.fortemate.picochess.ui

import com.fortemate.picochess.engine.DiceEngine as Engine
import org.junit.Assert.*
import org.junit.Test

class DiceFeedbackTest {
    @Test
    fun castleHighlightsAndSpendsBothDice() {
        val dice = listOf(4, 6, 2)
        val state = Engine.withDice("4k3/8/8/8/8/8/8/4K2R w K - 0 1", dice.toIntArray())
        val roll = Turn(1, 0, dice, emptyList(), state)
        val selected = roll.feedback(nextMove = "e1g1")
        assertEquals(
            listOf(DieState.SELECTED, DieState.SELECTED, DieState.BLOCKED),
            selected.map { it.state }
        )
        val after = roll.copy(position = Engine.beginTurn(state).advance("e1g1").position())
        assertEquals(
            listOf(DieState.USED, DieState.USED, DieState.BLOCKED),
            after.feedback(previous = selected).map { it.state }
        )
        assertEquals(square("h1") to square("f1"), castleRook('K', "e1g1"))
        assertEquals(square("a8") to square("d8"), castleRook('k', "e8c8"))
        assertNull(castleRook('Q', "e1g1"))
    }

    @Test
    fun everyOpeningRollRespectsLegalMovesAndPhysicalSlots() {
        for (a in 1..6) for (b in 1..6) for (c in 1..6) {
            val game = PlayerGame(42)
            val turn = game.roll(listOf(a, b, c))
            val choice = Choice(game.legal())
            val pieces = layout(turn.position)
            val idle = turn.feedback(choice)
            assertEquals(turn.dice, idle.map { it.face })
            for ((slot, die) in idle.withIndex()) {
                val sources = choice.options.filter { pieces[square(it)] == " PNBRQK"[die.face] }
                val filtered = choice.filterBy(die.face, turn.position)
                if (sources.isEmpty()) {
                    assertEquals(DieState.BLOCKED, die.state)
                    assertSame(choice, filtered)
                    continue
                }
                assertEquals(DieState.READY, die.state)
                assertEquals(sources, filtered.options)
                val aimed = turn.feedback(filtered, previous = idle, preferred = slot)
                assertEquals(DieState.SELECTED, aimed[slot].state)
                for (src in sources) {
                    val selected = filtered.pick(src).first
                    val displayed = turn.feedback(selected, previous = aimed)
                    assertEquals(aimed, displayed)
                    assertSame(selected, selected.pick(src).first)
                    assertEquals(choice, selected.pick("Back").first)
                    for (dst in selected.options) {
                        val move = selected.pick(dst).second!!
                        assertTrue(move in choice.legal)
                        val after =
                            turn.copy(
                                position = Engine.beginTurn(turn.position).advance(move).position()
                            )
                        val spent = after.feedback(previous = displayed)
                        assertEquals(
                            listOf(slot),
                            spent.indices.filter { spent[it].state == DieState.USED }
                        )
                    }
                }
            }
        }
    }

    @Test
    fun unavailableDestinationKeepsTheRookSelected() {
        val choice = Choice(listOf("d7a7", "d7b7", "d7d8")).pick("d7").first
        assertEquals(choice to null, choice.pick("a8"))
        assertEquals("d7a7", choice.pick("a7").second)
    }

    @Test
    fun promotedPawnConsumesOnlyItsOriginalDie() {
        val dice = listOf(4, 5, 1)
        val position = Engine.withDice("4k3/P7/8/8/8/8/8/4K3 w - - 0 1", dice.toIntArray())
        val turn = Turn(1, 0, dice, emptyList(), position)
        val rolled = Engine.beginTurn(position)
        val choice = Choice(rolled.legalMoves().toList())
        val selected = choice.filterBy(1, position).pick("a7").first
        val aimed = turn.feedback(selected, preferred = 2)
        val promotion = selected.pick("a8").first
        assertEquals(choice.legal.toString(), "a7a8", promotion.promotion)
        assertSame(promotion, promotion.filterBy(5, position))
        assertEquals(choice, promotion.pick("Back").first)
        val move = promotion.pick("a7a8q").second!!
        val promoted = rolled.advance(move)
        val next = promoted.position()
        val choices = Choice(promoted.legalMoves().toList())
        assertEquals(
            listOf(DieState.BLOCKED, DieState.READY, DieState.USED),
            turn.copy(position = next).feedback(choices, previous = aimed).map { it.state }
        )
    }
}
