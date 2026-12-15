package com.fortemate.picochess.ui

internal const val CELL_PITCH = .122f

/** Board-local metres. Negative X/Z is a8. Far edges are exclusive. */
internal fun boardSquare(x: Float, z: Float): String? {
    val half = 4 * CELL_PITCH
    if (!(x >= -half && x < half && z >= -half && z < half)) return null
    fun index(v: Float) = kotlin.math.floor(v.toDouble() / CELL_PITCH).toInt() + 4
    return "${'a' + index(x)}${8 - index(z)}"
}
