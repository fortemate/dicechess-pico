package com.fortemate.picochess.ui

import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class StauntonTest {
    @Test
    fun targetsReachTheOrnamentsWithoutCoveringNeighbourSquares() {
        val heights =
            mapOf(
                'P' to 101.5f,
                'N' to 144.5f,
                'R' to 109.5f,
                'B' to 150f,
                'Q' to 157f,
                'K' to 177f
            )
        for ((kind, height) in heights) {
            val points = Staunton.target(kind).vertices
            assertEquals(0f, points.minOf { it.y }, 0f)
            assertTrue("$kind top", points.maxOf { it.y } >= height)
            assertTrue("$kind width", points.all { hypot(it.x, it.z) < CELL_PITCH * 500 })
        }
    }

    @Test
    fun carvingsFitTheirCellsAndUseValidTriangles() {
        for (kind in "PNBRQKM") {
            val shape = if (kind == 'M') Staunton.muzzle() else Staunton.body(kind)
            assertEquals(shape.vertices.size, shape.normals.size)
            assertEquals(0, shape.indices.size % 3)
            for (v in shape.vertices) {
                assertTrue(hypot(v.x, v.z) < CELL_PITCH * 500)
                assertTrue(v.y >= 0)
            }
            for (n in shape.normals) assertEquals(1f, n.x * n.x + n.y * n.y + n.z * n.z, .0001f)
            for ((i, j, k) in shape.indices.chunked(3)) {
                val a = shape.vertices[i]
                val b = shape.vertices[j]
                val c = shape.vertices[k]
                val normal = (b - a).cross(c - a).unit()
                val expected = shape.normals[i]
                assertTrue(
                    "$kind at $i",
                    normal.x * expected.x + normal.y * expected.y + normal.z * expected.z > 0f
                )
            }
        }
    }
}
