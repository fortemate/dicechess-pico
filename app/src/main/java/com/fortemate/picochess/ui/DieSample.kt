package com.fortemate.picochess.ui

import kotlin.math.abs

// Local tray coordinates, before the table preset scales the tray.
internal data class DieSample(val face: Int, val x: Float, val y: Float, val z: Float) {
    fun restingAfter(old: DieSample?) =
        old != null && face != 0 && inside && onFelt && face == old.face && stationary(old)

    private val inside
        get() = abs(x) < .49f && abs(z) < .27f

    private val onFelt
        get() = abs(y + .0975f) < .003f

    private fun stationary(old: DieSample) = abs(x - old.x) < .0006f && abs(z - old.z) < .0006f

    fun diagnosis(old: DieSample?) = buildList {
        if (face == 0) add("tilted")
        if (!inside) add("outside")
        if (!onFelt) add("height")
        if (old != null && face != old.face) add("face changed")
        if (old != null && !stationary(old)) add("moving")
    }
}
