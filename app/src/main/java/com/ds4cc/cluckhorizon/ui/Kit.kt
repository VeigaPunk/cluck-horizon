package com.ds4cc.cluckhorizon.ui

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.ds4cc.cluckhorizon.render.Ink
import com.ds4cc.cluckhorizon.render.Sprite
import com.ds4cc.cluckhorizon.render.Sprites
import com.ds4cc.cluckhorizon.render.Type
import com.ds4cc.cluckhorizon.render.Viewport
import com.ds4cc.cluckhorizon.render.Wordmark
import com.ds4cc.cluckhorizon.render.withAlpha
import kotlin.math.max

/**
 * The courier-office look shared by every screen: paper labels with perforated edges, chamfered
 * tags for buttons, barcodes and rubber stamps.
 */
class Kit(val vp: Viewport, val sprites: Sprites) {
    val type = Type()
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val dash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
        color = INK.withAlpha(0.35f)
        pathEffect = DashPathEffect(floatArrayOf(6f, 5f), 0f)
    }
    private val dashPath = Path()
    private val rect = RectF()

    private var logo: Sprite? = null

    /** Minimum touch height for this screen density, never smaller than looks right. */
    val buttonH = max(54f, vp.dp(49f))

    fun drawLogo(c: Canvas, cx: Float, cy: Float, width: Float) {
        val s = logo ?: sprites.make(LOGO_W / 2f + 6f, LOGO_W * 0.115f) { Wordmark.draw(it, LOGO_W) }.also { logo = it }
        sprites.draw(c, s, cx, cy, width / LOGO_W)
    }

    fun recycle() {
        logo?.bitmap?.recycle()
        logo = null
    }

    fun dim(c: Canvas, alpha: Float) {
        fill.shader = null
        fill.color = 0xFF010A0C.toInt().withAlpha(alpha)
        c.drawRect(vp.left, vp.top, vp.right, vp.bottom, fill)
    }

    /** A sheet of label paper; build the outline once with [paperPath]. */
    fun paper(c: Canvas, sheet: Sheet) {
        c.save()
        c.translate(5f, 8f)
        fill.color = 0x77000000
        c.drawPath(sheet.path, fill)
        c.restore()
        fill.color = Ink.WHITE
        fill.shader = sheet.shade
        c.drawPath(sheet.path, fill)
        fill.shader = null
        fill.color = sheet.band
        rect.set(sheet.r.left + 9f, sheet.r.top + 10f, sheet.r.right - 9f, sheet.r.top + 10f + sheet.header)
        c.drawRect(rect, fill)
    }

    class Sheet(val r: RectF, val header: Float, val band: Int = Ink.TEAL_DARK) {
        val path = paperPath(r)
        val shade = LinearGradient(0f, r.top, 0f, r.bottom, Ink.CREAM, Ink.PAPER, Shader.TileMode.CLAMP)
        val headerBaseline get() = r.top + 10f + header * 0.5f + header * 0.21f
    }

    fun rule(c: Canvas, x0: Float, x1: Float, y: Float) {
        dashPath.rewind()
        dashPath.moveTo(x0, y)
        dashPath.lineTo(x1, y)
        c.drawPath(dashPath, dash)
    }

    fun barcode(c: Canvas, x: Float, y: Float, w: Float, h: Float, seed: Int, color: Int = INK) {
        fill.color = color
        var px = x
        var s = seed * 7919 + 17
        while (px < x + w - 4f) {
            s = s * 1103515245 + 12345
            val bar = 1.2f + (s ushr 16 and 3) * 0.9f
            c.drawRect(px, y, px + bar, y + h, fill)
            px += bar + 1.6f + (s ushr 20 and 3) * 0.9f
        }
    }

    /** Rubber stamp; [press] below 1 is the stamp still coming down. */
    fun stamp(c: Canvas, text: String, cx: Float, cy: Float, size: Float, color: Int, degrees: Float, press: Float = 1f) {
        if (press <= 0f) return
        val s = 1f + (1f - press) * 1.4f
        val w = type.width(text, size, Type.Face.DISPLAY, 0.06f)
        c.save()
        c.translate(cx, cy)
        c.rotate(degrees)
        c.scale(s, s)
        val a = 0.85f * press
        line.color = color.withAlpha(a)
        line.strokeWidth = size * 0.11f
        rect.set(-w / 2f - size * 0.45f, -size * 0.78f, w / 2f + size * 0.45f, size * 0.78f)
        c.drawRoundRect(rect, size * 0.2f, size * 0.2f, line)
        line.strokeWidth = size * 0.035f
        rect.inset(-size * 0.14f, -size * 0.14f)
        c.drawRoundRect(rect, size * 0.28f, size * 0.28f, line)
        type.text(c, text, 0f, size * 0.36f, size, color.withAlpha(a), Paint.Align.CENTER, Type.Face.DISPLAY, spacing = 0.06f)
        c.restore()
    }

    companion object {
        const val INK = 0xFF2B1B10.toInt()
        const val INK_SOFT = 0xFF7A5F43.toInt()
        private const val LOGO_W = 900f

        fun chamfer(r: RectF, k: Float) = Path().apply {
            moveTo(r.left + k, r.top)
            lineTo(r.right, r.top)
            lineTo(r.right, r.bottom - k)
            lineTo(r.right - k, r.bottom)
            lineTo(r.left, r.bottom)
            lineTo(r.left, r.top + k)
            close()
        }

        /** Rectangle whose left and right edges are punched like a tear-off label. */
        fun paperPath(r: RectF) = Path().apply {
            val n = max(3, ((r.bottom - r.top) / 17f).toInt())
            val step = (r.bottom - r.top) / n
            val bite = 4f
            moveTo(r.left, r.top)
            lineTo(r.right, r.top)
            for (i in 0 until n) {
                val y = r.top + i * step
                lineTo(r.right, y + step * 0.28f)
                quadTo(r.right - bite * 2f, y + step * 0.5f, r.right, y + step * 0.72f)
            }
            lineTo(r.right, r.bottom)
            lineTo(r.left, r.bottom)
            for (i in n - 1 downTo 0) {
                val y = r.top + i * step
                lineTo(r.left, y + step * 0.72f)
                quadTo(r.left + bite * 2f, y + step * 0.5f, r.left, y + step * 0.28f)
            }
            close()
        }
    }
}
