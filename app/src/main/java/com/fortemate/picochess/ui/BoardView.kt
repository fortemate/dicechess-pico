package com.fortemate.picochess.ui

import kotlin.math.*

internal const val MAX_PANEL_TILT = 65

internal enum class BoardMode(val title: String, val defaults: BoardView, val panelTilt: Int = 0) {
    TABLETOP("Tabletop", BoardView(100, 0, 0), 35),
    COMFORT("Comfort", BoardView(100, 0, 20)),
    FOCUS("Focus", BoardView(115, -15, 65))
}

// Distance is relative to the automatic placement, positive away from the player.
internal data class BoardView(
    val size: Int,
    val distance: Int,
    val tilt: Int,
    val height: Int = 0,
    val yaw: Int = 0,
    val lateral: Int = 0
) {
    fun bounded() =
        BoardView(
            size.coerceIn(80, 115),
            distance.coerceIn(-15, 10),
            tilt.coerceIn(0, 65),
            height.coerceIn(-20, 20),
            yaw.coerceIn(-45, 45),
            lateral.coerceIn(-30, 30)
        )

    // A routine board reset must not erase a calibrated table.
    fun resetFor(mode: BoardMode, aligning: Boolean) =
        when {
            mode != BoardMode.TABLETOP -> mode.defaults
            aligning -> mode.defaults.copy(size = size, tilt = tilt)
            else -> copy(size = mode.defaults.size, tilt = mode.defaults.tilt)
        }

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

    // Keep the near edge above the tray. Distance translates the pair without changing its height.
    val y: Float
        get() {
            val target = radius * sin(radians) + max(-.145f - .119f * sin(radians), -.242f)
            return min(target, 1.02f - radius * sin(radians))
        }
}

// Local +Z points toward the player. Yaw rotates the pair about their midpoint.
internal data class Placement(
    val mode: BoardMode,
    val view: BoardView,
    private val lesson: Boolean = false
) {
    private val table = mode == BoardMode.TABLETOP
    val boardScale = view.scale * if (table) .443f else 1f
    // Scripted practice dice can tilt with the board. Dynamic dice must always roll on level felt.
    private val tiltedTray = lesson && !table
    val trayPitch = if (tiltedTray) view.radians else 0f
    val trayScale =
        when {
            table -> .27f
            tiltedTray -> .78f
            else -> 1f
        }
    val yaw = view.yaw * PI.toFloat() / 180f

    val y = view.height / 100f
    private val rim = (FRAME_SIDE + .039f) / 2 * boardScale
    // Tray half-depth plus a 3 cm gap from the near edge.
    private val clearance = .345f * trayScale + .03f
    val separation = if (table) rim + clearance else .095f
    // Rotate around a fixed pivot. When resizing, move only the tray along
    // the rotated axis so the board centre stays on its calibrated spot.
    private val nominalGap = (FRAME_SIDE + .039f) * .443f / 2 + clearance
    private val shift = if (table) (separation - nominalGap) / 2 else 0f
    val x = if (table) -.005f + view.lateral / 100f + shift * sin(yaw) else view.x
    val z =
        if (table) view.z + .527f + nominalGap / 2 + shift * cos(yaw) else view.z + separation / 2
    // Keep the controls facing the player, outside the rotated board and tray.
    val panelX: Float
        get() {
            val side = cos(yaw)
            val turn = sin(yaw)
            val boardRight = rim * (side + abs(turn)) - separation / 2 * turn
            val trayRight = trayScale * (.563f * side + .347f * abs(turn)) + separation / 2 * turn
            return x + max(boardRight, trayRight) + .155f
        }

    // Both models have their origin above the bottom of their physical base.
    private val plane = -.518f

    // Keep the bottom controls clear of the table, even when the panel stands upright.
    fun tablePanel(pitch: Int, scale: Float): PanelPose {
        val halfHeight = .56f * scale * cos(Math.toRadians(pitch.toDouble())).toFloat()
        val panelY = y + plane + max(.15f, halfHeight + .012f)
        return PanelPose(panelX, panelY, panelZ, scale, pitch)
    }

    val panelZ = z - separation / 2 * cos(yaw) + .09f
    val boardY =
        if (table) plane + .071f * boardScale * cos(view.radians) + rim * sin(view.radians)
        else view.y
    // Rotate around the felt, not the tray entity origin high above it.
    private val pivot = -TRAY_FELT_Y * trayScale
    val trayY =
        when {
            table -> plane + .708f * trayScale
            tiltedTray -> TRAY_FELT_Y + pivot * cos(trayPitch)
            else -> 0f
        }
    val trayZ = separation / 2 + pivot * sin(trayPitch)
}

// Attachment coordinates in SpatialView space. Pitch is measured back from vertical.
internal data class PanelPose(
    val x: Float,
    val y: Float,
    val z: Float,
    val scale: Float,
    val pitch: Int = 0
) {
    companion object {
        fun game(mode: BoardMode, view: BoardView, tilt: Int = mode.panelTilt): PanelPose {
            val pitch = tilt.coerceIn(0, MAX_PANEL_TILT)
            if (mode != BoardMode.TABLETOP) return PanelPose(.77f, .185f, .02f, 1f, pitch)
            return Placement(mode, view).tablePanel(pitch, .41f)
        }
    }
}

// Lessons have their own temporary view. Switching it must not rewrite a calibrated table.
internal class LessonPlacement(table: Boolean, calibrated: BoardView) {
    val mode = if (table) BoardMode.TABLETOP else BoardMode.FOCUS
    val view =
        if (table) calibrated else BoardView(size = 95, distance = -15, tilt = 60, height = -4)
    val placement = Placement(mode, view, lesson = true)
    val panel =
        if (table) {
            placement.tablePanel(35, .47f).copy(x = placement.panelX + .023f)
        } else PanelPose(.683f, .065f, .18f, 1.36f)
}
