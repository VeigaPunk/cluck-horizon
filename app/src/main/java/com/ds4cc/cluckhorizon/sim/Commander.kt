package com.ds4cc.cluckhorizon.sim

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Drives the sector commander: aimed volleys on one clock, telegraphed specials on another. */
internal class Commander(private val sim: GameSim) {
    val boss = Boss()
    private lateinit var def: BossDef

    fun spawn(def: BossDef) {
        this.def = def
        boss.apply {
            active = true
            x = sim.stageW / 2f
            y = -90f
            hp = def.hp
            maxHp = def.hp
            t = 0f
            state = BossState.ENTER
            driftPhase = 0f
            volleyT = 1.6f
            specialT = 3.2f
            specialIndex = 0
            warn = 0f
            flash = 0f
            streamLeft = 0
        }
        sim.events.push(EventType.BOSS_SPAWN, boss.x, boss.y)
    }

    /** Returns true when this damage finishes the commander. */
    fun hurt(damage: Int, x: Float, y: Float): Boolean {
        val wasEnraged = boss.enraged
        boss.hp = max(0, boss.hp - damage)
        boss.flash = 0.06f
        sim.events.push(EventType.BOSS_HIT, x, y, damage)
        if (!wasEnraged && boss.enraged) sim.events.push(EventType.BOSS_ENRAGE, boss.x, boss.y)
        return boss.hp == 0
    }

    fun step(dt: Float) {
        boss.t += dt
        boss.flash = max(0f, boss.flash - dt)
        when (boss.state) {
            BossState.ENTER -> {
                boss.y += (Boss.HOME_Y - boss.y) * min(1f, 2.2f * dt)
                if (Boss.HOME_Y - boss.y < 3f) boss.state = BossState.FIGHT
            }
            BossState.FIGHT -> {
                hover(dt)
                volley(dt)
                stream(dt)
                boss.specialT -= dt
                if (boss.specialT <= 0f && boss.streamLeft == 0) telegraph()
            }
            BossState.WARN -> {
                if (boss.pending == Special.CHARGE) lineUp(dt) else hover(dt)
                boss.warn -= dt
                if (boss.warn <= 0f) {
                    boss.warn = 0f
                    boss.state = BossState.FIGHT
                    fireSpecial()
                }
            }
            BossState.CHARGE -> charge(dt)
            BossState.RETURN -> {
                boss.y -= 380f * dt
                if (boss.y <= Boss.HOME_Y) {
                    boss.y = Boss.HOME_Y
                    boss.state = BossState.FIGHT
                }
            }
        }
    }

    private fun hover(dt: Float) {
        boss.driftPhase += def.drift * dt * if (boss.enraged) 1.2f else 1f
        val home = sim.stageW / 2f + sin(boss.driftPhase) * def.range * (sim.stageW / Tuning.MIN_STAGE_W)
        boss.x += (home - boss.x) * min(1f, 3f * dt)
        boss.y += (Boss.HOME_Y + sin(boss.t * 1.7f) * 7f - boss.y) * min(1f, 3f * dt)
    }

    /** Slides over the drawn lane while it warns, so the charge that follows comes straight down inside it. */
    private fun lineUp(dt: Float) {
        boss.x += (boss.laneX - boss.x) * min(1f, dt / max(dt, boss.warn))
    }

    private fun volley(dt: Float) {
        boss.volleyT -= dt
        if (boss.volleyT > 0f) return
        boss.volleyT = def.volleyEvery * pace()
        if (!sim.ship.alive) return
        for (i in -def.fan..def.fan) {
            sim.aimEgg(boss.x, boss.y + 34f, sim.sectorDef.eggSpeed * 1.05f, 0.6f, 0f, i * 62f)
        }
        sim.events.push(EventType.EGG_LAID, boss.x, boss.y)
    }

    private fun telegraph() {
        var next = def.specials[boss.specialIndex % def.specials.size]
        boss.specialIndex++
        if (next == Special.SUMMON && sim.minionCount >= def.minions) next = Special.RADIAL
        boss.pending = next
        boss.warn = if (next == Special.CHARGE) Tuning.CHARGE_TELEGRAPH_S else Tuning.TELEGRAPH_S
        boss.laneX = sim.ship.x.coerceIn(80f, sim.stageW - 80f)
        boss.state = BossState.WARN
        sim.events.push(EventType.BOSS_WARN, boss.x, boss.y, 0, next.ordinal)
    }

    private fun fireSpecial() {
        boss.specialT = def.specialEvery * pace()
        val burst = def.burst + if (boss.enraged) 2 else 0
        when (boss.pending) {
            Special.RADIAL -> radial(burst)
            Special.SWEEP -> startStream(Special.SWEEP, burst + 2)
            Special.SPIRAL -> startStream(Special.SPIRAL, burst * 2)
            Special.SUMMON -> {
                val room = def.minions - sim.minionCount
                repeat(min(3, room)) { sim.spawnMinion(2 + sim.sector / 3) }
            }
            Special.CHARGE -> {
                boss.state = BossState.CHARGE
                boss.emberT = 0f
            }
        }
        sim.events.push(EventType.BOSS_SPECIAL, boss.x, boss.y, 0, boss.pending.ordinal)
    }

    private fun radial(count: Int) {
        val v = sim.sectorDef.eggSpeed
        for (i in 0 until count) {
            val a = i * TWO_PI / count + boss.t
            sim.egg(boss.x, boss.y + 20f, cos(a) * v * 0.8f, abs(sin(a)) * v * 0.7f + 60f)
        }
    }

    private fun startStream(kind: Special, count: Int) {
        boss.streamKind = kind
        boss.streamLeft = count
        boss.streamTotal = count
        boss.streamT = 0f
        boss.streamDir = if (sim.ship.x < boss.x) 1f else -1f
    }

    private fun stream(dt: Float) {
        if (boss.streamLeft == 0) return
        boss.streamT -= dt
        if (boss.streamT > 0f) return
        val done = (boss.streamTotal - boss.streamLeft).toFloat() / boss.streamTotal
        val v = sim.sectorDef.eggSpeed
        if (boss.streamKind == Special.SWEEP) {
            // One steady rake across the field, always ending on the ship's side.
            boss.streamT = 0.085f
            val a = PI.toFloat() * (0.5f + boss.streamDir * (0.4f - 0.8f * done))
            sim.egg(boss.x, boss.y + 30f, cos(a) * v * 1.15f, sin(a) * v * 1.15f)
        } else {
            boss.streamT = 0.075f
            val a = done * TWO_PI * 1.6f * boss.streamDir
            for (arm in 0..1) {
                val b = a + arm * PI.toFloat()
                sim.egg(boss.x, boss.y + 24f, cos(b) * v * 0.85f, sin(b) * v * 0.6f + v * 0.45f)
            }
        }
        boss.streamLeft--
    }

    private fun charge(dt: Float) {
        boss.y += 540f * dt
        val dx = boss.laneX - boss.x
        boss.x += dx.coerceIn(-420f * dt, 420f * dt)
        if (def.embers) {
            boss.emberT -= dt
            if (boss.emberT <= 0f) {
                boss.emberT = 0.16f
                sim.egg(boss.x - 40f, boss.y, -120f, 95f, hot = true)
                sim.egg(boss.x + 40f, boss.y, 120f, 95f, hot = true)
            }
        }
        if (boss.y >= Tuning.STAGE_H - 92f) boss.state = BossState.RETURN
    }

    private fun pace() = if (boss.enraged) 0.8f else 1f

    private companion object {
        const val TWO_PI = (2 * PI).toFloat()
    }
}
