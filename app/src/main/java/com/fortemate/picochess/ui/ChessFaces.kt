package com.fortemate.picochess.ui

import com.pico.spatial.core.math.*
import kotlin.math.*

internal fun chessSymbol(face: Int) = "♟♞♝♜♛♚"[face - 1].toString() + "\uFE0E"

// Local +Z faces out. The same rotation places the pips and determines the roll.
internal enum class ChessFace(val pips: String, pitch: Int = 0, yaw: Int = 0) {
    PAWN("4", pitch = -90),
    KNIGHT("08"),
    BISHOP("048", yaw = 90),
    ROOK("0268", yaw = -90),
    QUEEN("02468", yaw = 180),
    KING("023568", pitch = 90);

    val rotation: Quat
    val normal: Vector3

    init {
        val x = Math.toRadians(pitch.toDouble()).toFloat() / 2
        val y = Math.toRadians(yaw.toDouble()).toFloat() / 2
        rotation = Quat(sin(x), sin(y), 0f, cos(x + y))
        normal = rotation.rotateVector(Vector3(0f, 0f, 1f))
    }

    fun dotPosition(dot: Char): Vector3 {
        val index = dot.digitToInt()
        return rotation.rotateVector(
            Vector3((index % 3 - 1) * .028f, (index / 3 - 1) * .028f, .048f)
        )
    }
}
