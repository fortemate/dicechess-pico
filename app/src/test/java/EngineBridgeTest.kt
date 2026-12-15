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
}
