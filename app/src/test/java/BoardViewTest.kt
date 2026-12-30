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
        assertEquals(20, normal.tilt)
        assertEquals(.004f, normal.y, .002f)
        assertEquals(-.095f, normal.z, .001f)
        assertTrue(large.scale > normal.scale && large.z > normal.z)
        for (mode in BoardMode.entries) assertEquals(mode.defaults, mode.defaults.bounded())
    }

    @Test
    fun adjustmentsStayWithinBounds() {
        assertEquals(BoardView(80, -15, 0), BoardView(20, -40, -10).bounded())
        assertEquals(BoardView(115, 10, 65), BoardView(160, 60, 90).bounded())
        for (size in 80..115 step 5) for (distance in -15..10 step 5) for (tilt in 0..65 step 5) {
            val v = BoardView(size, distance, tilt)
            val r = v.scale * FRAME_SIDE / 2
            assertTrue(v.y + r * sin(v.radians) <= 1.021f)
            assertTrue(v.z - r * cos(v.radians) >= -1f)
            assertTrue(v.z + r * cos(v.radians) <= .695f)
            assertTrue(v.y - r * sin(v.radians) >= -.280f)
            assertTrue(v.x + r <= .311f)
            assertTrue(v.copy(distance = distance + 5).z < v.z)
        }
    }

    @Test
    fun translationAndYawAreSharedAcrossModes() {
        for (mode in BoardMode.entries) {
            val a = mode.defaults.copy(distance = 0)
            val before = Placement(mode, a)
            val after = Placement(mode, a.copy(distance = 10, height = 15, yaw = -30))
            assertEquals(.15f, after.y - before.y, .00001f)
            assertEquals(-.1f, after.z - before.z, .00001f)
            assertEquals(-PI.toFloat() / 6, after.yaw, .00001f)
            assertEquals(before.separation, after.separation, 0f)
            assertEquals(before.boardY, after.boardY, 0f)
            assertEquals(before.trayY, after.trayY, 0f)
            assertEquals(20, a.copy(height = 99).bounded().height)
            assertEquals(-45, a.copy(yaw = -90).bounded().yaw)
        }
    }

    @Test
    fun tabletopKeepsBothBasesOnTheSamePlane() {
        for (size in 80..115 step 5) for (tilt in 0..65 step 5) {
            val view = BoardView(size, 0, tilt)
            val pose = Placement(BoardMode.TABLETOP, view)
            val rim = (FRAME_SIDE + .039f) / 2 * pose.boardScale
            val bottom =
                pose.boardY - rim * sin(view.radians) - .071f * pose.boardScale * cos(view.radians)
            assertEquals(pose.trayY - .708f * pose.trayScale, bottom, .00001f)
            assertTrue(pose.separation > rim + .345f * pose.trayScale)
        }
    }

    @Test
    fun panelClearsTheRotatedSet() {
        for (size in 80..115 step 5) for (yaw in -45..45 step 5) {
            val p = Placement(BoardMode.TABLETOP, BoardView(size, 0, 0, yaw = yaw))
            val edge = p.panelX - .14f
            val rim = (FRAME_SIDE + .039f) * p.boardScale / 2
            for (sign in listOf(-1, 1)) {
                val board = rim * cos(p.yaw) + (sign * rim - p.separation / 2) * sin(p.yaw)
                val tray =
                    .563f * p.trayScale * cos(p.yaw) +
                        (sign * .347f * p.trayScale + p.separation / 2) * sin(p.yaw)
                assertTrue(p.x + max(board, tray) < edge)
            }
        }
    }

    @Test
    fun tableCalibrationSurvivesBoardReset() {
        val calibrated = BoardView(115, 5, 25, 4, -15, -12)
        val mode = BoardMode.TABLETOP
        assertEquals(calibrated.copy(size = 100, tilt = 0), calibrated.resetFor(mode, false))
        assertEquals(BoardView(115, 0, 25), calibrated.resetFor(mode, true))
        assertEquals(BoardMode.FOCUS.defaults, calibrated.resetFor(BoardMode.FOCUS, false))
        assertEquals(-30, calibrated.copy(lateral = -45).bounded().lateral)
        assertEquals(30, calibrated.copy(lateral = 45).bounded().lateral)
    }

    @Test
    fun boardStaysCentredWhenResizedAfterRotation() {
        for (yaw in -45..45 step 5) {
            fun pose(size: Int, side: Int) =
                Placement(BoardMode.TABLETOP, BoardView(size, 5, 0, 4, yaw, side))
            val a = pose(100, 0)
            for (size in 80..115 step 5) {
                val b = pose(size, -12)
                assertEquals(
                    a.x - a.separation / 2 * sin(a.yaw) - .12f,
                    b.x - b.separation / 2 * sin(b.yaw),
                    .00001f
                )
                assertEquals(
                    a.z - a.separation / 2 * cos(a.yaw),
                    b.z - b.separation / 2 * cos(b.yaw),
                    .00001f
                )
            }
        }
    }

    @Test
    fun frontLessonIsUprightAndIndependentOfTableCalibration() {
        val offset = BoardView(115, 10, 0, -20, 45, -30)
        val lesson = LessonPlacement(false, offset)
        val second = LessonPlacement(false, BoardMode.TABLETOP.defaults)
        assertEquals(second.view, lesson.view)
        assertEquals(second.panel, lesson.panel)
        assertEquals(0, lesson.panel.pitch)
        assertTrue(lesson.panel.scale > PanelPose.game(lesson.mode, lesson.view).scale)
        assertTrue(lesson.view.tilt >= 45)
        assertEquals(lesson.view.bounded(), lesson.view)
        val board = Placement(lesson.mode, lesson.view)
        val right = board.x + (FRAME_SIDE + .039f) * board.boardScale / 2
        // Allow for the width of the panel and perspective at the near edge.
        assertTrue(lesson.panel.x - .28f * lesson.panel.scale > right)
    }

    @Test
    fun tableLessonUsesCalibratedSetAndRaisesOnlyThePanel() {
        val saved = BoardView(105, 5, 15, 8, -20, 6)
        val lesson = LessonPlacement(true, saved)
        assertEquals(BoardMode.TABLETOP, lesson.mode)
        assertEquals(saved, lesson.view)
        val usual = PanelPose.game(BoardMode.TABLETOP, saved)
        assertTrue(lesson.panel.y > usual.y)
        assertEquals(35, lesson.panel.pitch)
        assertEquals(35, usual.pitch)
        assertTrue(lesson.panel.scale > usual.scale)
        assertTrue(lesson.panel.x - .28f * lesson.panel.scale >= usual.x - .28f * usual.scale)
    }

    @Test
    fun panelTiltIsIndependentOfBoardTiltAndHasSafeLimits() {
        for (mode in BoardMode.entries) {
            val view = mode.defaults.copy(tilt = 50)
            val initial = PanelPose.game(mode, view)
            assertEquals(if (mode == BoardMode.TABLETOP) 35 else 0, initial.pitch)
            for (degrees in -5..70 step 5) {
                val panel = PanelPose.game(mode, view, degrees)
                assertEquals(degrees.coerceIn(0, 65), panel.pitch)
                assertEquals(initial.x, panel.x, 0f)
                assertEquals(initial.z, panel.z, 0f)
                assertEquals(initial.scale, panel.scale, 0f)
            }
        }
    }

    @Test
    fun tableControlsClearTheTrayBaseAtEveryTiltAndCalibrationHeight() {
        for (height in -20..20) {
            val view = BoardMode.TABLETOP.defaults.copy(height = height)
            val placement = Placement(BoardMode.TABLETOP, view)
            val surface = placement.y + placement.trayY - .708f * placement.trayScale
            fun checkClearance(panel: PanelPose) {
                val bottom =
                    panel.y - .56 * panel.scale * cos(Math.toRadians(panel.pitch.toDouble()))
                assertTrue("height=$height panel=$panel", bottom - surface >= .012 - .00001)
            }
            for (pitch in 0..65 step 5) checkClearance(
                PanelPose.game(BoardMode.TABLETOP, view, pitch)
            )
            checkClearance(LessonPlacement(true, view).panel)
        }
    }

    @Test
    fun frontLessonRotatesTrayAroundFeltAndClearsBoard() {
        val pose = LessonPlacement(false, BoardMode.TABLETOP.defaults).placement
        assertEquals(pose.view.radians, pose.trayPitch, .00001f)
        val felt = TRAY_FELT_Y * pose.trayScale
        val y = pose.trayY + felt * cos(pose.trayPitch)
        val z = pose.trayZ + felt * sin(pose.trayPitch)
        assertEquals(TRAY_FELT_Y, y, .00001f)
        assertEquals(pose.separation / 2, z, .00001f)
        val top = y + pose.trayScale * (.345f * sin(pose.trayPitch) + .125f * cos(pose.trayPitch))
        val rim = (FRAME_SIDE + .039f) / 2
        val base =
            pose.boardY -
                pose.boardScale * (rim * sin(pose.view.radians) + .071f * cos(pose.view.radians))
        assertTrue(top < base)
    }

    @Test
    fun everyPhysicalRollAndTableLessonKeepTrayLevel() {
        for (mode in BoardMode.entries) {
            for (tilt in 0..65 step 5) {
                val view = mode.defaults.copy(tilt = tilt)
                val game = Placement(mode, view)
                assertEquals(0f, game.trayPitch, 0f)
                assertEquals(game.separation / 2, game.trayZ, 0f)
                if (mode == BoardMode.TABLETOP) {
                    val table = LessonPlacement(true, view).placement
                    assertEquals(0f, table.trayPitch, 0f)
                    assertEquals(game.trayY, table.trayY, 0f)
                    assertEquals(game.trayZ, table.trayZ, 0f)
                }
            }
        }
    }
}
