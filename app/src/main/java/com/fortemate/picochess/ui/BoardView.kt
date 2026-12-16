package com.fortemate.picochess.ui

import kotlin.math.*

internal enum class BoardMode(val title: String, val defaults: BoardView) {
    TABLETOP("Tabletop", BoardView(100, 5, 0)),
    COMFORT("Comfort", BoardView(100, 0, 55)),
    FOCUS("Focus", BoardView(115, -15, 65))
}

// Distance is relative to the automatic placement, positive away from the player.
internal data class BoardView(val size: Int, val distance: Int, val tilt: Int) {
    fun bounded() =
        BoardView(size.coerceIn(80, 115), distance.coerceIn(-15, 10), tilt.coerceIn(0, 65))

    val scale
        get() = size / 100f

    val radians
        get() = tilt * PI.toFloat() / 180f

    private val radius
        get() = scale * FRAME_SIDE / 2

    // Keep the near corners out of the side panel, especially at shallow angles.
    val x
        get() = -.28f - .42f * max(0f, scale - 1f)

    val z
        get() = -.095f - distance / 100f

    // Preserve the original Comfort pose. As the near edge approaches, keep the dice visible.
    val y: Float
        get() {
            val near = z + radius * cos(radians)
            val lift = .38f * max(0f, near - .225f)
            val target = radius * sin(radians) + max(-.145f - .119f * sin(radians), -.242f + lift)
            // The emulator clips the far file labels above the volume.
            return min(
                target,
                1.02f -
                    (radius + RAIL_CLEARANCE * scale) * sin(radians) -
                    RAIL_HEIGHT * scale * cos(radians)
            )
        }
}
