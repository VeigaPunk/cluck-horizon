package com.ds4cc.cluckhorizon.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.ds4cc.cluckhorizon.sim.Rng
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Sky, planet, parallax stars and drifting motes for one sector, filling the whole visible area.
 * The sky is painted once at half resolution (it is all soft gradients); the planet is full
 * resolution; stars are batched points.
 */
class Backdrop(private val vp: Viewport, private val sprites: Sprites, val sector: Int) {
    private val look = SectorLook.all[sector]
    private val rng = Rng(977L + sector * 31)
    private val sky = paintSky()
    private val planet = if (look.surface == SectorLook.Surface.HORIZON) null else paintPlanet()
    private val planetX = vp.left + vp.width * look.planetX
    private val planetY = vp.top + vp.height * look.planetY

    private val full = RectF(vp.left, vp.top, vp.right, vp.bottom)
    private val skyPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    private class StarLayer(val points: FloatArray, val speed: Float, val paint: Paint)

    private val stars = arrayOf(layer(70, 10f, 1.3f, 0.5f), layer(38, 24f, 2f, 0.7f), layer(16, 52f, 2.8f, 0.95f))
    private val motes = FloatArray(MOTES * 4) { i ->
        when (i % 4) {
            0 -> rng.range(vp.left, vp.right)
            1 -> rng.range(vp.top, vp.bottom)
            else -> rng.unit()
        }
    }
    private val motePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private var t = 0f

    private fun layer(n: Int, speed: Float, size: Float, alpha: Float): StarLayer {
        val count = (n * vp.width / 1000f).toInt()
        val pts = FloatArray(count * 2) { if (it % 2 == 0) rng.range(vp.left, vp.right) else rng.range(vp.top, vp.bottom) }
        return StarLayer(pts, speed, Paint().apply {
            strokeCap = Paint.Cap.ROUND
            isAntiAlias = true
            strokeWidth = size
            color = mix(Ink.WHITE, look.accent, 0.25f).withAlpha(alpha)
        })
    }

    /** [motion] scales every drift: 1 normally, less for reduced motion, 0 when frozen. */
    fun update(dt: Float, motion: Float) {
        t += dt * motion
        for (l in stars) {
            val p = l.points
            var i = 1
            while (i < p.size) {
                p[i] += l.speed * dt * motion
                if (p[i] > vp.bottom + 3f) {
                    p[i] = vp.top - 3f
                    p[i - 1] = rng.range(vp.left, vp.right)
                }
                i += 2
            }
        }
        if (look.mote != Mote.NONE) stepMotes(dt * motion)
    }

    private fun stepMotes(dt: Float) {
        val fall = when (look.mote) {
            Mote.RAIN -> 620f
            Mote.LANE -> 240f
            Mote.PARCEL -> 30f
            Mote.EMBER -> -34f
            else -> 26f
        }
        for (i in 0 until MOTES) {
            val k = i * 4
            motes[k + 1] += fall * (0.6f + motes[k + 2] * 0.8f) * dt
            if (motes[k + 1] > vp.bottom + 40f) { motes[k + 1] = vp.top - 40f; motes[k] = rng.range(vp.left, vp.right) }
            if (motes[k + 1] < vp.top - 40f) { motes[k + 1] = vp.bottom + 40f; motes[k] = rng.range(vp.left, vp.right) }
        }
    }

    /** [shiftX] in -1..1 nudges the planet against the ship's position for depth. */
    fun draw(c: Canvas, shiftX: Float = 0f) {
        c.drawBitmap(sky, null, full, skyPaint)
        for (l in stars) c.drawPoints(l.points, l.paint)
        planet?.let { sprites.draw(c, it, planetX - shiftX * 9f, planetY + sin(t * 0.05f) * 4f, alpha = 0.62f) }
        drawMotes(c)
    }

    private fun drawMotes(c: Canvas) {
        val n = when (look.mote) { Mote.NONE -> 0; Mote.PARCEL -> 7; Mote.FEATHER -> 14; Mote.SPARK -> 10; else -> MOTES }
        for (i in 0 until n) {
            val x = motes[i * 4]
            val y = motes[i * 4 + 1]
            val r = motes[i * 4 + 2]
            val s = motes[i * 4 + 3]
            when (look.mote) {
                Mote.FEATHER -> sprites.drawTurned(c, sprites.feathers[i % 3], x + sin(t * 0.8f + i) * 26f, y, sin(t * 0.9f + i * 2) * 50f, 0.7f + s * 0.5f, 0.28f)
                Mote.SPARK -> {
                    // Brief zig-zag of static, each on its own clock.
                    val blink = sin(t * (1.5f + s) + i * 1.7f)
                    if (blink > 0.72f) {
                        motePaint.color = look.accent.withAlpha((blink - 0.72f) * 1.5f)
                        motePaint.strokeWidth = 1.8f
                        c.drawLine(x, y, x + 12f, y + 9f, motePaint)
                        c.drawLine(x + 12f, y + 9f, x + 5f, y + 13f, motePaint)
                        c.drawLine(x + 5f, y + 13f, x + 19f, y + 26f, motePaint)
                    }
                }
                Mote.LANE -> {
                    motePaint.color = (if (i % 3 == 0) Ink.YELLOW else look.accent).withAlpha(0.07f + r * 0.12f)
                    motePaint.strokeWidth = 1.5f + s * 1.5f
                    c.drawLine(x, y, x, y + 14f + r * 24f, motePaint)
                }
                Mote.RAIN -> {
                    motePaint.color = look.accent.withAlpha(0.08f + r * 0.1f)
                    motePaint.strokeWidth = 1.5f
                    c.drawLine(x, y, x - 5f, y + 26f + s * 12f, motePaint)
                }
                Mote.PARCEL -> sprites.drawTurned(c, sprites.debris[0], x, y, i * 47f + t * (6f + s * 8f), 0.4f + s * 0.3f, 0.2f)
                Mote.EMBER -> sprites.draw(c, sprites.glowWarm, x + sin(t + i) * 12f, y, 0.1f + s * 0.12f, 0.5f)
                Mote.NONE -> Unit
            }
        }
    }

    // ---- painting ----

    private fun paintSky(): Bitmap {
        val k = max(0.25f, vp.scale * 0.5f)
        val bmp = Bitmap.createBitmap(max(1, ceil(vp.width * k).toInt()), max(1, ceil(vp.height * k).toInt()), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(k, k)
        c.translate(-vp.left, -vp.top)
        val paint = Paint(Paint.DITHER_FLAG or Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, vp.top, 0f, vp.bottom, look.skyTop, look.skyBottom, Shader.TileMode.CLAMP)
        c.drawPaint(paint)
        // Nebula: many faint blobs strung along two slanted streams.
        for (i in 0 until 34) {
            val u = rng.unit()
            val stream = i % 2
            val x = vp.left + vp.width * u
            val y = vp.top + vp.height * (if (stream == 0) 0.75f - u * 0.6f else 0.2f + u * 0.7f) + rng.range(-70f, 70f)
            val r = rng.range(70f, 230f)
            val hue = if (stream == 0) look.nebulaA else look.nebulaB
            paint.shader = RadialGradient(x, y, r, hue.withAlpha(rng.range(0.05f, 0.15f)), hue.withAlpha(0f), Shader.TileMode.CLAMP)
            c.save()
            c.rotate(-24f, x, y)
            c.scale(1.7f, 0.7f, x, y)
            c.drawCircle(x, y, r, paint)
            c.restore()
        }
        // Dust: static specks too small to need parallax.
        paint.shader = null
        for (i in 0 until 150) {
            paint.color = mix(Ink.WHITE, look.accent, rng.unit() * 0.5f).withAlpha(rng.range(0.15f, 0.5f))
            c.drawCircle(rng.range(vp.left, vp.right), rng.range(vp.top, vp.bottom), rng.range(0.5f, 1.1f), paint)
        }
        if (look.surface == SectorLook.Surface.HORIZON) paintHorizon(c, vp, look.planetLight, look.planetDark, vp.bottom - 74f)
        return bmp
    }

    private fun paintPlanet(): Sprite = planetSprite(sprites, look, look.planetR, sector)

    fun recycle() {
        sky.recycle()
        planet?.bitmap?.recycle()
    }

    companion object {
        private const val MOTES = 24

        /** A world's limb across the bottom of the view, lit from behind. */
        fun paintHorizon(c: Canvas, vp: Viewport, light: Int, dark: Int, crestY: Float) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
            val cx = vp.left + vp.width / 2f
            val r = vp.width * 1.15f
            val cy = crestY + r
            // Sun just below the crest.
            paint.shader = RadialGradient(
                cx, crestY, vp.width * 0.42f,
                intArrayOf(light.withAlpha(0.5f), light.withAlpha(0.16f), light.withAlpha(0f)), floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP,
            )
            c.save()
            c.scale(1f, 0.55f, cx, crestY)
            c.drawCircle(cx, crestY, vp.width * 0.42f, paint)
            c.restore()
            // Atmosphere shell, then the dark ground.
            paint.shader = RadialGradient(
                cx, cy, r + 46f, intArrayOf(light.withAlpha(0f), light.withAlpha(0.55f), light.withAlpha(0f)),
                floatArrayOf((r - 6f) / (r + 46f), r / (r + 46f), 1f), Shader.TileMode.CLAMP,
            )
            c.drawCircle(cx, cy, r + 46f, paint)
            paint.shader = LinearGradient(0f, crestY, 0f, crestY + 120f, mix(dark, light, 0.12f), darken(dark, 0.45f), Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, r, paint)
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f
            paint.color = lighten(light, 0.4f).withAlpha(0.7f)
            c.drawCircle(cx, cy, r, paint)
        }

        /** A shaded sphere with sector-specific surface detail, atmosphere and optional ring. */
        fun planetSprite(sprites: Sprites, look: SectorLook, r: Float, seed: Int): Sprite {
            val reach = if (look.ring) r * 1.95f else r * 1.32f
            return sprites.make(reach, if (look.ring) r * 1.32f else reach) { pen ->
                val rng = Rng(400L + seed)
                val c = pen.canvas
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
                pen.glow(0f, 0f, r * 1.3f, look.planetLight, 0.3f, 0.72f)
                if (look.ring) ring(c, look, r, front = false)
                val disc = Path().apply { addCircle(0f, 0f, r, Path.Direction.CW) }
                paint.shader = LinearGradient(-r * 0.7f, -r, r * 0.6f, r, look.planetLight, look.planetDark, Shader.TileMode.CLAMP)
                c.drawPath(disc, paint)
                paint.shader = null
                c.save()
                c.clipPath(disc)
                surface(c, paint, look, r, rng)
                c.restore()
                // Night side, then a lit rim. Drawn as discs so the edge stays smooth.
                paint.style = Paint.Style.FILL
                paint.shader = RadialGradient(-r * 0.5f, -r * 0.55f, r * 1.75f,
                    intArrayOf(0x00000000, 0x22000000, 0xD8000008.toInt()), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
                c.drawPath(disc, paint)
                paint.shader = LinearGradient(-r, -r, r * 0.3f, r * 0.4f, lighten(look.planetLight, 0.5f).withAlpha(0.8f), look.planetLight.withAlpha(0f), Shader.TileMode.CLAMP)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2.4f
                c.drawCircle(0f, 0f, r - 1f, paint)
                if (look.ring) ring(c, look, r, front = true)
            }
        }

        private fun surface(c: Canvas, paint: Paint, look: SectorLook, r: Float, rng: Rng) {
            when (look.surface) {
                SectorLook.Surface.BANDS -> {
                    c.rotate(-16f)
                    var y = -r
                    while (y < r) {
                        val h = rng.range(r * 0.07f, r * 0.2f)
                        paint.color = (if (rng.unit() < 0.5f) lighten(look.planetLight, 0.35f) else look.planetDark).withAlpha(rng.range(0.12f, 0.36f))
                        c.drawOval(-r * 1.3f, y, r * 1.3f, y + h, paint)
                        y += h * 1.15f
                    }
                }
                SectorLook.Surface.CRATERS -> for (i in 0 until 16) {
                    val a = rng.range(0f, 6.28f)
                    val d = sqrt(rng.unit()) * r * 0.92f
                    val x = kotlin.math.cos(a) * d
                    val y = sin(a) * d
                    val s = rng.range(r * 0.05f, r * 0.2f)
                    paint.color = darken(look.planetDark, 0.1f).withAlpha(0.45f)
                    c.drawOval(x - s, y - s * 0.85f, x + s, y + s * 0.85f, paint)
                    paint.color = lighten(look.planetLight, 0.3f).withAlpha(0.28f)
                    c.drawOval(x - s * 0.86f, y - s * 0.6f, x + s, y + s * 0.9f, paint)
                }
                SectorLook.Surface.STORM -> {
                    paint.style = Paint.Style.STROKE
                    for (i in 0 until 26) {
                        val y = rng.range(-r, r)
                        paint.strokeWidth = rng.range(2f, r * 0.08f)
                        paint.color = (if (i % 3 == 0) look.nebulaB else lighten(look.planetLight, 0.3f)).withAlpha(rng.range(0.14f, 0.38f))
                        val p = Path()
                        p.moveTo(-r, y)
                        val swing = rng.range(-r * 0.2f, r * 0.2f)
                        p.cubicTo(-r * 0.4f, y + swing, r * 0.3f, y - swing, r, y + swing * 0.5f)
                        c.drawPath(p, paint)
                    }
                    paint.style = Paint.Style.FILL
                }
                SectorLook.Surface.CITY -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 1.3f
                    for (i in 0 until 9) {
                        paint.color = Ink.YELLOW.withAlpha(0.22f)
                        val s = r * (0.2f + i * 0.13f)
                        c.drawOval(r * 0.25f - s, r * 0.3f - s * 0.8f, r * 0.25f + s, r * 0.3f + s * 0.8f, paint)
                    }
                    paint.style = Paint.Style.FILL
                    for (i in 0 until 130) {
                        paint.color = (if (i % 4 == 0) 0xFFFFB84D.toInt() else Ink.YELLOW).withAlpha(rng.range(0.4f, 1f))
                        val a = rng.range(0f, 6.28f)
                        val d = rng.unit() * r * 0.85f
                        c.drawCircle(r * 0.2f + kotlin.math.cos(a) * d, r * 0.25f + sin(a) * d * 0.85f, rng.range(0.7f, 1.9f), paint)
                    }
                }
                SectorLook.Surface.HORIZON -> Unit
            }
        }

        private fun ring(c: Canvas, look: SectorLook, r: Float, front: Boolean) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
            c.save()
            c.rotate(-16f)
            for (i in 0 until 4) {
                val rx = r * (1.4f + i * 0.13f)
                val ry = rx * 0.24f
                paint.strokeWidth = r * (0.09f - i * 0.012f)
                paint.color = mix(look.planetLight, Ink.CREAM, 0.35f).withAlpha(0.5f - i * 0.09f)
                c.drawArc(-rx, -ry, rx, ry, if (front) 0f else 180f, 180f, false, paint)
            }
            c.restore()
        }
    }
}
