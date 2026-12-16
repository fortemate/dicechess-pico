package com.fortemate.picochess.ui

import com.fortemate.picochess.engine.DiceEngine
import org.junit.Assert.*
import org.junit.Test

class EngineBridgeTest {
    @Test
    fun onlyOfferMovesThatCanUseTheFullRoll() {
        val state = DiceEngine.withDice(START, intArrayOf(1, 5, 6))
        val turn = DiceEngine.beginTurn(state)
        val options = turn.legalMoves()
        assertTrue("e2e4" in options)
        assertFalse("a2a3" in options)
        assertThrows(IllegalArgumentException::class.java) { turn.advance("a2a3") }
    }

    @Test
    fun castlingSpendsTwoDice() {
        val state = DiceEngine.withDice("4k3/8/8/8/8/8/8/4K2R w K - 0 1", intArrayOf(4, 6, 2))
        val next = DiceEngine.beginTurn(state).advance("e1g1").position()
        assertArrayEquals(intArrayOf(2), DiceEngine.remainingDice(next))
    }

    @Test
    fun occupiedEnPassantTargetCanBeClearedDuringTheTurn() {
        // White played a2-a4 and Ra1-a3. The knight can clear a3 for the pawn.
        val start = "r1bqkbnr/p1pppp1p/8/8/Ppn3pP/R6R/1PPPPPP1/1NBQKBN1 b kq a3 0 2"
        val rolled = DiceEngine.withDice(start, intArrayOf(2, 2, 1))
        val captured = DiceEngine.beginTurn(rolled).advance("c4a3")
        val cleared = captured.advance("a3c4")
        assertTrue("b4a3" in cleared.legalMoves())
        val result = cleared.advance("b4a3").position()
        assertEquals(
            "r1bqkbnr/p1pppp1p/8/8/2n3pP/p6R/1PPPPPP1/1NBQKBN1",
            result.substringBefore(' ')
        )
    }

    @Test
    fun pawnArrivingMidTurnCannotCaptureEnPassant() {
        val start = "rnbqkbnr/ppp1pppp/8/8/3pP3/3P4/PPPK1PPP/RNBQ1BNR b kq e3 0 1"
        val rolled = DiceEngine.withDice(start, intArrayOf(1, 1, 1))
        val first = DiceEngine.beginTurn(rolled).advance("f7f5")
        val second = first.advance("f5f4")
        assertTrue("d4e3" in second.legalMoves())
        assertFalse("f4e3" in second.legalMoves())
        assertThrows(IllegalArgumentException::class.java) { second.advance("f4e3") }
    }
}
