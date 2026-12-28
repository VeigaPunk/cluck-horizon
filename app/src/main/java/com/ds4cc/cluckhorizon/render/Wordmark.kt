package com.ds4cc.cluckhorizon.render

import android.graphics.Matrix
import android.graphics.Path
import android.graphics.RectF

/**
 * The CLUCK HORIZON logo, lettered from scratch as chamfered blocks 100 units tall, so it looks the
 * same on every device. The O's have egg-shaped counters.
 */
object Wordmark {
    private const val T = 28f
    private const val K = 17f
    private const val GAP = 9f
    private const val BEAK = 56f

    private fun poly(vararg v: Float) = Path().apply {
        moveTo(v[0], v[1])
        for (i in 2 until v.size step 2) lineTo(v[i], v[i + 1])
        close()
    }

    private class Glyph(val path: Path, val width: Float)

    private fun glyph(ch: Char): Glyph = when (ch) {
        'C' -> Glyph(poly(K, 0f, 80f, 0f, 68f, T, T + 7f, T, T, T + 7f, T, 93f - T, T + 7f, 100f - T, 68f, 100f - T, 80f, 100f, K, 100f, 0f, 100f - K, 0f, K), 78f)
        'L' -> Glyph(poly(0f, 0f, T, 0f, T, 100f - T, 58f, 100f - T, 70f, 100f, 0f, 100f), 66f)
        'U' -> Glyph(poly(0f, 0f, T, 0f, T, 93f - T, T + 7f, 100f - T, 73f - T, 100f - T, 80f - T, 93f - T, 80f - T, 0f, 80f, 0f, 80f, 100f - K, 80f - K, 100f, K, 100f, 0f, 100f - K), 80f)
        'K' -> Glyph(poly(0f, 0f, T, 0f, T, 34f, 50f, 0f, 85f, 0f, 53f, 47f, 87f, 100f, 52f, 100f, T + 5f, 68f, T, 74f, T, 100f, 0f, 100f), 85f)
        'H' -> Glyph(poly(0f, 0f, T, 0f, T, 36f, 52f, 36f, 52f, 0f, 80f, 0f, 80f, 100f, 52f, 100f, 52f, 63f, T, 63f, T, 100f, 0f, 100f), 80f)
        'O' -> Glyph(
            poly(K, 0f, 84f - K, 0f, 84f, K, 84f, 100f - K, 84f - K, 100f, K, 100f, 0f, 100f - K, 0f, K).apply {
                // Egg counter: narrow end up.
                moveTo(42f, 24f)
                cubicTo(52f, 24f, 60f, 44f, 60f, 56f)
                cubicTo(60f, 70f, 52f, 77f, 42f, 77f)
                cubicTo(32f, 77f, 24f, 70f, 24f, 56f)
                cubicTo(24f, 44f, 32f, 24f, 42f, 24f)
                close()
            }, 84f)
        'R' -> Glyph(
            poly(0f, 0f, 80f - K, 0f, 80f, K, 80f, 48f, 68f, 62f, 85f, 100f, 53f, 100f, 40f, 68f, T, 68f, T, 100f, 0f, 100f).apply {
                moveTo(T, 25f); lineTo(T, 44f); lineTo(48f, 44f); lineTo(53f, 39f); lineTo(53f, 30f); lineTo(48f, 25f); close()
            }, 82f)
        'I' -> Glyph(poly(0f, 0f, T, 0f, T, 100f, 0f, 100f), T)
        'Z' -> Glyph(poly(0f, 0f, 78f, 0f, 78f, 25f, 38f, 73f, 70f, 73f, 80f, 100f, 0f, 100f, 0f, 76f, 40f, 27f, 8f, 27f), 78f)
        'N' -> Glyph(poly(0f, 0f, 26f, 0f, 54f, 48f, 54f, 0f, 82f, 0f, 82f, 100f, 56f, 100f, T, 52f, T, 100f, 0f, 100f), 82f)
        else -> error("no glyph for $ch")
    }

    private fun word(text: String, x0: Float): Pair<Path, Float> {
        val out = Path()
        var x = x0
        for (ch in text) {
            val g = glyph(ch)
            out.addPath(g.path, x, 0f)
            x += g.width + GAP
        }
        out.fillType = Path.FillType.EVEN_ODD
        return out to x - GAP
    }

    /** Draws the logo centred on (0, 0) so that it spans [width] units; roughly a quarter as tall. */
    fun draw(p: Pen, width: Float) {
        val (cluck, x1) = word("CLUCK", 0f)
        val (horizon, x2) = word("HORIZON", x1 + BEAK)
        val slant = Matrix().apply { setSkew(-0.14f, 0f, 0f, 50f) }
        cluck.transform(slant)
        horizon.transform(slant)
        val c = p.canvas
        c.save()
        val s = width / (x2 + 40f)
        c.scale(s, s)
        c.translate(-x2 / 2f, -66f)

        // Wing swoosh sweeping under both words.
        p.shape(Ink.TEAL_LIGHT, Ink.TEAL_DARK, Ink.TEAL_INK, 7f) {
            moveTo(x2 * 0.06f, 116f)
            quadTo(x2 * 0.5f, 158f, x2 * 0.96f, 112f)
            quadTo(x2 * 0.86f, 142f, x2 * 0.72f, 146f)
            lineTo(x2 * 0.735f, 153f)
            quadTo(x2 * 0.64f, 164f, x2 * 0.56f, 160f)
            lineTo(x2 * 0.565f, 168f)
            quadTo(x2 * 0.25f, 170f, x2 * 0.06f, 116f)
            close()
        }
        p.stroke(Ink.YELLOW, 4f) { moveTo(x2 * 0.13f, 126f); quadTo(x2 * 0.48f, 158f, x2 * 0.84f, 129f) }

        // Heavy dark casing, a lifted shadow, then the faces.
        val shadow = RectF()
        for (w in arrayOf(cluck, horizon)) {
            w.computeBounds(shadow, true)
            p.at(0f, 8f) { p.stroke(w, 0xFF020C0B.toInt(), 24f); p.shape(w, 0xFF020C0B.toInt(), w = 0f) }
            p.stroke(w, 0xFF020C0B.toInt(), 22f)
        }
        p.shape(cluck, 0xFF9BF6DA.toInt(), 0xFF0CA678.toInt(), w = 0f)
        p.shape(horizon, 0xFFFFE3B0.toInt(), 0xFFF0620F.toInt(), w = 0f)
        c.save()
        c.clipRect(-40f, -10f, x2 + 40f, 46f)
        p.shape(cluck, 0x55FFFFFF, 0x22FFFFFF, w = 0f)
        p.shape(horizon, 0x66FFFFFF, 0x22FFFFFF, w = 0f)
        c.restore()
        p.stroke(cluck, 0x99E8FFF8.toInt(), 2f)
        p.stroke(horizon, 0x99FFF7E0.toInt(), 2f)

        // Beak divider.
        val bx = x1 + 12f
        p.outline = 0xFF020C0B.toInt()
        p.shape(Ink.YELLOW, 0xFFF08C00.toInt(), w = 7f) { moveTo(bx, 22f); lineTo(bx + 38f, 50f); lineTo(bx, 78f); lineTo(bx + 11f, 50f); close() }
        p.shape(0xFFFFF3BF.toInt(), Ink.YELLOW, w = 0f) { moveTo(bx + 3f, 28f); lineTo(bx + 32f, 49f); lineTo(bx + 12f, 48f); close() }
        c.restore()
    }
}
