package com.fortemate.picochess.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.core.graphics.createBitmap
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*
import kotlin.math.*
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

// A visual child only. No collider, input target or physical body.
internal class TrayNotice(
    parent: Entity,
    lift: Float,
    text: String = "↻ Rolling again…",
    z: Float = -.332f
) {
    private val material =
        UnlitMaterial.create(BlendingMode.TRANSPARENT).apply {
            setBaseColor(Color4(1f, 1f, 1f, 1f))
            setBaseColorTexture(TextureResource.create(noticeTexture(text)))
        }
    private val sign = Entity()
    private var shownAt = 0L
    private var alpha = 0f

    init {
        sign.components.set(ModelComponent(MeshResource.createPlane(.72f, .144f, 0f), material))
        sign.components.get<TransformComponent>()!!.apply {
            setPosition(Vector3(0f, lift + .024f, z))
        }
        facePlayer(BoardMode.TABLETOP)
        parent.addChild(sign)
        hide()
    }

    fun facePlayer(mode: BoardMode, parentPitch: Float = 0f) {
        val pitch = if (mode == BoardMode.TABLETOP) -70.0 else -25.0
        val half = (Math.toRadians(pitch).toFloat() - parentPitch) / 2
        sign.components
            .get<TransformComponent>()!!
            .setQuaternion(Quat(sin(half), 0f, 0f, cos(half)))
    }

    fun show() {
        sign.enabled = true
        alpha = 1f
        material.setOpacity(alpha)
    }

    fun hide() {
        sign.enabled = false
        alpha = 0f
        material.setOpacity(0f)
    }

    suspend fun update(visible: Boolean) {
        if (visible) {
            sign.enabled = true
            android.util.Log.i("DiceLab", "Showing retry notice")
            shownAt = SystemClock.elapsedRealtime()
        } else {
            if (!sign.selfEnabled) return
            val elapsed = (SystemClock.elapsedRealtime() - shownAt).milliseconds
            if (elapsed < 2.seconds) delay(2.seconds - elapsed)
        }
        val start = alpha
        val target = if (visible) 1f else 0f
        for (frame in 1..10) {
            alpha = start + (target - start) * frame / 10f
            material.setOpacity(alpha)
            delay(16.milliseconds)
        }
        if (!visible) hide()
    }
}

@Composable
internal fun RetryNotice(tray: DiceTray, retrying: Boolean) {
    DisposableEffect(tray) { onDispose { tray.notice.hide() } }
    LaunchedEffect(tray, retrying) { tray.notice.update(retrying) }
}

private fun noticeTexture(text: String): Bitmap {
    val bitmap = createBitmap(800, 160)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = 0xe611232b.toInt()
    canvas.drawRoundRect(2f, 2f, 798f, 158f, 76f, 76f, paint)
    paint.color = 0xffffbd72.toInt()
    paint.textSize = 82f
    paint.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    paint.textAlign = Paint.Align.CENTER
    canvas.drawText(text, 400f, 80f - (paint.ascent() + paint.descent()) / 2, paint)
    return bitmap
}
