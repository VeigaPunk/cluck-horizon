package com.ds4cc.cluckhorizon.ui

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.ds4cc.cluckhorizon.render.Ink
import com.ds4cc.cluckhorizon.render.Type
import com.ds4cc.cluckhorizon.render.withAlpha
import kotlin.math.roundToInt

/** Something on a menu that can be tapped or focused with a gamepad. */
abstract class Widget(val r: RectF) {
    open val enabled = true

    abstract fun draw(c: Canvas, kit: Kit, focused: Boolean, pressed: Boolean)
    open fun tap() = Unit

    /** Finger moved while this widget is held. */
    open fun dragTo(x: Float) = Unit

    /** Left or right on a pad. Returns false to let focus move instead. */
    open fun nudge(direction: Int) = false

    protected fun focusRing(c: Canvas, kit: Kit, path: Path) {
        kit.line.color = Kit.INK
        kit.line.strokeWidth = 8f
        c.drawPath(path, kit.line)
        kit.line.color = Ink.YELLOW
        kit.line.strokeWidth = 4f
        c.drawPath(path, kit.line)
    }
}

enum class Tone { PRIMARY, DARK, PAPER, DANGER }

class Button(
    r: RectF,
    private val label: String,
    private val tone: Tone,
    private val size: Float = 23f,
    private val note: String? = null,
    private val onTap: () -> Unit,
) : Widget(r) {
    private val face = Kit.chamfer(r, 12f)
    private val shade = when (tone) {
        Tone.PRIMARY -> gradient(0xFF6BF0C8.toInt(), 0xFF14A67C.toInt())
        Tone.DARK -> gradient(0xF0123A40.toInt(), 0xF0082025.toInt())
        Tone.PAPER -> gradient(0xFFFFFAEC.toInt(), 0xFFE9D7AF.toInt())
        Tone.DANGER -> gradient(0xFFFFB27A.toInt(), 0xFFE8590C.toInt())
    }
    private val textColor = when (tone) {
        Tone.PRIMARY -> Ink.TEAL_INK
        Tone.DARK -> 0xFFD8FFF1.toInt()
        Tone.PAPER -> Kit.INK
        Tone.DANGER -> Ink.BROWN
    }
    private val edge = when (tone) {
        Tone.PRIMARY -> 0xFFC9FFEC.toInt()
        Tone.DARK -> Ink.TEAL.withAlpha(0.65f)
        Tone.PAPER -> Kit.INK.withAlpha(0.55f)
        Tone.DANGER -> 0xFFFFE0BF.toInt()
    }

    private fun gradient(a: Int, b: Int) = LinearGradient(0f, r.top, 0f, r.bottom, a, b, Shader.TileMode.CLAMP)

    override fun draw(c: Canvas, kit: Kit, focused: Boolean, pressed: Boolean) {
        c.save()
        if (pressed) c.translate(0f, 3f)
        else if (tone != Tone.DARK) {
            c.save()
            c.translate(0f, 5f)
            kit.fill.color = 0x88000000.toInt()
            c.drawPath(face, kit.fill)
            c.restore()
        }
        kit.fill.color = Ink.WHITE
        kit.fill.shader = shade
        c.drawPath(face, kit.fill)
        kit.fill.shader = null
        kit.line.color = edge
        kit.line.strokeWidth = 2f
        c.drawPath(face, kit.line)
        if (focused) focusRing(c, kit, face)
        val cx = r.centerX()
        if (note == null) {
            kit.type.text(c, label, cx, r.centerY() + size * 0.36f, size, textColor, Paint.Align.CENTER, spacing = 0.04f, maxWidth = r.width() - 24f)
        } else {
            kit.type.text(c, label, cx, r.centerY() + size * 0.08f, size, textColor, Paint.Align.CENTER, spacing = 0.04f, maxWidth = r.width() - 24f)
            kit.type.text(c, note, cx, r.centerY() + size * 0.08f + 19f, 16f, textColor.withAlpha(0.8f), Paint.Align.CENTER, maxWidth = r.width() - 24f)
        }
        c.restore()
    }

    override fun tap() = onTap()
}

/** A labelled row of mutually exclusive options. */
class Choice(
    r: RectF,
    private val label: String,
    private val options: Array<String>,
    private var selected: Int,
    private val labelW: Float,
    private val onPick: (Int) -> Unit,
) : Widget(r) {
    private val cellW = (r.width() - labelW) / options.size
    private val cells = Array(options.size) { i ->
        val l = r.left + labelW + i * cellW
        RectF(l + 3f, r.top + 4f, l + cellW - 3f, r.bottom - 4f)
    }
    private val faces = Array(options.size) { Kit.chamfer(cells[it], 8f) }
    private val outline = Kit.chamfer(RectF(r.left - 8f, r.top - 2f, r.right + 5f, r.bottom + 2f), 10f)
    private var touchX = 0f

    override fun draw(c: Canvas, kit: Kit, focused: Boolean, pressed: Boolean) {
        kit.type.text(c, label, r.left, r.centerY() + 7f, 20f, Kit.INK, maxWidth = labelW - 10f)
        for (i in options.indices) {
            val on = i == selected
            kit.fill.color = if (on) Ink.TEAL_DARK else 0x22000000
            c.drawPath(faces[i], kit.fill)
            if (!on) {
                kit.line.color = Kit.INK.withAlpha(0.3f)
                kit.line.strokeWidth = 1.6f
                c.drawPath(faces[i], kit.line)
            }
            kit.type.text(c, options[i], cells[i].centerX(), r.centerY() + 6.5f, 18f, if (on) Ink.WHITE else Kit.INK,
                Paint.Align.CENTER, maxWidth = cellW - 16f)
        }
        if (focused) focusRing(c, kit, outline)
    }

    override fun dragTo(x: Float) {
        touchX = x
    }

    override fun tap() {
        val i = ((touchX - r.left - labelW) / cellW).toInt()
        // A tap on the label, or a pad press, simply steps to the next option.
        pick(if (touchX > r.left + labelW && i in options.indices) i else (selected + 1) % options.size)
        touchX = 0f
    }

    override fun nudge(direction: Int): Boolean {
        val next = selected + direction
        if (next !in options.indices) return false
        pick(next)
        return true
    }

    private fun pick(i: Int) {
        selected = i
        onPick(i)
    }
}

class Slider(
    r: RectF,
    private val label: String,
    private var value: Int,
    private val labelW: Float,
    private val onChange: (Int) -> Unit,
) : Widget(r) {
    private val x0 = r.left + labelW + 14f
    private val x1 = r.right - 58f
    private val outline = Kit.chamfer(RectF(r.left - 8f, r.top - 2f, r.right + 5f, r.bottom + 2f), 10f)

    override fun draw(c: Canvas, kit: Kit, focused: Boolean, pressed: Boolean) {
        val y = r.centerY()
        kit.type.text(c, label, r.left, y + 7f, 20f, Kit.INK, maxWidth = labelW - 10f)
        val kx = x0 + (x1 - x0) * value / STEPS
        kit.line.color = Kit.INK.withAlpha(0.22f)
        kit.line.strokeWidth = 9f
        c.drawLine(x0, y, x1, y, kit.line)
        if (value > 0) {
            kit.line.color = Ink.TEAL_DARK
            c.drawLine(x0, y, kx, y, kit.line)
        }
        kit.fill.color = 0x44000000
        c.drawCircle(kx, y + 2.5f, 16f, kit.fill)
        kit.fill.color = if (pressed) Ink.TEAL_LIGHT else Ink.TEAL
        c.drawCircle(kx, y, 15f, kit.fill)
        kit.line.color = Ink.TEAL_INK
        kit.line.strokeWidth = 2.4f
        c.drawCircle(kx, y, 15f, kit.line)
        if (value == 0) kit.type.text(c, "OFF", r.right, y + 7f, 19f, Kit.INK_SOFT, Paint.Align.RIGHT)
        else kit.type.number(c, value * 10, r.right, y + 7f, 19f, Kit.INK, Paint.Align.RIGHT, Type.Face.LABEL)
        if (focused) focusRing(c, kit, outline)
    }

    override fun dragTo(x: Float) = set(((x - x0) / (x1 - x0) * STEPS).roundToInt())

    override fun nudge(direction: Int): Boolean {
        val next = (value + direction).coerceIn(0, STEPS)
        if (next == value) return false
        set(next)
        return true
    }

    private fun set(v: Int) {
        val next = v.coerceIn(0, STEPS)
        if (next == value) return
        value = next
        onChange(next)
    }

    private companion object {
        const val STEPS = 10
    }
}
