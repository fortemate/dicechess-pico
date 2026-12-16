package com.fortemate.picochess.ui

import com.fortemate.picochess.engine.DiceEngine
import org.junit.Assert.*
import org.junit.Test

class EngineBridgeTest {
    @Test
    fun onlyOfferMovesThatCanUseTheFullRoll() {
        val state = DiceEngine.withDice(START, intArrayOf(1, 5, 6))
        val options = DiceEngine.legalNextMoves(state)
        assertTrue("e2e4" in options)
        assertFalse("a2a3" in options)
        assertThrows(IllegalArgumentException::class.java) {
            DiceEngine.applyMicroMove(state, "a2a3")
        }
    }

    @Test
    fun castlingSpendsTwoDice() {
        val state = DiceEngine.withDice("4k3/8/8/8/8/8/8/4K2R w K - 0 1", intArrayOf(4, 6, 2))
        val next = DiceEngine.applyMicroMove(state, "e1g1")
        assertArrayEquals(intArrayOf(2), DiceEngine.remainingDice(next))
    }

    @Test
    fun occupiedEnPassantTargetCanBeClearedDuringTheTurn() {
        // White played a2-a4 and Ra1-a3. The knight can clear a3 for the pawn.
        val start = "r1bqkbnr/p1pppp1p/8/8/Ppn3pP/R6R/1PPPPPP1/1NBQKBN1 b kq a3 0 2"
        val rolled = DiceEngine.withDice(start, intArrayOf(2, 2, 1))
        val captured = DiceEngine.applyMicroMove(rolled, "c4a3")
        val cleared = DiceEngine.applyMicroMove(captured, "a3c4")
        assertTrue("b4a3" in DiceEngine.legalNextMoves(cleared))
        val result = DiceEngine.applyMicroMove(cleared, "b4a3")
        assertEquals(
            "r1bqkbnr/p1pppp1p/8/8/2n3pP/p6R/1PPPPPP1/1NBQKBN1",
            result.substringBefore(' ')
        )
    }
}
