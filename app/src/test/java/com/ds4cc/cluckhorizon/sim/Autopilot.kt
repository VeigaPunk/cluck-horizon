package com.ds4cc.cluckhorizon.sim

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Plays the game the way a person would: looks at the field, picks a direction, holds fire, and
 * launches missiles at commanders. It reads public state and acts only through the control functions.
 *
 * @param reaction seconds between decisions
 * @param slips chance per decision of picking a random direction instead of the best one
 */
class Autopilot(
    private val sim: GameSim,
    private val reaction: Float = 0.05f,
    private val slips: Float = 0f,
    private val useDrag: Boolean = false,
    seed: Long = 7,
) {
    private val rng = Rng(seed)
    private var waitT = 0f
    private var missileT = 0f
    /** The direction currently held, for tests that press real keys instead. */
    var ax = 0f
        private set
    var ay = 0f
        private set

    fun drive(dt: Float) {
        sim.setFire(true)
        waitT -= dt
        missileT -= dt
        if (waitT <= 0f) {
            waitT = reaction
            decide()
            if (useDrag) sim.dragBegin()
        }
        if (useDrag) sim.dragBy(ax * DRAG_SPEED * dt, ay * DRAG_SPEED * dt) else sim.setAxis(ax, ay)
        if (missileT <= 0f && sim.missileCount > 0 && worthAMissile() && sim.launchMissile()) missileT = 1.4f
    }

    private fun worthAMissile(): Boolean {
        val boss = sim.boss
        if (boss.active) return boss.state != BossState.ENTER && abs(boss.x - sim.ship.x) < 70f
        if (sim.missileCount < 4) return false
        return (0 until sim.birds.count).count { abs(sim.birds[it].x - sim.ship.x) < 80f && sim.birds[it].y > 40f } >= 4
    }

    private fun decide() {
        if (rng.unit() < slips) {
            ax = (rng.below(3) - 1).toFloat()
            ay = (rng.below(3) - 1).toFloat()
            return
        }
        val goalX = goalX()
        val goalY = goalY()
        var best = Float.MAX_VALUE
        for (ix in -1..1) for (iy in -1..1) {
            val cost = foresee(ix.toFloat(), iy.toFloat(), goalX, goalY) + if (ix == 0 && iy == 0) -2f else 0f
            if (cost < best) {
                best = cost
                ax = ix.toFloat()
                ay = iy.toFloat()
            }
        }
    }

    private fun goalX(): Float {
        val ship = sim.ship
        var best = Float.MAX_VALUE
        var x = sim.stageW / 2f
        for (i in 0 until sim.pickups.count) {
            val p = sim.pickups[i]
            val eta = (ship.y - p.y) / Tuning.PICKUP_SPEED
            if (eta < 2.2f && abs(p.x - ship.x) < 480f && abs(p.x - ship.x) < best) {
                best = abs(p.x - ship.x)
                x = p.x
            }
        }
        if (best < Float.MAX_VALUE) return x
        if (sim.boss.active) return sim.boss.x + if (sim.boss.state == BossState.WARN && sim.boss.pending == Special.CHARGE) 260f else 0f
        for (i in 0 until sim.birds.count) {
            val b = sim.birds[i]
            if (b.y < 0f || b.state == BirdState.DIVE) continue
            val lead = b.vx.coerceIn(-160f, 160f) * (ship.y - b.y) / Tuning.BULLET_SPEED * 0.8f
            val d = abs(b.x + lead - ship.x) - b.y * 0.3f
            if (d < best) {
                best = d
                x = b.x + lead
            }
        }
        return x.coerceIn(40f, sim.stageW - 40f)
    }

    private fun goalY(): Float {
        for (i in 0 until sim.pickups.count) {
            val p = sim.pickups[i]
            if (abs(p.x - sim.ship.x) < 40f && p.y > sim.ship.y - 120f) return p.y.coerceAtMost(Tuning.SHIP_MAX_Y)
        }
        return Tuning.SHIP_MAX_Y - 34f
    }

    /** Rolls the visible field forward under one held direction and prices what happens. */
    private fun foresee(dx: Float, dy: Float, goalX: Float, goalY: Float): Float {
        val ship = sim.ship
        var x = ship.x
        var y = ship.y
        var vx = ship.vx
        var vy = ship.vy
        var cost = 0f
        val h = 1f / 40f
        for (k in 1..34) {
            val t = k * h
            if (useDrag) {
                val on = if (t < 0.3f) DRAG_SPEED * Tuning.DRAG_GAIN else 0f
                vx = dx * on
                vy = dy * on
            } else {
                val on = if (t < 0.3f) Tuning.SHIP_ACCEL else 0f
                vx = (vx + dx * on * h) * (1f - Tuning.SHIP_DAMPING * h)
                vy = (vy + dy * on * h) * (1f - Tuning.SHIP_DAMPING * h)
            }
            x = (x + vx * h).coerceIn(Tuning.SHIP_MARGIN_X, sim.stageW - Tuning.SHIP_MARGIN_X)
            y = (y + vy * h).coerceIn(Tuning.SHIP_MIN_Y, Tuning.SHIP_MAX_Y)
            if (t < ship.protect) continue
            for (i in 0 until sim.eggs.count) {
                val e = sim.eggs[i]
                val d = hypot(e.x + e.vx * t - x, e.y + e.vy * t - y)
                if (d < 22f) return 4000f - t * 1500f
                if (d < 44f) cost += (44f - d) * 0.35f
            }
            for (i in 0 until sim.birds.count) {
                val b = sim.birds[i]
                val fall = if (b.state == BirdState.DIVE || b.isDebris || sim.currentWave?.pattern == Pattern.COLUMNS) b.vy else 0f
                val side = if (b.state == BirdState.DIVE) b.vx else 0f
                val gx = abs(b.x + side * t - x) - b.halfW - 10f
                val gy = abs(b.y + fall * t - y) - b.halfH - 12f
                if (gx < 0f && gy < 0f) return 4000f - t * 1500f
                if (gx < 26f && gy < 26f) cost += 5f
            }
            val boss = sim.boss
            if (boss.active) {
                val charging = boss.state == BossState.CHARGE || boss.state == BossState.RETURN ||
                    boss.state == BossState.WARN && boss.pending == Special.CHARGE
                val bx = if (charging) boss.laneX else boss.x
                if (charging && abs(bx - x) < 84f) cost += 14f
                if (abs(boss.x - x) < 66f && abs(boss.y - y) < 60f) return 4000f - t * 1500f
            }
        }
        return cost + abs(x - goalX) * 0.35f + abs(y - goalY) * 0.18f
    }

    private companion object {
        const val DRAG_SPEED = 230f
    }
}

class FlightReport(
    val won: Boolean,
    val score: Int,
    val livesLost: Int,
    val seconds: Float,
    val sectorSeconds: List<Float>,
    val sectorDeaths: List<Int>,
    val longestEncounter: Float,
    val longestName: String,
    val encounters: Int,
    val stoppedAt: String,
    val bossSeconds: List<Float>,
    val accuracy: Int,
)

/** Flies from [firstSector] until victory, game over or [limitSeconds] of game time. */
fun flyCampaign(
    seed: Long,
    stageW: Float = 1200f,
    firstSector: Int = 0,
    limitSeconds: Float = 3600f,
    pilot: (GameSim) -> Autopilot = { Autopilot(it) },
): FlightReport {
    val sim = GameSim(stageW, seed)
    sim.startSector(firstSector)
    val bot = pilot(sim)
    val sectorSeconds = ArrayList<Float>()
    val sectorDeaths = ArrayList<Int>()
    val bossSeconds = ArrayList<Float>()
    var longest = 0f
    var longestName = ""
    var seconds = 0f
    var encounters = 0
    while (seconds < limitSeconds) {
        bot.drive(Tuning.DT)
        sim.step()
        seconds += Tuning.DT
        if (sim.mode == SimMode.PLAY && sim.waveT > longest) {
            longest = sim.waveT
            longestName = sim.encounterName
        }
        for (i in 0 until sim.events.size) when (sim.events.type(i)) {
            EventType.WAVE_START -> encounters++
            EventType.BOSS_DOWN -> bossSeconds += sim.waveT
            else -> Unit
        }
        sim.events.clear()
        when (sim.mode) {
            SimMode.CLEAR, SimMode.WIN, SimMode.GAME_OVER -> {
                sectorSeconds += sim.sectorStats.seconds
                sectorDeaths += sim.sectorStats.deaths
                if (sim.mode != SimMode.CLEAR) break
                sim.nextSector()
            }
            else -> Unit
        }
    }
    return FlightReport(
        sim.mode == SimMode.WIN, sim.score, sim.totals.deaths, sim.totals.seconds, sectorSeconds, sectorDeaths,
        longest, longestName, encounters, "${sim.sector + 1}-${sim.encounterName}", bossSeconds, sim.totals.accuracyPercent,
    )
}
