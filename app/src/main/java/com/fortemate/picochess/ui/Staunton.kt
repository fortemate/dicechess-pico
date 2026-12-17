package com.fortemate.picochess.ui

import kotlin.math.*

/**
 * Horizontal sections of a turned piece, in millimetres. Offset and depth allow the same
 * construction to carve the neck and muzzle of the horse.
 */
internal object Staunton {
    data class Ring(val y: Int, val radius: Int, val offset: Int = 0, val depth: Int = radius)

    data class Point(val x: Float, val y: Float, val z: Float) {
        operator fun minus(p: Point) = Point(x - p.x, y - p.y, z - p.z)

        fun cross(p: Point) = Point(y * p.z - z * p.y, z * p.x - x * p.z, x * p.y - y * p.x)

        fun unit(): Point {
            val length = sqrt(x * x + y * y + z * z)
            require(length > 0)
            return Point(x / length, y / length, z / length)
        }
    }

    data class Shape(val vertices: List<Point>, val normals: List<Point>, val indices: List<Int>)

    fun body(kind: Char): Shape {
        val foot =
            listOf(
                Ring(0, 39),
                Ring(2, 43),
                Ring(5, 45),
                Ring(9, 45),
                Ring(12, 43),
                Ring(14, 39),
                Ring(16, 38),
                Ring(18, 40),
                Ring(21, 40),
                Ring(24, 37),
                Ring(27, 31),
                Ring(29, 30)
            )
        val stem =
            listOf(
                Ring(31, 32),
                Ring(34, 32),
                Ring(36, 28),
                Ring(40, 24),
                Ring(47, 19),
                Ring(58, 15),
                Ring(70, 14),
                Ring(78, 16),
                Ring(81, 20),
                Ring(83, 27),
                Ring(86, 30),
                Ring(89, 29),
                Ring(91, 23)
            )
        val rings =
            when (kind) {
                'P' ->
                    listOf(
                        Ring(0, 32),
                        Ring(3, 36),
                        Ring(8, 36),
                        Ring(11, 34),
                        Ring(14, 30),
                        Ring(16, 31),
                        Ring(19, 31),
                        Ring(22, 25),
                        Ring(26, 21),
                        Ring(33, 16),
                        Ring(42, 13),
                        Ring(47, 15),
                        Ring(50, 21),
                        Ring(53, 23),
                        Ring(56, 21),
                        Ring(58, 14),
                        Ring(59, 11)
                    )
                'R' ->
                    foot +
                        listOf(
                            Ring(34, 30),
                            Ring(39, 28),
                            Ring(67, 26),
                            Ring(71, 29),
                            Ring(73, 34),
                            Ring(76, 36),
                            Ring(79, 36),
                            Ring(81, 33),
                            Ring(83, 37),
                            Ring(94, 37),
                            Ring(95, 34)
                        )
                'B' ->
                    foot +
                        stem.dropLast(5) +
                        listOf(
                            Ring(80, 26),
                            Ring(84, 28),
                            Ring(87, 23),
                            Ring(89, 15),
                            Ring(92, 17),
                            Ring(97, 23),
                            Ring(104, 26),
                            Ring(111, 25),
                            Ring(119, 21),
                            Ring(130, 12),
                            Ring(137, 6),
                            Ring(140, 4)
                        )
                'Q' ->
                    foot +
                        stem +
                        listOf(
                            Ring(94, 20),
                            Ring(98, 20),
                            Ring(100, 25),
                            Ring(103, 26),
                            Ring(106, 23),
                            Ring(113, 22),
                            Ring(121, 26),
                            Ring(132, 34),
                            Ring(135, 34),
                            Ring(135, 27),
                            Ring(131, 19),
                            Ring(134, 14),
                            Ring(138, 11)
                        )
                'K' ->
                    foot +
                        stem +
                        listOf(
                            Ring(94, 19),
                            Ring(98, 19),
                            Ring(101, 25),
                            Ring(104, 27),
                            Ring(107, 25),
                            Ring(110, 23),
                            Ring(119, 29),
                            Ring(124, 32),
                            Ring(129, 32),
                            Ring(131, 29),
                            Ring(133, 19),
                            Ring(136, 15),
                            Ring(138, 9)
                        )
                'N' ->
                    foot +
                        listOf(Ring(32, 34), Ring(36, 36), Ring(40, 33)) +
                        listOf(
                            Ring(42, 31, 0, 22),
                            Ring(51, 29, -5, 20),
                            Ring(64, 24, -10, 17),
                            Ring(78, 20, -13, 15),
                            Ring(92, 20, -11, 15),
                            Ring(106, 22, -6, 16),
                            Ring(119, 20, -2, 15),
                            Ring(127, 14, 0, 12),
                            Ring(131, 7, 0, 8)
                        )
                else -> error("Unknown piece $kind")
            }
        return turn(rings)
    }

    fun muzzle() =
        turn(
            listOf(
                Ring(81, 6, 36, 7),
                Ring(84, 11, 35, 11),
                Ring(90, 14, 33, 12),
                Ring(96, 17, 29, 12),
                Ring(101, 22, 21, 14),
                Ring(111, 19, 15, 16),
                Ring(120, 15, 10, 15),
                Ring(127, 8, 6, 10)
            )
        )

    // One convex target per piece, in the same local millimetres as the carving.
    // Include the separate ornaments (cross, crown, muzzle) without filling the square.
    fun target(kind: Char): Shape {
        val foot = if (kind == 'P') 38 else 47
        val top =
            when (kind) {
                'P' -> listOf(Ring(81, 26), Ring(103, 13))
                'R' -> listOf(Ring(111, 41))
                'B' -> listOf(Ring(110, 29), Ring(152, 12))
                'N' -> listOf(Ring(94, 48, 4, 25), Ring(146, 18))
                'Q' -> listOf(Ring(145, 38), Ring(159, 15))
                'K' -> listOf(Ring(131, 35), Ring(168, 23), Ring(179, 11))
                else -> error("Unknown piece $kind")
            }
        return turn(listOf(Ring(0, foot), Ring(16, foot)) + top, 16)
    }

    private fun turn(rings: List<Ring>, sides: Int = 32): Shape {
        val points = mutableListOf<Point>()
        val normals = mutableListOf<Point>()
        val indices = mutableListOf<Int>()
        fun point(i: Int, j: Int) = ringPoint(rings[i], j, sides)
        for (i in rings.indices) for (j in 0 until sides) {
            val p = point(i, j)
            val vertical = point(min(i + 1, rings.lastIndex), j) - point(max(i - 1, 0), j)
            val tangent = point(i, j + 1) - point(i, j - 1)
            normals += vertical.cross(tangent).unit()
            points += p
            if (i > 0) indices.addAll(sideTriangles(i, j, sides))
        }
        for (top in listOf(false, true)) {
            val start = points.size
            val row = if (top) rings.lastIndex else 0
            val normal = Point(0f, if (top) 1f else -1f, 0f)
            points += Point(rings[row].offset.toFloat(), rings[row].y.toFloat(), 0f)
            normals += normal
            for (j in 0 until sides) {
                points += point(row, j)
                normals += normal
                val a = start + 1 + j
                val b = start + 1 + (j + 1) % sides
                indices.addAll(capTriangle(top, start, a, b))
            }
        }
        return Shape(points, normals, indices)
    }

    private fun capTriangle(top: Boolean, start: Int, a: Int, b: Int) =
        if (top) listOf(start, b, a) else listOf(start, a, b)

    private fun sideTriangles(i: Int, j: Int, sides: Int): List<Int> {
        val a = (i - 1) * sides + j
        val b = (i - 1) * sides + (j + 1) % sides
        return listOf(a, a + sides, b, b, a + sides, b + sides)
    }

    private fun ringPoint(r: Ring, j: Int, sides: Int): Point {
        val a = 2 * PI * j / sides
        return Point(
            (r.offset + r.radius * cos(a)).toFloat(),
            r.y.toFloat(),
            (r.depth * sin(a)).toFloat()
        )
    }
}
