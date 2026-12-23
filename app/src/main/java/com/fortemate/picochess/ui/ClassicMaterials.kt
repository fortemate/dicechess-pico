package com.fortemate.picochess.ui

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withRotation
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.Color4
import kotlin.math.*
import kotlin.random.Random

/** Veneer cut from a continuous strip. Each square samples a different section. */
internal object ClassicMaterials {
    fun wood(
        base: Int,
        seed: Int,
        strength: Float = 1f,
        length: Int = 512,
        width: Int = 256
    ): Bitmap {
        val random = Random(seed)
        val knots =
            FloatArray(length) { x ->
                (4 * sin(x * .016 + seed) + 2 * sin(x * .037) + .7 * sin(x * .09)).toFloat()
            }
        val wave = FloatArray(width) { y -> sin(y * .045 + seed).toFloat() }
        val fibers =
            FloatArray(width * 4 + 128) { i ->
                (4 * sin(i * .074 + 1.6 * sin(i * .018)) +
                        3 * sin(i * .217) +
                        3 * sin(i * .031) +
                        random.nextInt(-8, 9))
                    .toFloat()
            }
        val palette =
            IntArray(101) { index ->
                val delta = ((index - 50) * strength).roundToInt()
                fun shade(value: Int) = (value + delta).coerceIn(0, 255)
                Color.rgb(shade(Color.red(base)), shade(Color.green(base)), shade(Color.blue(base)))
            }
        val pixels = IntArray(length * width)
        for (y in 0 until width) for (x in 0 until length) {
            val t = 64 + y * 4 + knots[x] * (3 + wave[y])
            val i = t.toInt()
            val grain = fibers[i] + (fibers[i + 1] - fibers[i]) * (t - i)
            val pore = if (random.nextInt(51) == 0) -14 else random.nextInt(-5, 6)
            pixels[y * length + x] = palette[(50 + grain.toInt() + pore).coerceIn(0, 100)]
        }
        return Bitmap.createBitmap(pixels, length, width, Bitmap.Config.ARGB_8888)
    }

    fun surface(image: Bitmap, roughness: Float = .55f) =
        PhysicallyBasedMaterial.create(BlendingMode.OPAQUE).apply {
            setBaseColor(Color4(1f, 1f, 1f, 1f))
            setBaseColorTexture(TextureResource.create(image))
            setRoughness(roughness)
        }

    fun squares(): Bitmap {
        val step = 128
        val side = 8 * step
        val result = createBitmap(side, side)
        val canvas = android.graphics.Canvas(result)
        val maple = wood(0xfff0d7a4.toInt(), 14, .73f, side, side)
        val walnut = wood(0xff915333.toInt(), 32, 1.15f, side, side)
        for (row in 0..7) for (col in 0..7) {
            val x = col * step
            val y = row * step
            val src = android.graphics.Rect(x, y, x + step, y + step)
            if ((row + col) % 2 == 0) canvas.drawBitmap(maple, src, src, null)
            else
                canvas.withRotation(90f, x + step / 2f, y + step / 2f) {
                    drawBitmap(walnut, src, src, null)
                }
        }
        return result
    }

    fun felt(): Bitmap {
        val rnd = Random(81)
        val pixels =
            IntArray(512 * 256) {
                val n = rnd.nextInt(-15, 16)
                Color.rgb(21 + n, 102 + n, 77 + n)
            }
        return Bitmap.createBitmap(pixels, 512, 256, Bitmap.Config.ARGB_8888)
    }
}
