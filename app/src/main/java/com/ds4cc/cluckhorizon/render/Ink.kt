package com.ds4cc.cluckhorizon.render

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.sin

/** Shared palette. Birds live in the warm half, the courier in the teal half, so sides never mix. */
object Ink {
    const val NIGHT = 0xFF04161A.toInt()
    const val TEAL = 0xFF20C997.toInt()
    const val TEAL_LIGHT = 0xFF63E6BE.toInt()
    const val TEAL_DARK = 0xFF0B7A5E.toInt()
    const val TEAL_INK = 0xFF04241C.toInt()
    const val ORANGE = 0xFFFFA94D.toInt()
    const val ORANGE_DARK = 0xFFE8590C.toInt()
    const val YELLOW = 0xFFFFE066.toInt()
    const val GOLD = 0xFFFFC92A.toInt()
    const val CREAM = 0xFFFFF4DC.toInt()
    const val PAPER = 0xFFF6E9CC.toInt()
    const val PAPER_SHADE = 0xFFE3CFA4.toInt()
    const val BROWN = 0xFF3A1C05.toInt()
    const val RED = 0xFFE03131.toInt()
    const val WHITE = 0xFFFFFFFF.toInt()
}

fun Int.withAlpha(alpha: Float): Int = (this and 0xFFFFFF) or ((alpha.coerceIn(0f, 1f) * 255).toInt() shl 24)

fun mix(a: Int, b: Int, t: Float): Int {
    fun ch(shift: Int): Int {
        val x = a ushr shift and 0xFF
        val y = b ushr shift and 0xFF
        return (x + (y - x) * t).toInt().coerceIn(0, 255) shl shift
    }
    return ch(24) or ch(16) or ch(8) or ch(0)
}

fun lighten(c: Int, t: Float) = mix(c, c or 0xFFFFFF, t)
fun darken(c: Int, t: Float) = mix(c, c and 0xFF000000.toInt(), t)

/**
 * Draws outlined, softly shaded cartoon shapes. Used only while building cached bitmaps, so it is
 * free to allocate gradients and paths.
 */
class Pen(val canvas: Canvas) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val bounds = RectF()

    /** Outline used by [shape], [oval] and [box] unless overridden. */
    var outline = Ink.BROWN
    var outlineW = 2f

    fun path(build: Path.() -> Unit): Path = Path().apply(build)

    fun shape(p: Path, top: Int, bottom: Int = top, edge: Int = outline, w: Float = outlineW) {
        p.computeBounds(bounds, true)
        fill.shader = if (top == bottom) null else
            LinearGradient(0f, bounds.top, 0f, bounds.bottom, top, bottom, Shader.TileMode.CLAMP)
        fill.color = top
        canvas.drawPath(p, fill)
        fill.shader = null
        if (w > 0f) stroke(p, edge, w)
    }

    fun shape(top: Int, bottom: Int = top, edge: Int = outline, w: Float = outlineW, build: Path.() -> Unit) =
        shape(path(build), top, bottom, edge, w)

    fun oval(cx: Float, cy: Float, rx: Float, ry: Float, top: Int, bottom: Int = top, edge: Int = outline, w: Float = outlineW) =
        shape(path { addOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), Path.Direction.CW) }, top, bottom, edge, w)

    fun box(l: Float, t: Float, r: Float, b: Float, radius: Float, top: Int, bottom: Int = top, edge: Int = outline, w: Float = outlineW) =
        shape(path { addRoundRect(RectF(l, t, r, b), radius, radius, Path.Direction.CW) }, top, bottom, edge, w)

    fun poly(top: Int, bottom: Int, vararg xy: Float, edge: Int = outline, w: Float = outlineW) = shape(top, bottom, edge, w) {
        moveTo(xy[0], xy[1])
        for (i in 2 until xy.size step 2) lineTo(xy[i], xy[i + 1])
        close()
    }

    fun stroke(p: Path, color: Int, w: Float) {
        line.color = color
        line.strokeWidth = w
        canvas.drawPath(p, line)
    }

    fun stroke(color: Int, w: Float, build: Path.() -> Unit) = stroke(path(build), color, w)

    fun dot(cx: Float, cy: Float, r: Float, color: Int) {
        fill.shader = null
        fill.color = color
        canvas.drawCircle(cx, cy, r, fill)
    }

    /** Radial glow fading to nothing at [r]. */
    fun glow(cx: Float, cy: Float, r: Float, color: Int, strength: Float = 1f, core: Float = 0f) {
        fill.color = Ink.WHITE
        fill.shader = RadialGradient(
            cx, cy, r, intArrayOf(color.withAlpha(strength), color.withAlpha(strength), color.withAlpha(0f)),
            floatArrayOf(0f, core, 1f), Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, r, fill)
        fill.shader = null
    }

    /** Same drawing twice, once mirrored around x = 0. The lambda gets the side, -1 or 1. */
    inline fun both(draw: (Float) -> Unit) {
        draw(1f)
        canvas.save()
        canvas.scale(-1f, 1f)
        draw(-1f)
        canvas.restore()
    }

    inline fun at(x: Float, y: Float, degrees: Float = 0f, sx: Float = 1f, sy: Float = sx, draw: () -> Unit) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(degrees)
        canvas.scale(sx, sy)
        draw()
        canvas.restore()
    }

    /** One feather pointing along +x from the origin. */
    fun feather(length: Float, width: Float, top: Int, bottom: Int, w: Float = outlineW) {
        shape(top, bottom, w = w) {
            moveTo(0f, -width * 0.3f)
            cubicTo(length * 0.35f, -width * 0.75f, length * 0.8f, -width * 0.55f, length, 0f)
            cubicTo(length * 0.85f, width * 0.5f, length * 0.4f, width * 0.6f, 0f, width * 0.35f)
            close()
        }
    }

    /** Feathers fanned from ([x], [y]); drawn from the last toward the first so they overlap neatly. */
    fun fan(
        x: Float, y: Float, fromDeg: Float, toDeg: Float, count: Int, length: Float, width: Float,
        top: Int, bottom: Int, taper: Float = 0f, w: Float = outlineW,
    ) {
        for (i in count - 1 downTo 0) {
            val u = if (count == 1) 0.5f else i / (count - 1f)
            at(x, y, fromDeg + (toDeg - fromDeg) * u) {
                feather(length * (1f - taper * u), width, top, bottom, w)
            }
        }
    }

    /** Cartoon eye: white, pupil and a brow whose slant sets the mood. */
    fun eye(x: Float, y: Float, r: Float, lookX: Float = 0f, brow: Float = 0f, white: Int = Ink.WHITE, pupil: Int = 0xFF16100C.toInt()) {
        oval(x, y, r, r * 1.08f, white, w = outlineW * 0.7f)
        dot(x + lookX * r * 0.35f, y + r * 0.22f, r * 0.55f, pupil)
        dot(x + lookX * r * 0.35f - r * 0.2f, y - r * 0.05f, r * 0.2f, Ink.WHITE)
        if (brow != 0f) {
            val s = if (x < 0f) -1f else 1f
            stroke(outline, r * 0.62f) {
                moveTo(x + s * r * 1.25f, y - r * 1.25f)
                lineTo(x - s * r * 1.0f, y - r * (1.25f - brow))
            }
        }
    }
}

/** Regular polygon or star vertices as a path, centred on the origin. */
fun starPath(points: Int, outer: Float, inner: Float): Path = Path().apply {
    for (i in 0 until points * 2) {
        val r = if (i % 2 == 0) outer else inner
        val a = Math.PI * i / points - Math.PI / 2
        val x = (cos(a) * r).toFloat()
        val y = (sin(a) * r).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}
