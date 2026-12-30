package com.fortemate.picochess.ui

import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class TabletopPlacementTest {
    private val tolerance = .00001f

    @Test
    fun flatBoardLeavesThreeCentimetresToTrayWallAtEverySize() {
        val initial = Placement(BoardMode.TABLETOP, BoardMode.TABLETOP.defaults)
        for (size in 80..115 step 5) {
            val pose = Placement(BoardMode.TABLETOP, BoardView(size, 0, 0))
            assertEquals(initial.trayScale, pose.trayScale, tolerance)
            assertEquals(initial.boardScale * size / 100f, pose.boardScale, tolerance)
            // Include the two frame layers and the full depth of the tray side walls.
            val boardDepth = (FRAME_SIDE + .016f + .023f) * pose.boardScale
            val trayDepth = .69f * pose.trayScale
            val gap = pose.separation - (boardDepth + trayDepth) / 2
            assertEquals("size=$size", .03f, gap, tolerance)
        }
    }

    @Test
    fun yawKeepsCalibratedPivotFixedAndTrayOnPlayerSide() {
        val calibrated = BoardView(100, 10, 0, -20, lateral = 30)
        val straight = Placement(BoardMode.TABLETOP, calibrated)
        for (yaw in -45..45 step 5) {
            val pose = Placement(BoardMode.TABLETOP, calibrated.copy(yaw = yaw))
            assertEquals("pivot X at $yaw", straight.x, pose.x, tolerance)
            assertEquals("pivot Z at $yaw", straight.z, pose.z, tolerance)
            val angle = Math.toRadians(yaw.toDouble())
            val dx = pose.separation * sin(pose.yaw)
            val dz = pose.separation * cos(pose.yaw)
            assertEquals(straight.separation * sin(angle), dx.toDouble(), tolerance.toDouble())
            assertEquals(straight.separation * cos(angle), dz.toDouble(), tolerance.toDouble())
        }
    }

    @Test
    fun calibrationTranslatesBoardTrayAndPanelTogetherAfterResizingAndTurning() {
        val view = BoardView(115, 0, 35, yaw = -45)
        val start = Placement(BoardMode.TABLETOP, view)
        val end =
            Placement(BoardMode.TABLETOP, view.copy(lateral = -30, distance = -15, height = 20))
        assertEquals(-.30f, end.x - start.x, tolerance)
        assertEquals(.15f, end.z - start.z, tolerance)
        assertEquals(.20f, end.y - start.y, tolerance)
        assertEquals(-.30f, end.panelX - start.panelX, tolerance)
        assertEquals(.15f, end.panelZ - start.panelZ, tolerance)
        val before = PanelPose.game(start.mode, start.view)
        val after = PanelPose.game(end.mode, end.view)
        assertEquals(.20f, after.y - before.y, tolerance)
        assertEquals(start.boardY, end.boardY, tolerance)
        assertEquals(start.trayY, end.trayY, tolerance)
        assertEquals(start.separation, end.separation, tolerance)
        assertEquals(start.yaw, end.yaw, tolerance)
    }
}
