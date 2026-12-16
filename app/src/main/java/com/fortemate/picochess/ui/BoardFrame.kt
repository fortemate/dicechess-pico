package com.fortemate.picochess.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface

internal const val RAIL_CLEARANCE = .112f
internal const val RAIL_HEIGHT = .045f
internal const val PLAY_SIDE = 8 * CELL_PITCH
internal const val FRAME_WIDTH = .068f
internal const val FRAME_SIDE = PLAY_SIDE + 2 * FRAME_WIDTH

/** Both copies face the player sitting on White's side. */
internal enum class BoardEdge(val labels: String) {
    FILES("abcdefgh"),
    RANKS("87654321");

    // One texture per axis, shared by opposite edges. No extra tap targets.
    fun texture(): Bitmap {
        val step = 128
        val length = 8 * step
        val width = (step * FRAME_WIDTH / CELL_PITCH).toInt()
        val horizontal = this == FILES
        val veneer = ClassicMaterials.wood(0xff60311e.toInt(), 5, 1f, length, width)
        val image =
            Bitmap.createBitmap(
                if (horizontal) length else width,
                if (horizontal) width else length,
                Bitmap.Config.ARGB_8888
            )
        val canvas = Canvas(image)
        canvas.save()
        if (!horizontal) {
            canvas.translate(width.toFloat(), 0f)
            canvas.rotate(90f)
        }
        canvas.drawBitmap(veneer, 0f, 0f, null)
        canvas.restore()
        // PICO maps the box top with both texture axes reversed.
        canvas.rotate(180f, image.width / 2f, image.height / 2f)
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textSize = width * .75f
                textAlign = Paint.Align.CENTER
                color = 0xffffe0a4.toInt()
            }
        val baseline = -(paint.ascent() + paint.descent()) / 2
        labels.forEachIndexed { index, label ->
            val center = (index + .5f) * step
            val x = if (horizontal) center else width / 2f
            val y = if (horizontal) width / 2f else center
            canvas.drawText(label.toString(), x, y + baseline, paint)
        }
        return image
    }
}
