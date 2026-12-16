package com.fortemate.picochess.ui

import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class BoardViewTest {
    @Test
    fun presets() {
        val flat = BoardMode.TABLETOP.defaults
        val normal = BoardMode.COMFORT.defaults
        val large = BoardMode.FOCUS.defaults
        assertEquals(0f, flat.radians, 0f)
        assertEquals(.213f, normal.y, .002f)
        assertEquals(-.095f, normal.z, .001f)
        assertTrue(large.scale > normal.scale && large.z > normal.z)
        for (mode in BoardMode.values()) assertEquals(mode.defaults, mode.defaults.bounded())
    }

    @Test
    fun adjustmentsStayWithinBounds() {
        assertEquals(BoardView(80, -15, 0), BoardView(20, -40, -10).bounded())
        assertEquals(BoardView(115, 10, 65), BoardView(160, 60, 90).bounded())
        for (size in 80..115 step 5) for (distance in -15..10 step 5) for (tilt in 0..65 step 5) {
            val v = BoardView(size, distance, tilt)
            val r = v.scale * FRAME_SIDE / 2
            assertTrue(v.y + (r + .125f * v.scale) * sin(v.radians) <= 1.021f)
            val far = r + RAIL_CLEARANCE * v.scale
            assertTrue(
                v.y + far * sin(v.radians) + RAIL_HEIGHT * v.scale * cos(v.radians) <= 1.021f
            )
            assertTrue(v.z - (r + .125f * v.scale) * cos(v.radians) >= -1f)
            assertTrue(v.z + r * cos(v.radians) <= .695f)
            assertTrue(v.y - r * sin(v.radians) >= -.280f)
            assertTrue(v.x + r <= .311f)
            assertTrue(v.copy(distance = distance + 5).z < v.z)
        }
    }
}
