package com.ds4cc.cluckhorizon.sim

import com.ds4cc.cluckhorizon.sim.Tuning.STAGE_H
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Spawns and flies the birds (and debris) of the current formation, plus commander minions. */
internal class Flock(private val sim: GameSim) {
    val birds = Pool(MAX_BIRDS) { Bird() }

    private var eggT = 0f
    private var diveT = 0f
    private var sway = 1f

    private val centre get() = sim.stageW / 2f
    private val widthScale get() = sim.stageW / Tuning.MIN_STAGE_W

    fun clear() = birds.clear()

    // ---- spawning ----

    fun spawn(wave: WaveDef) {
        birds.clear()
        eggT = 1.6f
        diveT = if (wave.pattern == Pattern.DIVE) 2.2f else max(2.5f, wave.diveEvery)
        val halfSpan = (wave.cols - 1) * COL_W / 2f
        sway = max(0.2f, min(widthScale, (centre - 40f - halfSpan) / SWAY_REFERENCE))
        when (wave.pattern) {
            Pattern.BELT -> spawnBelt(wave)
            Pattern.COLUMNS -> spawnColumns(wave)
            Pattern.RING -> spawnRings(wave)
            Pattern.VEE -> spawnVee(wave)
            else -> spawnGrid(wave)
        }
    }

    private fun bird(type: Int, hp: Int): Bird? = birds.take()?.apply {
        this.type = type
        this.hp = hp
        x = -200f; y = -200f
        slotX = 0f; slotY = 0f; phase = 0f; param = 0f
        offX = 0f; offY = 0f; entry = 0f; entryDelay = 0f
        state = BirdState.FORMATION; stateT = 0f
        vx = 0f; vy = 0f
        minion = false; leaving = false; flash = 0f
    }

    private fun WaveDef.typeAt(row: Int, col: Int): Int {
        val key = if (rows > 1 && pattern != Pattern.COLUMNS) row else min(col, cols - 1 - col)
        return mix[key % mix.size]
    }

    private fun WaveDef.birdAt(row: Int, col: Int): Bird? {
        val type = typeAt(row, col)
        return bird(type, Content.enemies[type].hp + extraHp)
    }

    private fun spawnGrid(w: WaveDef) {
        for (r in 0 until w.rows) for (c in 0 until w.cols) {
            val b = w.birdAt(r, c) ?: return
            b.slotX = centre + (c - (w.cols - 1) / 2f) * COL_W
            b.slotY = TOP_Y + r * ROW_H
            val fromCentre = c - (w.cols - 1) / 2f
            when (w.pattern) {
                Pattern.PINCER -> {
                    b.offX = if (fromCentre < 0) -centre - 120f else centre + 120f
                    b.entryDelay = abs(abs(fromCentre) - w.cols / 2f) * 0.07f + r * 0.1f
                }
                Pattern.SWOOP -> {
                    val fromLeft = r % 2 == 0
                    b.offX = if (fromLeft) -sim.stageW - 60f else sim.stageW + 60f
                    b.offY = -90f
                    b.entryDelay = (if (fromLeft) w.cols - 1 - c else c) * 0.08f + r * 0.12f
                }
                Pattern.SERPENTINE -> {
                    b.offX = -b.slotX - 80f
                    b.offY = 120f
                    b.entryDelay = (w.cols - 1 - c) * 0.09f + r * 0.18f
                }
                else -> {
                    b.offY = -b.slotY - 90f
                    b.offX = fromCentre * 20f
                    b.entryDelay = (w.rows - 1 - r) * 0.22f + abs(fromCentre) * 0.05f
                }
            }
        }
    }

    private fun spawnVee(w: WaveDef) {
        val arms = max(1, (w.cols - 1) / 2)
        val dx = min(58f * widthScale, (centre - 60f) / (arms + 1))
        val dy = min(24f, 200f / arms)
        for (i in 0 until w.cols) {
            val arm = (i + 1) / 2
            val side = if (i % 2 == 1) -1f else 1f
            val type = w.mix[arm % w.mix.size]
            val b = bird(type, Content.enemies[type].hp + w.extraHp) ?: return
            b.slotX = centre + side * arm * dx
            // The point of the V leads, wings trail behind.
            b.slotY = TOP_Y + (arms - arm) * dy
            b.offX = side * arm * 60f
            b.offY = -b.slotY - 120f
            b.entryDelay = arm * 0.09f
        }
    }

    private fun spawnRings(w: WaveDef) {
        for (r in 0 until w.rows) {
            val radius = if (w.rows == 1) 165f else 105f + r * 90f
            val n = if (w.rows == 1 || r == w.rows - 1) w.cols else (w.cols * 0.56f).toInt()
            for (i in 0 until n) {
                val type = w.mix[(if (w.rows > 1) r else i) % w.mix.size]
                val b = bird(type, Content.enemies[type].hp + w.extraHp) ?: return
                b.phase = i * TWO_PI / n
                b.param = radius
                b.slotX = if (r % 2 == 0) 1f else -1f
                b.offY = -420f
                b.entryDelay = i * 0.06f + r * 0.3f
            }
        }
    }

    private fun spawnColumns(w: WaveDef) {
        for (c in 0 until w.cols) {
            val lane = 130f + (sim.stageW - 260f) * (if (w.cols == 1) 0.5f else c / (w.cols - 1f))
            // Visit lanes in a scrambled order so the safe side keeps changing.
            val turn = (c * 3 + 1) % w.cols
            for (r in 0 until w.rows) {
                val b = w.birdAt(r, c) ?: return
                b.slotX = lane
                b.phase = c.toFloat()
                b.vy = 104f
                b.x = lane
                b.y = -50f - r * 62f - turn * 170f
                b.entry = 1f
            }
        }
    }

    private fun spawnBelt(w: WaveDef) {
        val n = w.rows * w.cols
        var lastX = centre
        for (i in 0 until n) {
            val b = bird(Bird.DEBRIS, Content.DEBRIS_HP + w.extraHp) ?: return
            // Neighbouring pieces keep apart, which always leaves a lane to fly through.
            var px = sim.rng.range(50f, sim.stageW - 50f)
            if (abs(px - lastX) < 150f) px = if (lastX < centre) lastX + 190f else lastX - 190f
            lastX = px
            b.slotX = px
            b.phase = sim.rng.range(0f, TWO_PI)
            b.param = sim.rng.below(3).toFloat()
            b.vy = sim.rng.range(105f, 165f)
            // Later belts are not a straight fall: a steady crosswind, then debris from both sides.
            b.offX = when (sim.sector) {
                in 0..2 -> 0f
                in 3..5 -> BELT_WIND
                else -> if (i % 2 == 0) BELT_WIND * 1.2f else -BELT_WIND * 1.2f
            }
            b.x = px
            b.y = -60f - i * 82f * (Tuning.MIN_STAGE_W / sim.stageW)
            b.entry = 1f
        }
    }

    fun spawnMinion(hp: Int) {
        val type = if (sim.rng.unit() < 0.5f) Content.FLOCKBIRD else Content.GLIDER
        val b = bird(type, hp) ?: return
        val left = sim.rng.unit() < 0.5f
        b.minion = true
        b.slotX = if (left) sim.rng.range(60f, 190f) else sim.stageW - sim.rng.range(60f, 190f)
        b.slotY = sim.rng.range(110f, 220f)
        b.offX = if (left) -b.slotX - 60f else sim.stageW - b.slotX + 60f
        b.entryDelay = sim.rng.range(0f, 0.5f)
        b.stateT = sim.rng.range(0.7f, 2.2f)
    }

    fun minionCount(): Int {
        var n = 0
        for (i in 0 until birds.count) if (birds[i].minion) n++
        return n
    }

    // ---- flight ----

    fun step(dt: Float) {
        val wave = sim.currentWave
        val t = sim.waveT
        val impatient = wave != null && t > Tuning.PATIENCE_S
        var i = birds.count - 1
        while (i >= 0) {
            val b = birds[i]
            b.flash = max(0f, b.flash - dt)
            val gone = when {
                b.state == BirdState.DIVE -> stepDive(b, dt, impatient)
                b.state == BirdState.WINDUP -> { stepWindup(b, dt); false }
                b.minion -> { stepMinion(b, dt); false }
                wave == null -> false
                wave.pattern == Pattern.COLUMNS || wave.pattern == Pattern.BELT -> stepStream(b, dt)
                else -> { stepFormation(b, wave, t, dt); false }
            }
            if (gone) {
                sim.events.push(EventType.BIRD_ESCAPED, b.x, b.y, 0, b.type)
                birds.removeAt(i)
            }
            i--
        }
        if (wave != null) {
            scheduleDives(wave, dt, impatient)
            layEggs(wave, dt)
        }
    }

    private fun stepFormation(b: Bird, w: WaveDef, t: Float, dt: Float) {
        // Types are assigned per row, so a row shares one clock. Single-row formations mix types by
        // column and use the plain wave clock, or neighbours would drift through each other.
        val m = if (w.rows > 1) t * Content.enemies[b.type].speed else t
        val sx = b.slotX
        val sy = b.slotY
        val px: Float
        val py: Float
        when (w.pattern) {
            Pattern.STRAIGHT -> {
                px = sx + sin(m * 0.7f) * 130f * sway
                py = sy + min(m * 4f, MAX_DESCENT)
            }
            Pattern.SWOOP -> {
                px = sx + sin(m * 1.1f + sx * SWOOP_PHASE) * 165f * sway
                py = sy + 34f + sin(m * 0.9f + sx * 0.02f) * 25f + min(m * 4f, MAX_DESCENT)
            }
            Pattern.VEE -> {
                px = sx + sin(t * 0.8f) * 60f
                py = sy + min(t * 4f, MAX_DESCENT * 0.7f)
            }
            Pattern.RING -> {
                val a = b.phase + b.slotX * t * 0.55f
                px = centre + cos(a) * b.param * widthScale
                py = RING_Y + sin(a) * b.param * 0.55f
            }
            Pattern.ORBIT -> {
                val a = t * 0.95f + sx * ORBIT_PHASE_X + sy * ORBIT_PHASE_Y
                px = sx + cos(a) * 95f * sway
                py = sy + 56f + sin(a) * 46f
            }
            Pattern.PINCER -> {
                val side = if (sx < centre - 1f) -1f else 1f
                px = sx - side * (1f - cos(t * 0.9f)) * 60f + side * 60f * sway
                py = sy + 42f + sin(t * 0.9f) * 36f
            }
            Pattern.SERPENTINE -> {
                px = sx + sin(t * 0.7f + sy * 0.02f) * 145f * sway
                py = sy + 50f + sin(t * 1.1f + sx * 0.018f) * 46f
            }
            else -> {
                px = sx + sin(m * 0.5f) * 70f * sway
                py = sy + min(m * 3f, MAX_DESCENT)
            }
        }
        advanceEntry(b, dt, ENTRY_S)
        val left = 1f - b.entry
        val ease = left * left * left
        val nx = px + b.offX * ease
        val ny = py + b.offY * ease
        if (b.x > -199f) b.vx = (nx - b.x) / dt
        b.x = nx
        b.y = ny
    }

    private fun advanceEntry(b: Bird, dt: Float, duration: Float) {
        if (b.entryDelay > 0f) b.entryDelay -= dt
        else if (b.entry < 1f) b.entry = min(1f, b.entry + dt / duration)
    }

    private fun stepStream(b: Bird, dt: Float): Boolean {
        val wobble = if (b.isDebris) 20f else 30f
        val oldX = b.x
        b.y += b.vy * dt
        if (b.isDebris && b.offX != 0f) {
            // Blown sideways; wraps so the belt stays as dense as it was laid out.
            b.slotX += b.offX * dt
            if (b.slotX > sim.stageW + 40f) b.slotX -= sim.stageW + 80f
            else if (b.slotX < -40f) b.slotX += sim.stageW + 80f
        }
        b.x = b.slotX + sin(sim.waveT * 0.9f + b.phase) * wobble
        b.vx = (b.x - oldX) / dt
        return b.y > STAGE_H + 45f
    }

    private fun stepMinion(b: Bird, dt: Float) {
        advanceEntry(b, dt, 1.1f)
        val left = 1f - b.entry
        val oldX = b.x
        b.x = b.slotX + b.offX * left * left * left
        b.y = b.slotY + sin(sim.waveT * 3f + b.slotX) * 8f
        b.vx = (b.x - oldX) / dt
        if (b.entry >= 1f) {
            b.stateT -= dt
            if (b.stateT <= 0f) windUp(b)
        }
    }

    private fun windUp(b: Bird) {
        b.state = BirdState.WINDUP
        b.stateT = Tuning.DIVE_WINDUP_S
        b.vx = 0f
        sim.events.push(EventType.BIRD_DIVE, b.x, b.y, 0, b.type)
    }

    private fun stepWindup(b: Bird, dt: Float) {
        b.stateT -= dt
        b.y -= 26f * dt
        if (b.stateT > 0f) return
        b.state = BirdState.DIVE
        val dx = sim.ship.x - b.x
        val dy = sim.ship.y - b.y
        val d = max(1f, sqrt(dx * dx + dy * dy))
        val speed = DIVE_SPEED * Content.enemies[b.type].speed
        b.vx = dx / d * speed
        b.vy = max(speed * 0.72f, dy / d * speed)
    }

    private fun stepDive(b: Bird, dt: Float, impatient: Boolean): Boolean {
        b.x += b.vx * dt
        b.y += b.vy * dt
        if (b.y <= STAGE_H + 40f) return false
        if (b.minion || b.leaving || impatient) return true
        // Come back in from the top and glide to the slot.
        b.state = BirdState.FORMATION
        b.entry = 0f
        b.entryDelay = 0.5f
        b.offX = 0f
        b.offY = -b.slotY - 160f
        if (sim.currentWave?.pattern == Pattern.RING) b.offY = -420f
        b.vx = 0f
        b.x = -200f
        b.y = -200f
        return false
    }

    private fun scheduleDives(w: WaveDef, dt: Float, impatient: Boolean) {
        if (w.pattern == Pattern.BELT || w.pattern == Pattern.COLUMNS) return
        val every = when {
            impatient -> Tuning.IMPATIENT_DIVE_EVERY
            w.pattern == Pattern.DIVE -> max(0.85f, 1.9f - sim.sector * 0.13f)
            w.diveEvery > 0f -> w.diveEvery
            else -> return
        }
        diveT -= dt
        if (diveT > 0f && !(impatient && diveT > every)) return
        diveT = every * sim.rng.range(0.75f, 1.25f)
        if (!sim.ship.alive && !impatient) return
        val b = pickBird(ready = true, anyHeight = impatient) ?: return
        b.leaving = impatient
        windUp(b)
    }

    private fun layEggs(w: WaveDef, dt: Float) {
        eggT -= dt
        if (eggT > 0f) return
        eggT = w.eggEvery * sim.rng.range(0.7f, 1.3f)
        if (w.pattern == Pattern.BELT || !sim.ship.alive) return
        val b = pickBird(ready = false) ?: return
        layFrom(b)
    }

    private fun layFrom(b: Bird) {
        val speed = sim.sectorDef.eggSpeed
        val spread = sim.rng.range(-0.18f, 0.18f)
        when (b.type) {
            Content.GLIDER -> sim.aimEgg(b.x, b.y + 12f, speed * 1.18f, 0.6f, spread, 0f)
            Content.BRUISER -> {
                sim.aimEgg(b.x, b.y + 14f, speed * 0.92f, 0.45f, 0f, 0f)
                if (sim.sectorDef.bruiserFan) {
                    sim.aimEgg(b.x, b.y + 14f, speed * 0.92f, 0.45f, 0f, -55f)
                    sim.aimEgg(b.x, b.y + 14f, speed * 0.92f, 0.45f, 0f, 55f)
                }
            }
            else -> sim.aimEgg(b.x, b.y + 12f, speed, 0.5f, spread, 0f)
        }
        sim.events.push(EventType.EGG_LAID, b.x, b.y)
    }

    /** Reservoir pick among on-screen birds in formation, normally only those well above the ship. */
    private fun pickBird(ready: Boolean, anyHeight: Boolean = false): Bird? {
        var seen = 0
        var pick: Bird? = null
        for (i in 0 until birds.count) {
            val b = birds[i]
            if (b.isDebris || b.state != BirdState.FORMATION || b.y < 20f) continue
            if (!anyHeight && b.y > sim.ship.y - 70f) continue
            if (ready && b.entry < 1f) continue
            if (b.x < 20f || b.x > sim.stageW - 20f) continue
            seen++
            if (sim.rng.below(seen) == 0) pick = b
        }
        return pick
    }

    companion object {
        const val MAX_BIRDS = 64
        private const val COL_W = 74f
        private const val ROW_H = 54f
        private const val TOP_Y = 98f
        private const val RING_Y = 192f
        private const val SWAY_REFERENCE = 165f

        // Phase gradients across a formation. Each stays below 1 / amplitude, so slots bunch and
        // stretch as the wave rolls through but two birds never swap places or overlap.
        private const val SWOOP_PHASE = 0.0052f
        private const val ORBIT_PHASE_X = 0.009f
        private const val ORBIT_PHASE_Y = 0.016f
        private const val MAX_DESCENT = 110f
        private const val ENTRY_S = 1.5f
        private const val DIVE_SPEED = 250f
        private const val BELT_WIND = 46f
        private const val TWO_PI = (2 * PI).toFloat()
    }
}
