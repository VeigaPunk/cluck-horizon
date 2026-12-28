package com.ds4cc.cluckhorizon.render

import android.graphics.Canvas
import android.graphics.Paint
import com.ds4cc.cluckhorizon.sim.Bird
import com.ds4cc.cluckhorizon.sim.EventQueue
import com.ds4cc.cluckhorizon.sim.EventType
import com.ds4cc.cluckhorizon.sim.Rng
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Particles, shock rings, score popups and screen shake. Purely decorative and fed by sim events. */
class Fx {
    private enum class Kind { FEATHER, SPARK, SMOKE, FLASH, CHIP, RING }

    private class Particle {
        var kind = Kind.SPARK
        var x = 0f
        var y = 0f
        var vx = 0f
        var vy = 0f
        var angle = 0f
        var turn = 0f
        var life = 0f
        var maxLife = 1f
        var size = 1f
        var tint = 0
    }

    private class Popup {
        var x = 0f
        var y = 0f
        var life = 0f
        var value = 0
        var color = 0
    }

    private val rng = Rng(5150)
    private val particles = Array(MAX_PARTICLES) { Particle() }
    private var next = 0
    private val popups = Array(18) { Popup() }
    private var nextPopup = 0
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }

    private var shake = 0f
    private var shakeT = 0f
    var reducedMotion = false

    /** Whole-screen flash strength, 0..1. */
    var flash = 0f
        private set

    val shakeX get() = if (reducedMotion) 0f else sin(shakeT * 71f) * shake * shake * 13f
    val shakeY get() = if (reducedMotion) 0f else cos(shakeT * 57f) * shake * shake * 11f

    fun clear() {
        particles.forEach { it.life = 0f }
        popups.forEach { it.life = 0f }
        shake = 0f
        flash = 0f
    }

    private fun spawn(kind: Kind, x: Float, y: Float, vx: Float, vy: Float, life: Float, size: Float, tint: Int = 0): Particle {
        val p = particles[next]
        next = (next + 1) % particles.size
        p.kind = kind
        p.x = x; p.y = y; p.vx = vx; p.vy = vy
        p.life = life; p.maxLife = life; p.size = size; p.tint = tint
        p.angle = rng.range(0f, 360f)
        p.turn = rng.range(-320f, 320f)
        return p
    }

    private fun burst(kind: Kind, n: Int, x: Float, y: Float, speed: Float, life: Float, size: Float, tint: Int = 0, lift: Float = 0f) {
        repeat(n) {
            val a = rng.range(0f, 6.283f)
            val v = speed * rng.range(0.25f, 1f)
            spawn(kind, x, y, cos(a) * v, sin(a) * v - lift, life * rng.range(0.6f, 1f), size * rng.range(0.6f, 1.15f), tint)
        }
    }

    private fun kick(amount: Float) {
        shake = min(1f, shake + amount)
    }

    private fun popup(x: Float, y: Float, value: Int, color: Int) {
        val p = popups[nextPopup]
        nextPopup = (nextPopup + 1) % popups.size
        p.x = x; p.y = maxOf(y, 104f); p.value = value; p.color = color; p.life = 0.8f
    }

    fun onEvents(q: EventQueue, stageW: Float) {
        for (i in 0 until q.size) {
            val x = q.x(i)
            val y = q.y(i)
            when (q.type(i)) {
                EventType.BULLET_HIT -> burst(Kind.SPARK, 3, x, y, 190f, 0.22f, 2.4f, Ink.YELLOW)
                EventType.BIRD_DOWN -> {
                    if (q.detail(i) == Bird.DEBRIS) {
                        burst(Kind.CHIP, 9, x, y, 230f, 0.7f, 5f, 0xFFC08A4A.toInt())
                        burst(Kind.SMOKE, 3, x, y, 60f, 0.5f, 0.9f)
                    } else {
                        burst(Kind.FEATHER, 7, x, y, 210f, 1.1f, 1.15f, q.detail(i), lift = 40f)
                        burst(Kind.SPARK, 5, x, y, 260f, 0.35f, 3f, Ink.ORANGE)
                        spawn(Kind.FLASH, x, y, 0f, 0f, 0.18f, 1.7f)
                    }
                    if (q.value(i) > 0) popup(x, y - 10f, q.value(i), Ink.CREAM)
                }
                EventType.EGG_SPLAT -> burst(Kind.CHIP, 5, x, y, 130f, 0.4f, 3.2f, Ink.CREAM)
                EventType.MISSILE_BLAST -> {
                    spawn(Kind.RING, x, y, 0f, 0f, 0.4f, 92f, Ink.YELLOW)
                    spawn(Kind.FLASH, x, y, 0f, 0f, 0.28f, 4.4f)
                    burst(Kind.SMOKE, 8, x, y, 130f, 0.8f, 1.6f)
                    burst(Kind.SPARK, 14, x, y, 380f, 0.45f, 3.6f, Ink.ORANGE)
                    kick(0.35f)
                }
                EventType.MISSILE -> burst(Kind.SMOKE, 4, x, y + 22f, 50f, 0.5f, 0.8f)
                EventType.DEATH -> {
                    spawn(Kind.RING, x, y, 0f, 0f, 0.6f, 130f, Ink.TEAL_LIGHT)
                    spawn(Kind.FLASH, x, y, 0f, 0f, 0.35f, 5f)
                    burst(Kind.CHIP, 18, x, y, 340f, 1f, 6f, Ink.TEAL)
                    burst(Kind.SPARK, 18, x, y, 420f, 0.6f, 4f, Ink.ORANGE)
                    burst(Kind.SMOKE, 9, x, y, 120f, 1f, 1.7f)
                    kick(0.75f)
                    flash = 0.35f
                }
                EventType.RESPAWN -> spawn(Kind.RING, x, y, 0f, 0f, 0.5f, 70f, Ink.TEAL_LIGHT)
                EventType.CRATE, EventType.RATIONS -> {
                    val tint = if (q.type(i) == EventType.CRATE) Ink.TEAL_LIGHT else Ink.ORANGE
                    spawn(Kind.RING, x, y, 0f, 0f, 0.35f, 46f, tint)
                    burst(Kind.SPARK, 9, x, y, 180f, 0.4f, 3f, tint)
                    popup(x, y + 6f, q.value(i), tint)
                }
                EventType.EXTRA_LIFE -> spawn(Kind.RING, x, y, 0f, 0f, 0.8f, 110f, Ink.GOLD)
                EventType.BOSS_HIT -> {
                    if (q.value(i) == 1) burst(Kind.SPARK, 2, x, y, 170f, 0.2f, 2.6f, Ink.WHITE)
                }
                EventType.BOSS_SPECIAL -> kick(0.12f)
                EventType.BOSS_ENRAGE -> {
                    spawn(Kind.RING, x, y, 0f, 0f, 0.7f, 190f, Ink.RED)
                    kick(0.4f)
                }
                EventType.BOSS_DOWN -> {
                    for (k in 0..5) {
                        val dx = rng.range(-70f, 70f)
                        val dy = rng.range(-50f, 50f)
                        spawn(Kind.FLASH, x + dx, y + dy, 0f, 0f, 0.4f + k * 0.12f, 4.5f)
                        spawn(Kind.RING, x + dx, y + dy, 0f, 0f, 0.5f + k * 0.13f, 110f + k * 34f, if (k % 2 == 0) Ink.GOLD else Ink.CREAM)
                    }
                    burst(Kind.FEATHER, 46, x, y, 420f, 2f, 1.3f, 0, lift = 60f)
                    burst(Kind.SPARK, 34, x, y, 560f, 0.9f, 5f, Ink.GOLD)
                    burst(Kind.CHIP, 22, x, y, 380f, 1.3f, 7f, 0xFF9AA7B0.toInt())
                    burst(Kind.SMOKE, 14, x, y, 170f, 1.4f, 2.6f)
                    popup(x, y, q.value(i), Ink.GOLD)
                    kick(1f)
                    flash = 0.6f
                }
                else -> Unit
            }
        }
    }

    /** Lets the wreck of a commander keep popping during the outro. */
    fun aftershock(x: Float, y: Float) {
        val px = x + rng.range(-80f, 80f)
        val py = y + rng.range(-60f, 60f)
        spawn(Kind.FLASH, px, py, 0f, 0f, 0.3f, rng.range(2f, 4f))
        burst(Kind.SPARK, 6, px, py, 300f, 0.5f, 3.6f, Ink.ORANGE)
        burst(Kind.SMOKE, 2, px, py, 60f, 0.9f, 1.6f)
        kick(0.15f)
    }

    fun trail(x: Float, y: Float, warm: Boolean) {
        spawn(if (warm) Kind.SMOKE else Kind.SPARK, x, y, rng.range(-12f, 12f), rng.range(60f, 120f), 0.35f, if (warm) 0.5f else 2f, Ink.TEAL_LIGHT)
    }

    fun update(dt: Float) {
        shakeT += dt
        shake = maxOf(0f, shake - dt * 1.5f)
        flash = maxOf(0f, flash - dt * 1.6f)
        for (p in particles) {
            if (p.life <= 0f) continue
            p.life -= dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.angle += p.turn * dt
            when (p.kind) {
                Kind.FEATHER -> { p.vx *= 1f - 2.2f * dt; p.vy += (70f - p.vy) * 2.2f * dt }
                Kind.CHIP -> p.vy += 260f * dt
                Kind.SMOKE -> { p.vx *= 1f - 2f * dt; p.vy *= 1f - 2f * dt }
                else -> Unit
            }
        }
        for (p in popups) if (p.life > 0f) { p.life -= dt; p.y -= 34f * dt }
    }

    fun draw(c: Canvas, s: Sprites) {
        for (p in particles) {
            if (p.life <= 0f) continue
            val u = p.life / p.maxLife
            when (p.kind) {
                Kind.FEATHER -> s.drawTurned(c, s.feathers[p.tint % 3], p.x, p.y, p.angle, p.size, min(1f, u * 2f))
                Kind.SMOKE -> s.draw(c, s.smoke, p.x, p.y, p.size * (1.6f - u * 0.8f), u * 0.8f)
                Kind.FLASH -> s.draw(c, s.glowWarm, p.x, p.y, p.size * (1.2f - u * 0.4f), u)
                Kind.SPARK -> {
                    paint.style = Paint.Style.STROKE
                    paint.color = p.tint.withAlpha(u)
                    paint.strokeWidth = p.size * u + 0.4f
                    c.drawLine(p.x, p.y, p.x - p.vx * 0.035f, p.y - p.vy * 0.035f, paint)
                }
                Kind.CHIP -> {
                    paint.style = Paint.Style.FILL
                    paint.color = p.tint.withAlpha(min(1f, u * 2f))
                    c.save()
                    c.rotate(p.angle, p.x, p.y)
                    c.drawRect(p.x - p.size, p.y - p.size * 0.6f, p.x + p.size, p.y + p.size * 0.6f, paint)
                    c.restore()
                }
                Kind.RING -> {
                    paint.style = Paint.Style.STROKE
                    paint.color = p.tint.withAlpha(u * 0.8f)
                    paint.strokeWidth = 2f + 7f * u
                    c.drawCircle(p.x, p.y, p.size * (1f - u * u), paint)
                }
            }
        }
    }

    fun drawPopups(c: Canvas, type: Type) {
        for (p in popups) {
            if (p.life <= 0f || p.value <= 0) continue
            val a = min(1f, p.life * 3f)
            val size = if (p.value >= 1000) 30f else if (p.value >= 250) 22f else 17f
            type.number(c, p.value, p.x, p.y, size, p.color.withAlpha(a), Paint.Align.CENTER, outline = Ink.NIGHT.withAlpha(a * 0.8f), prefix = '+')
        }
    }

    private companion object {
        const val MAX_PARTICLES = 340
    }
}
