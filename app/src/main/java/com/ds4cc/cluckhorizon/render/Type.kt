package com.ds4cc.cluckhorizon.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface

/** Text drawing with one shared paint. Numbers go through a char buffer, so the HUD never allocates. */
class Type {
    private val display = Typeface.create("sans-serif-black", Typeface.NORMAL)
    private val label = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    private val body = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { strokeJoin = Paint.Join.ROUND }
    private val digits = CharArray(16)

    enum class Face { DISPLAY, LABEL, BODY }

    private fun prepare(face: Face, size: Float, align: Paint.Align, spacing: Float) {
        paint.typeface = when (face) { Face.DISPLAY -> display; Face.LABEL -> label; Face.BODY -> body }
        paint.textSize = size
        paint.textAlign = align
        paint.letterSpacing = spacing
    }

    fun text(
        c: Canvas, s: String, x: Float, baseline: Float, size: Float, color: Int,
        align: Paint.Align = Paint.Align.LEFT, face: Face = Face.LABEL, outline: Int = 0, spacing: Float = 0f, maxWidth: Float = 0f,
    ) {
        prepare(face, size, align, spacing)
        if (maxWidth > 0f) {
            val w = paint.measureText(s)
            if (w > maxWidth) paint.textSize = size * maxWidth / w
        }
        if (outline != 0) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = size * 0.2f
            paint.color = outline
            c.drawText(s, x, baseline, paint)
            paint.style = Paint.Style.FILL
        }
        paint.color = color
        c.drawText(s, x, baseline, paint)
    }

    /** Draws [prefix] followed by [value], left-padded with zeros to [pad] digits. */
    fun number(
        c: Canvas, value: Int, x: Float, baseline: Float, size: Float, color: Int,
        align: Paint.Align = Paint.Align.LEFT, face: Face = Face.DISPLAY, outline: Int = 0, pad: Int = 0, prefix: Char = '\u0000',
    ) {
        var i = digits.size
        var v = value
        var n = 0
        do {
            digits[--i] = '0' + v % 10
            v /= 10
            n++
        } while (v > 0 || n < pad)
        if (prefix != '\u0000') digits[--i] = prefix
        prepare(face, size, align, 0f)
        if (outline != 0) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = size * 0.2f
            paint.color = outline
            c.drawText(digits, i, digits.size - i, x, baseline, paint)
            paint.style = Paint.Style.FILL
        }
        paint.color = color
        c.drawText(digits, i, digits.size - i, x, baseline, paint)
    }

    fun width(s: String, size: Float, face: Face = Face.LABEL, spacing: Float = 0f): Float {
        prepare(face, size, Paint.Align.LEFT, spacing)
        return paint.measureText(s)
    }
}
