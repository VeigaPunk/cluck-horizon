package com.ds4cc.cluckhorizon.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.ceil
import kotlin.math.max

/** A cached drawing plus its half extents in stage units. */
class Sprite(val bitmap: Bitmap, val halfW: Float, val halfH: Float)

/**
 * Every moving object, rasterized once at the exact device resolution. Rebuild when the scale
 * changes; call [recycle] on the old set.
 */
class Sprites(private val scale: Float) {
    private val rect = RectF()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    /** Hit flash for birds, and a much gentler one for commanders, who are hit many times a second. */
    private val blaze = tintPaint(0.35f, 165f)
    val glint = tintPaint(0.85f, 45f)

    private fun tintPaint(keep: Float, add: Float) = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(
            ColorMatrix(
                floatArrayOf(
                    keep, 0f, 0f, 0f, add,
                    0f, keep, 0f, 0f, add,
                    0f, 0f, keep, 0f, add,
                    0f, 0f, 0f, 1f, 0f,
                )
            )
        )
    }

    val courier = Array(BANKS) { i -> make(32f, 32f) { FlockArt.courier(it, i * 2f / (BANKS - 1) - 1f) } }
    val flames = Array(2) { i -> make(15f, 30f) { FlockArt.flame(it, i == 1) } }
    val birds = Array(3) { type -> Array(FLAPS) { i -> make(38f, 28f) { FlockArt.bird(it, type, i * 2f / (FLAPS - 1) - 1f) } } }
    val debris = Array(3) { v -> make(30f, 30f) { FlockArt.debris(it, v) } }
    val egg = make(17f, 17f) { FlockArt.egg(it, hot = false) }
    val hotEgg = make(17f, 17f) { FlockArt.egg(it, hot = true) }
    val crate = make(31f, 31f) { FlockArt.crate(it) }
    val rations = make(31f, 31f) { FlockArt.rations(it) }
    val missile = make(12f, 20f) { FlockArt.missile(it) }
    val bullets = Array(4) { t -> make(17f, 20f) { FlockArt.bullet(it, t) } }
    val feathers = arrayOf(0xFFFFC069.toInt(), 0xFFFFF3BF.toInt(), 0xFFFF9A4A.toInt())
        .let { tints -> Array(tints.size) { i -> make(12f, 7f) { FlockArt.loneFeather(it, tints[i]) } } }
    val glowWarm = make(24f, 24f) { it.glow(0f, 0f, 24f, 0xFFFFB454.toInt(), 1f) }
    val glowTeal = make(24f, 24f) { it.glow(0f, 0f, 24f, Ink.TEAL_LIGHT, 1f) }
    val glowWhite = make(24f, 24f) { it.glow(0f, 0f, 24f, Ink.WHITE, 1f) }
    val smoke = make(24f, 24f) { it.glow(0f, 0f, 24f, 0xFFB8C4CC.toInt(), 0.55f, 0.2f) }

    private var bossIndex = -1
    private var boss = emptyArray<Sprite>()

    /** Frames of one commander; built on request because only one is ever in play. */
    fun commander(index: Int): Array<Sprite> {
        if (index != bossIndex) {
            boss.forEach { it.bitmap.recycle() }
            boss = Array(BOSS_FRAMES) { i ->
                make(CommanderArt.HALF_W + 4f, CommanderArt.HALF_H + 4f) { CommanderArt.draw(it, index, i * 2f / (BOSS_FRAMES - 1) - 1f) }
            }
            bossIndex = index
        }
        return boss
    }

    fun make(halfW: Float, halfH: Float, draw: (Pen) -> Unit): Sprite {
        val w = max(1, ceil(halfW * 2 * scale).toInt())
        val h = max(1, ceil(halfH * 2 * scale).toInt())
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(scale, scale)
        c.translate(w / scale / 2f, h / scale / 2f)
        draw(Pen(c))
        return Sprite(bmp, w / scale / 2f, h / scale / 2f)
    }

    fun draw(c: Canvas, s: Sprite, x: Float, y: Float, size: Float = 1f, alpha: Float = 1f, flash: Boolean = false, whitePaint: Paint = blaze) {
        rect.set(x - s.halfW * size, y - s.halfH * size, x + s.halfW * size, y + s.halfH * size)
        val p = if (flash) whitePaint else paint
        p.alpha = (alpha * 255).toInt().coerceIn(0, 255)
        c.drawBitmap(s.bitmap, null, rect, p)
    }

    fun drawTurned(
        c: Canvas, s: Sprite, x: Float, y: Float, degrees: Float,
        size: Float = 1f, alpha: Float = 1f, flash: Boolean = false, stretchY: Float = 1f, whitePaint: Paint = blaze,
    ) {
        c.save()
        c.translate(x, y)
        c.rotate(degrees)
        if (stretchY != 1f) c.scale(1f, stretchY)
        draw(c, s, 0f, 0f, size, alpha, flash, whitePaint)
        c.restore()
    }

    fun recycle() {
        fun all(vararg s: Sprite) = s.forEach { it.bitmap.recycle() }
        all(*courier, *flames, *debris, *bullets, *feathers, *boss)
        birds.forEach { all(*it) }
        all(egg, hotEgg, crate, rations, missile, glowWarm, glowTeal, glowWhite, smoke)
        boss = emptyArray()
        bossIndex = -1
    }

    companion object {
        const val BANKS = 7
        const val FLAPS = 5
        const val BOSS_FRAMES = 5
    }
}
