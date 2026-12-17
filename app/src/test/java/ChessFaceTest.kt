package com.fortemate.picochess.ui

import org.junit.Assert.*
import org.junit.Test

class ChessFaceTest {
    @Test
    fun pipCountsAndPositionsMatchRollAxes() {
        for (face in ChessFace.entries) {
            assertEquals(face.ordinal + 1, face.pips.length)
            assertEquals(face.pips.length, face.pips.toSet().size)
            val n = face.normal
            for (pip in face.pips) {
                val p = face.dotPosition(pip)
                assertEquals(.048f, p.x * n.x + p.y * n.y + p.z * n.z, .0001f)
            }
            val index = pieceFace("PNBRQK"[face.ordinal])
            assertEquals(face.name, Die(index, DieState.READY).name.uppercase())
            assertEquals("♟♞♝♜♛♚"[face.ordinal], chessSymbol(index).first())
        }
    }
}
