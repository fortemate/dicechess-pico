package com.fortemate.picochess.ui

import org.junit.Assert.*
import org.junit.Test

class BoardHitTest {
    @Test
    fun centersAndInteriorEdges() {
        for (i in 0..63) {
            for (dx in listOf(-.499f, 0f, .499f)) for (dz in listOf(-.499f, 0f, .499f)) {
                val name =
                    boardSquare((i % 8 - 3.5f + dx) * CELL_PITCH, (i / 8 - 3.5f + dz) * CELL_PITCH)
                assertEquals(i, square(requireNotNull(name)))
            }
        }
    }

    @Test
    fun boundariesAndInvalidPositions() {
        val half = 4 * CELL_PITCH
        assertEquals("a8", boardSquare(-half, -half))
        assertEquals("e4", boardSquare(0f, 0f))
        for (v in
            listOf(
                -half - .001f,
                half,
                Float.NaN,
                Float.POSITIVE_INFINITY,
                Float.NEGATIVE_INFINITY
            )) {
            assertNull(boardSquare(v, 0f))
            assertNull(boardSquare(0f, v))
        }
    }
}
