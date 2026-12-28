package com.ds4cc.cluckhorizon.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.ds4cc.cluckhorizon.sim.Bird
import com.ds4cc.cluckhorizon.sim.BirdState
import com.ds4cc.cluckhorizon.sim.Boss
import com.ds4cc.cluckhorizon.sim.BossState
import com.ds4cc.cluckhorizon.sim.GameSim
import com.ds4cc.cluckhorizon.sim.PickupKind
import com.ds4cc.cluckhorizon.sim.SimMode
import com.ds4cc.cluckhorizon.sim.Special
import com.ds4cc.cluckhorizon.sim.Tuning
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Draws the playfield: birds, commander, shots, eggs, pickups and the courier. */
class FieldRenderer(private val sprites: Sprites) {
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val chevron = Path()

    fun draw(c: Canvas, sim: GameSim, t: Float) {
        if (sim.mode == SimMode.CLEAR || sim.mode == SimMode.WIN) return
        if (sim.boss.active) drawWarnings(c, sim, t)
        drawPickups(c, sim, t)
        drawBirds(c, sim, t)
        if (sim.boss.active) drawBoss(c, sim, t)
        drawShots(c, sim, t)
        if (sim.ship.alive) {
            // With the commander gone, the courier punches the engines and leaves the sector.
            val dash = if (sim.mode == SimMode.OUTRO) maxOf(0f, sim.outroT - 1.2f) else 0f
            drawShip(c, sim.ship.x, sim.ship.y - dash * dash * 900f, sim.ship.vx, t, sim.ship.protect)
        }
        // Eggs go last: nothing may ever hide one.
        for (i in 0 until sim.eggs.count) {
            val e = sim.eggs[i]
            sprites.drawTurned(c, if (e.hot) sprites.hotEgg else sprites.egg, e.x, e.y, sin(e.spin) * 16f, EGG_SIZE)
        }
    }

    private fun drawBirds(c: Canvas, sim: GameSim, t: Float) {
        for (i in 0 until sim.birds.count) {
            val b = sim.birds[i]
            if (b.y < -40f || b.x < -60f || b.x > sim.stageW + 60f) continue
            val flash = b.flash > 0f
            if (b.type == Bird.DEBRIS) {
                val spin = (t * (18f + b.phase * 7f) + b.phase * 57f) * if (b.param == 1f) -1f else 1f
                sprites.drawTurned(c, sprites.debris[b.param.toInt()], b.x, b.y, spin, flash = flash)
                continue
            }
            val rate = when { b.state == BirdState.WINDUP -> 26f; b.state == BirdState.DIVE -> 5f; else -> 10f }
            val wing = sin(t * rate + b.slotX * 0.09f + b.phase * 3f)
            val frame = ((wing + 1f) * 0.5f * (Sprites.FLAPS - 1)).roundToInt()
            var tilt = (b.vx * 0.06f).coerceIn(-14f, 14f)
            var x = b.x
            if (b.state == BirdState.WINDUP) {
                x += sin(t * 70f) * 2.4f
                line.color = Ink.RED.withAlpha(0.75f)
                line.strokeWidth = 2.4f
                c.drawCircle(b.x, b.y, 24f + b.stateT * 46f, line)
            } else if (b.state == BirdState.DIVE) {
                tilt = (-b.vx * 0.12f).coerceIn(-30f, 30f)
            }
            sprites.drawTurned(c, sprites.birds[b.type][frame], x, b.y, tilt, flash = flash)
        }
    }

    private fun drawBoss(c: Canvas, sim: GameSim, t: Float) {
        val b = sim.boss
        val frames = sprites.commander(sim.sector)
        val rate = if (b.state == BossState.WARN) 13f else if (b.enraged) 8f else 4.6f
        val frame = ((sin(t * rate) + 1f) * 0.5f * (frames.size - 1)).roundToInt()
        var x = b.x
        if (b.state == BossState.WARN) x += sin(t * 80f) * 2.5f
        if (b.enraged) sprites.draw(c, sprites.glowWarm, b.x, b.y, 5.4f + sin(t * 9f) * 0.4f, 0.4f)
        val tilt = sin(b.driftPhase + 1.57f) * 4f
        sprites.drawTurned(c, frames[frame], x, b.y, if (b.state == BossState.CHARGE) 0f else tilt, flash = b.flash > 0f, whitePaint = sprites.glint)
    }

    private fun drawWarnings(c: Canvas, sim: GameSim, t: Float) {
        val b = sim.boss
        if (b.state != BossState.WARN) return
        val total = if (b.pending == Special.CHARGE) Tuning.CHARGE_TELEGRAPH_S else Tuning.TELEGRAPH_S
        val u = 1f - b.warn / total
        val pulse = 0.55f + 0.45f * sin(t * 34f)
        if (b.pending == Special.CHARGE) {
            // The lane about to be flattened.
            fill.color = Ink.RED.withAlpha(0.12f + 0.12f * pulse)
            c.drawRect(b.laneX - Boss.HALF_W, b.y, b.laneX + Boss.HALF_W, Tuning.STAGE_H, fill)
            line.color = Ink.RED.withAlpha(0.8f)
            line.strokeWidth = 2.5f
            c.drawLine(b.laneX - Boss.HALF_W, b.y, b.laneX - Boss.HALF_W, Tuning.STAGE_H, line)
            c.drawLine(b.laneX + Boss.HALF_W, b.y, b.laneX + Boss.HALF_W, Tuning.STAGE_H, line)
            line.strokeWidth = 7f
            for (k in 0..3) {
                val y = b.y + 90f + k * 78f + u * 40f
                if (y > Tuning.STAGE_H - 20f) break
                line.color = Ink.ORANGE.withAlpha(if ((u * 8f).toInt() % 4 == k) 0.95f else 0.35f)
                chevron.rewind()
                chevron.moveTo(b.laneX - 26f, y - 12f)
                chevron.lineTo(b.laneX, y + 12f)
                chevron.lineTo(b.laneX + 26f, y - 12f)
                c.drawPath(chevron, line)
            }
        }
        // A ring closing on the commander: when it lands, the attack starts.
        line.color = Ink.RED.withAlpha(0.35f + 0.5f * pulse)
        line.strokeWidth = 5f
        c.drawCircle(b.x, b.y, 96f + (1f - u) * 90f, line)
        line.color = Ink.YELLOW.withAlpha(0.7f)
        line.strokeWidth = 2f
        c.drawCircle(b.x, b.y, 96f, line)
    }

    private fun drawPickups(c: Canvas, sim: GameSim, t: Float) {
        for (i in 0 until sim.pickups.count) {
            val p = sim.pickups[i]
            val s = if (p.kind == PickupKind.CRATE) sprites.crate else sprites.rations
            sprites.drawTurned(c, s, p.x, p.y, sin(p.t * 3f) * 9f, 1f + sin(t * 6f) * 0.06f)
        }
    }

    private fun drawShots(c: Canvas, sim: GameSim, t: Float) {
        for (i in 0 until sim.bullets.count) {
            val b = sim.bullets[i]
            val s = sprites.bullets[b.tier]
            if (b.vx == 0f) sprites.draw(c, s, b.x, b.y) else sprites.drawTurned(c, s, b.x, b.y, b.vx * 0.1f)
        }
        for (i in 0 until sim.missiles.count) {
            val m = sim.missiles[i]
            val lean = m.vx * 0.1f
            sprites.drawTurned(c, sprites.flames[1], m.x, m.y + 11f, lean, 0.8f, stretchY = 0.9f + 0.3f * sin(t * 60f))
            sprites.drawTurned(c, sprites.missile, m.x, m.y, lean)
        }
    }

    /** The courier with engine flames; blinks behind a shield while respawn protection lasts. */
    fun drawShip(c: Canvas, x: Float, y: Float, vx: Float, t: Float, protect: Float = 0f, size: Float = 1f) {
        val bank = (vx / 330f).coerceIn(-1f, 1f)
        val frame = ((bank + 1f) * 0.5f * (Sprites.BANKS - 1)).roundToInt()
        val flicker = 0.9f + 0.22f * sin(t * 47f) + 0.1f * sin(t * 83f)
        for (side in -1..1 step 2) {
            val fx = x + side * 10f * size * (1f - 0.42f * maxOf(0f, bank * side))
            sprites.drawTurned(c, sprites.flames[0], fx, y + 23f * size, bank * -6f, size, stretchY = flicker)
        }
        val alpha = if (protect > 0f && sin(t * 26f) > 0.2f) 0.5f else 1f
        sprites.draw(c, sprites.courier[frame], x, y, size, alpha)
        if (protect > 0f) {
            val fade = min(1f, protect * 2f)
            sprites.draw(c, sprites.glowTeal, x, y, 1.9f, 0.28f * fade)
            line.color = Ink.TEAL_LIGHT.withAlpha(0.75f * fade)
            line.strokeWidth = 2f
            c.drawCircle(x, y, 38f + abs(sin(t * 5f)) * 2f, line)
        }
    }

    /** -1..1 ship position, for backdrop parallax. */
    fun shiftFor(sim: GameSim?): Float = if (sim == null) 0f else (sim.ship.x / sim.stageW - 0.5f) * 2f

    private companion object {
        /** Drawn a little larger than they hit, so near misses feel earned. */
        const val EGG_SIZE = 1.2f
    }
}
