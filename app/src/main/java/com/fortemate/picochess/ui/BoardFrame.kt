package com.fortemate.picochess.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface

internal const val FAR_MARGIN = .134f
internal const val PLAY_SIDE = 8 * CELL_PITCH
internal const val FRAME_WIDTH = .068f
internal const val FRAME_SIDE = PLAY_SIDE + 2 * FRAME_WIDTH

/** Both copies face the player sitting on White's side. */
internal enum class BoardEdge(val labels: String) {
    FILES("abcdefgh"),
    RANKS("87654321");

    fun draw(canvas: Canvas, step: Float, edge: Float, paint: Paint) {
        val baseline = -(paint.ascent() + paint.descent()) / 2
        labels.forEachIndexed { index, label ->
            val center = (index - 3.5f) * step
            val x = if (this == FILES) center else edge
            val y = if (this == FILES) edge else center
            canvas.drawText(label.toString(), x, y + baseline, paint)
        }
    }
}

/** All inlays share the playing surface. The extra margin is behind rank eight only. */
internal fun classicTop(): Bitmap {
    val squares = ClassicMaterials.squares()
    val scale = squares.width / PLAY_SIDE
    val width = (FRAME_SIDE * scale).toInt()
    val height = ((FRAME_SIDE + FAR_MARGIN) * scale).toInt()
    val image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(image)
    canvas.drawBitmap(ClassicMaterials.wood(0xff60311e.toInt(), 8, 1f, width, height), 0f, 0f, null)
    // The box top reverses both axes. Centre the drawing on the 64 playable squares.
    canvas.rotate(180f, width / 2f, height / 2f)
    canvas.translate(width / 2f, height - width / 2f)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xffd69a58.toInt() }
    val half = squares.width / 2f
    val border = half + scale * .003f
    canvas.drawRect(-border, -border, border, border, paint)
    canvas.drawBitmap(squares, -half, -half, null)
    val offset = half + FRAME_WIDTH * scale / 2
    val far = -offset - FAR_MARGIN * scale
    for (x in listOf(-offset, offset)) for (y in listOf(far, offset)) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(45f)
        val r = .011f * scale
        canvas.drawRect(-r, -r, r, r, paint)
        canvas.restore()
    }
    paint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    paint.textSize = FRAME_WIDTH * scale * .75f
    paint.textAlign = Paint.Align.CENTER
    paint.color = 0xffffe0a4.toInt()
    for (y in listOf(far, offset)) BoardEdge.FILES.draw(canvas, CELL_PITCH * scale, y, paint)
    for (x in listOf(-offset, offset)) BoardEdge.RANKS.draw(canvas, CELL_PITCH * scale, x, paint)
    return image
}
