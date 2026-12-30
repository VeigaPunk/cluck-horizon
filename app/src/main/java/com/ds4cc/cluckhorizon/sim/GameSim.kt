package com.ds4cc.cluckhorizon.sim

import com.ds4cc.cluckhorizon.sim.Tuning.STAGE_H
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class SimMode {
    /** Flying: sector intro, formations, commander. */
    PLAY,

    /** Commander just went down; the field is safe and the wreck is still falling. */
    OUTRO,

    /** Sector tally; waits for [GameSim.nextSector]. */
    CLEAR,
    GAME_OVER,
    WIN,
}

/** Numbers for the tally screens. */
class FlightStats {
    var seconds = 0f
    var shots = 0
    var hits = 0
    var downed = 0
    var deaths = 0
    var score = 0

    val accuracyPercent get() = if (shots == 0) 0 else (hits * 100L / shots).toInt()

    fun reset() {
        seconds = 0f; shots = 0; hits = 0; downed = 0; deaths = 0; score = 0
    }
}

/**
 * The complete game rules, free of Android. Advance it with [step] at [Tuning.DT]; talk to it only
 * through the control functions. Given the same seed and the same inputs it always plays out the same.
 */
class GameSim(stageWidth: Float, seed: Long) {
    val stageW = stageWidth.coerceIn(Tuning.MIN_STAGE_W, Tuning.MAX_STAGE_W)
    val rng = Rng(seed)
    val events = EventQueue()

    var mode = SimMode.PLAY
        private set
    var paused = false
    var sector = 0
        private set

    /** Index of the current encounter; equal to the number of waves during the commander fight. */
    var wave = 0
        private set
    var waveT = 0f
        private set

    /** Counts down before each encounter while its banner shows. */
    var gapT = 0f
        private set

    /** Seconds since the commander went down; runs only in [SimMode.OUTRO]. */
    var outroT = 0f
        private set

    val ship = Ship()
    private val flock = Flock(this)
    private val commander = Commander(this)
    val birds get() = flock.birds
    val boss get() = commander.boss
    val bullets = Pool(160) { Bullet() }
    val missiles = Pool(8) { Missile() }
    val eggs = Pool(220) { Egg() }
    val pickups = Pool(16) { Pickup() }

    var score = 0
        private set
    var lives = Tuning.LIVES_START
        private set
    var missileCount = Tuning.MISSILES_START
        private set
    var weapon = 0
        private set
    var lifeBonus = 0
        private set

    val sectorStats = FlightStats()
    val totals = FlightStats()

    /** State at the start of the current encounter; the app persists it on [EventType.WAVE_START]. */
    var checkpoint: Checkpoint? = null
        private set

    val sectorDef get() = Content.sectors[sector]
    val waveCount get() = sectorDef.waves.size
    val onCommander get() = wave >= waveCount

    /** The formation in the air, or null between encounters and during the commander fight. */
    val currentWave: WaveDef? get() = if (gapT > 0f || onCommander) null else sectorDef.waves[wave]
    val encounterName: String get() = if (onCommander) sectorDef.boss.name else sectorDef.waves[wave].name
    internal val minionCount get() = flock.minionCount()

    private var nextLifeScore = Tuning.EXTRA_LIFE_EVERY
    private var killsInSector = 0
    private var fireT = 0f

    // Held controls.
    private var axisX = 0f
    private var axisY = 0f
    private var fire = false
    private var dragging = false
    private var targetX = 0f
    private var targetY = 0f

    // ---- flight control ----

    fun startSector(index: Int) {
        val def = Content.sectors[index.coerceIn(0, Content.sectors.lastIndex)]
        beginRun(index.coerceIn(0, Content.sectors.lastIndex))
        weapon = def.startWeapon
        missileCount = min(Tuning.MISSILES_CAP, Tuning.MISSILES_START + index / 2)
        beginEncounter(0, Tuning.SECTOR_INTRO_S)
    }

    /** Restarts from a saved encounter. Invalid checkpoints must be filtered out by the caller. */
    fun resume(from: Checkpoint, sectorStart: Checkpoint? = null) {
        require(from.isValid(Content.sectors.lastIndex)) { "invalid checkpoint" }
        beginRun(from.sector)
        score = from.score
        lives = from.lives
        missileCount = from.missiles
        weapon = from.weapon
        totals.seconds = from.seconds.toFloat()
        totals.downed = from.downed
        totals.deaths = from.deaths
        totals.shots = from.shots
        totals.hits = from.hits
        if (from.wave > 0 && sectorStart != null && sectorStart.sector == from.sector) {
            sectorStats.seconds = (from.seconds - sectorStart.seconds).coerceAtLeast(0).toFloat()
            sectorStats.shots = (from.shots - sectorStart.shots).coerceAtLeast(0)
            sectorStats.hits = (from.hits - sectorStart.hits).coerceAtLeast(0)
            sectorStats.downed = (from.downed - sectorStart.downed).coerceAtLeast(0)
            sectorStats.deaths = (from.deaths - sectorStart.deaths).coerceAtLeast(0)
            sectorStats.score = (from.score - sectorStart.score).coerceAtLeast(0)
        }
        nextLifeScore = (from.score / Tuning.EXTRA_LIFE_EVERY + 1) * Tuning.EXTRA_LIFE_EVERY
        if (from.wave > 0) killsInSector = 2
        beginEncounter(from.wave, Tuning.SECTOR_INTRO_S)
        ship.protect = Tuning.PROTECT_S
    }

    fun nextSector() {
        if (mode != SimMode.CLEAR) return
        sector++
        killsInSector = 0
        sectorStats.reset()
        mode = SimMode.PLAY
        clearField()
        homeShip()
        beginEncounter(0, Tuning.SECTOR_INTRO_S)
    }

    private fun beginRun(index: Int) {
        sector = index
        mode = SimMode.PLAY
        paused = false
        score = 0
        lives = Tuning.LIVES_START
        lifeBonus = 0
        nextLifeScore = Tuning.EXTRA_LIFE_EVERY
        killsInSector = 0
        fireT = 0f
        sectorStats.reset()
        totals.reset()
        clearField()
        releaseControls()
        homeShip()
        ship.protect = 0f
    }

    private fun beginEncounter(index: Int, gap: Float) {
        wave = index
        gapT = gap
        waveT = 0f
        checkpoint = snapshot(sector, wave)
        events.push(EventType.WAVE_START, value = wave)
    }

    private fun snapshot(sector: Int, wave: Int) = Checkpoint(
        sector, wave, score, max(1, lives), missileCount, weapon,
        totals.seconds.toInt(), totals.downed, totals.deaths, totals.shots, totals.hits,
    )

    private fun clearField() {
        flock.clear()
        boss.active = false
        bullets.clear(); missiles.clear(); eggs.clear(); pickups.clear()
    }

    private fun homeShip() {
        ship.x = stageW / 2f
        ship.y = Tuning.SHIP_HOME_Y
        ship.vx = 0f
        ship.vy = 0f
        ship.alive = true
        ship.deadT = 0f
        targetX = ship.x
        targetY = ship.y
    }

    // ---- controls ----

    fun setAxis(x: Float, y: Float) {
        axisX = x.coerceIn(-1f, 1f)
        axisY = y.coerceIn(-1f, 1f)
    }

    fun setFire(held: Boolean) {
        fire = held
    }

    fun dragBegin() {
        dragging = true
        targetX = ship.x
        targetY = ship.y
    }

    /** Finger travel in stage units since the last call. */
    fun dragBy(dx: Float, dy: Float) {
        if (!dragging) return
        targetX = clampX(targetX + dx * Tuning.DRAG_GAIN)
        targetY = clampY(targetY + dy * Tuning.DRAG_GAIN)
    }

    fun dragEnd() {
        dragging = false
    }

    fun releaseControls() {
        setAxis(0f, 0f)
        fire = false
        dragging = false
    }

    fun launchMissile(): Boolean {
        if (mode != SimMode.PLAY || paused || !ship.alive || missileCount <= 0) return false
        val m = missiles.take() ?: return false
        missileCount--
        m.x = ship.x
        m.y = ship.y - 20f
        m.vx = 0f
        events.push(EventType.MISSILE, m.x, m.y)
        return true
    }

    // ---- simulation ----

    fun step(dt: Float = Tuning.DT) {
        if (paused || !dt.isFinite() || dt <= 0f) return
        when (mode) {
            SimMode.PLAY -> stepPlay(dt)
            SimMode.OUTRO -> stepOutro(dt)
            else -> Unit
        }
    }

    private fun stepPlay(dt: Float) {
        sectorStats.seconds += dt
        totals.seconds += dt
        stepShip(dt)
        if (mode != SimMode.PLAY) return
        if (gapT > 0f) {
            gapT -= dt
            if (gapT <= 0f) launchEncounter()
        } else {
            waveT += dt
            flock.step(dt)
            if (boss.active) commander.step(dt)
            else if (birds.count == 0) beginEncounter(wave + 1, Tuning.WAVE_GAP_S)
        }
        stepShots(dt)
        if (mode != SimMode.PLAY) return
        stepEggs(dt)
        stepBodies()
        stepPickups(dt)
    }

    private fun launchEncounter() {
        gapT = 0f
        waveT = 0f
        if (onCommander) commander.spawn(sectorDef.boss) else flock.spawn(sectorDef.waves[wave])
    }

    private fun stepOutro(dt: Float) {
        moveShip(dt)
        outroT += dt
        if (outroT < Tuning.OUTRO_S) return
        val last = sector == Content.sectors.lastIndex
        mode = if (last) SimMode.WIN else SimMode.CLEAR
        // From here on, leaving and coming back continues with the next sector.
        checkpoint = if (last) null else snapshot(sector + 1, 0)
        events.push(if (last) EventType.WIN else EventType.SECTOR_CLEAR, value = sector)
    }

    private fun stepShip(dt: Float) {
        if (!ship.alive) {
            ship.deadT += dt
            if (ship.deadT < Tuning.RESPAWN_S) return
            if (lives > 0) {
                homeShip()
                ship.protect = Tuning.PROTECT_S
                events.push(EventType.RESPAWN, ship.x, ship.y)
            } else {
                mode = SimMode.GAME_OVER
                events.push(EventType.GAME_OVER)
            }
            return
        }
        moveShip(dt)
        ship.protect = max(0f, ship.protect - dt)
        fireT = max(0f, fireT - dt)
        if (fire && fireT <= 0f) {
            fireGuns()
            fireT = Tuning.FIRE_EVERY
        }
    }

    private fun moveShip(dt: Float) {
        val oldX = ship.x
        val oldY = ship.y
        if (dragging) {
            var vx = (targetX - ship.x) * Tuning.DRAG_RESPONSE
            var vy = (targetY - ship.y) * Tuning.DRAG_RESPONSE
            val v = sqrt(vx * vx + vy * vy)
            if (v > Tuning.DRAG_MAX_SPEED) {
                vx *= Tuning.DRAG_MAX_SPEED / v
                vy *= Tuning.DRAG_MAX_SPEED / v
            }
            ship.vx = vx
            ship.vy = vy
        } else {
            ship.vx = inertia(ship.vx, axisX, dt)
            ship.vy = inertia(ship.vy, axisY, dt)
        }
        ship.x = clampX(oldX + ship.vx * dt)
        ship.y = clampY(oldY + ship.vy * dt)
        if (ship.x == oldX) ship.vx = 0f
        if (ship.y == oldY) ship.vy = 0f
    }

    private fun inertia(v: Float, axis: Float, dt: Float): Float {
        val next = v + axis * Tuning.SHIP_ACCEL * dt
        return (next - next * Tuning.SHIP_DAMPING * dt).coerceIn(-Tuning.SHIP_MAX_SPEED, Tuning.SHIP_MAX_SPEED)
    }

    private fun clampX(x: Float) = x.coerceIn(Tuning.SHIP_MARGIN_X, stageW - Tuning.SHIP_MARGIN_X)
    private fun clampY(y: Float) = y.coerceIn(Tuning.SHIP_MIN_Y, Tuning.SHIP_MAX_Y)

    private fun fireGuns() {
        when (weapon) {
            0 -> bullet(0f, 0f)
            1 -> { bullet(-10f, 0f); bullet(10f, 0f) }
            2 -> { bullet(0f, 0f); bullet(-12f, -70f); bullet(12f, 70f) }
            else -> {
                bullet(-7f, 0f); bullet(7f, 0f)
                bullet(-16f, -85f); bullet(16f, 85f)
            }
        }
        events.push(EventType.SHOT, ship.x, ship.y - 20f, weapon)
    }

    private fun bullet(dx: Float, vx: Float) {
        val b = bullets.take() ?: return
        b.x = ship.x + dx
        b.y = ship.y - 18f
        b.vx = vx
        b.vy = -Tuning.BULLET_SPEED
        b.tier = weapon
        sectorStats.shots++
        totals.shots++
    }

    // ---- eggs (shared by birds and commanders) ----

    internal fun egg(x: Float, y: Float, vx: Float, vy: Float, hot: Boolean = false) {
        val e = eggs.take() ?: return
        e.x = x; e.y = y; e.vx = vx; e.vy = vy
        e.spin = x * 0.1f
        e.hot = hot
    }

    /** Falls at a constant [speed]; leans toward the ship by [lead], plus fixed sideways terms. */
    internal fun aimEgg(x: Float, y: Float, speed: Float, lead: Float, spread: Float, sideways: Float) {
        val dx = ship.x - x
        val dy = ship.y - y
        val d = max(1f, sqrt(dx * dx + dy * dy))
        egg(x, y, (dx / d + spread) * speed * lead + sideways, speed)
    }

    internal fun spawnMinion(hp: Int) = flock.spawnMinion(hp)

    // ---- collisions ----

    private fun stepShots(dt: Float) {
        var i = bullets.count - 1
        while (i >= 0) {
            val b = bullets[i]
            b.x += b.vx * dt
            b.y += b.vy * dt
            val spent = b.y < -20f || b.x < -30f || b.x > stageW + 30f || bulletHits(b)
            if (mode != SimMode.PLAY) return
            if (spent) bullets.removeAt(i)
            i--
        }
        i = missiles.count - 1
        while (i >= 0) {
            val m = missiles[i]
            m.vx = steer(m)
            m.x += m.vx * dt
            m.y -= Tuning.MISSILE_SPEED * dt
            val hit = missileTouches(m)
            if (hit || m.y < -40f) {
                missiles.removeAt(i)
                if (hit) detonate(m.x, m.y)
                if (mode != SimMode.PLAY) return
            }
            i--
        }
    }

    private fun bulletHits(b: Bullet): Boolean {
        for (j in birds.count - 1 downTo 0) {
            val c = birds[j]
            if (abs(b.x - c.x) < c.halfW && abs(b.y - c.y) < c.halfH) {
                countHit()
                damageBird(j, Tuning.BULLET_DAMAGE, b.x, b.y)
                return true
            }
        }
        if (touchesBoss(b.x, b.y, 0f)) {
            countHit()
            if (commander.hurt(Tuning.BULLET_DAMAGE, b.x, b.y)) finishCommander()
            return true
        }
        return false
    }

    private fun countHit() {
        sectorStats.hits++
        totals.hits++
    }

    private fun touchesBoss(x: Float, y: Float, pad: Float) =
        boss.active && abs(x - boss.x) < Boss.HALF_W + pad && abs(y - boss.y) < Boss.HALF_H + pad

    /** Missiles drift toward the nearest target above them. */
    private fun steer(m: Missile): Float {
        var best = Float.MAX_VALUE
        var dx = 0f
        if (boss.active && boss.y < m.y) {
            dx = boss.x - m.x
            best = abs(dx)
        }
        for (j in 0 until birds.count) {
            val c = birds[j]
            if (c.y > m.y - 20f || c.y < 0f) continue
            val d = abs(c.x - m.x)
            if (d < best && d < 160f) {
                best = d
                dx = c.x - m.x
            }
        }
        return (dx * 4f).coerceIn(-Tuning.MISSILE_HOMING, Tuning.MISSILE_HOMING)
    }

    private fun missileTouches(m: Missile): Boolean {
        if (touchesBoss(m.x, m.y, 4f)) return true
        for (j in 0 until birds.count) {
            val c = birds[j]
            if (abs(m.x - c.x) < c.halfW + 5f && abs(m.y - c.y) < c.halfH + 6f) return true
        }
        return false
    }

    /** Full damage to whatever was struck, splash to neighbours, and nearby eggs are scrambled. */
    private fun detonate(x: Float, y: Float) {
        events.push(EventType.MISSILE_BLAST, x, y)
        for (j in eggs.count - 1 downTo 0) {
            if (within(eggs[j].x - x, eggs[j].y - y, Tuning.BLAST_RADIUS + 14f)) {
                events.push(EventType.EGG_SPLAT, eggs[j].x, eggs[j].y)
                eggs.removeAt(j)
            }
        }
        for (j in birds.count - 1 downTo 0) {
            val c = birds[j]
            val direct = abs(x - c.x) < c.halfW + 5f && abs(y - c.y) < c.halfH + 6f
            if (direct) damageBird(j, Tuning.MISSILE_DAMAGE, c.x, c.y)
            else if (within(c.x - x, c.y - y, Tuning.BLAST_RADIUS)) damageBird(j, Tuning.BLAST_DAMAGE, c.x, c.y)
        }
        if (touchesBoss(x, y, 4f) && commander.hurt(Tuning.MISSILE_DAMAGE, x, y)) finishCommander()
    }

    private fun within(dx: Float, dy: Float, r: Float) = dx * dx + dy * dy < r * r

    private fun damageBird(index: Int, damage: Int, x: Float, y: Float) {
        val b = birds[index]
        b.hp -= damage
        b.flash = 0.07f
        if (b.hp > 0) {
            events.push(EventType.BULLET_HIT, x, y, damage, b.type)
            return
        }
        val points = if (b.isDebris) Content.DEBRIS_SCORE else Content.enemies[b.type].score
        events.push(EventType.BIRD_DOWN, b.x, b.y, points, b.type)
        sectorStats.downed++
        totals.downed++
        val bx = b.x
        val by = b.y
        val minion = b.minion
        birds.removeAt(index)
        award(points)
        maybeDrop(bx, by, minion)
    }

    private fun maybeDrop(x: Float, y: Float, minion: Boolean) {
        killsInSector++
        val kind = when {
            killsInSector == 1 -> PickupKind.CRATE
            killsInSector == 2 -> PickupKind.RATIONS
            rng.unit() >= Tuning.PICKUP_CHANCE * (if (minion) 1.6f else 1f) -> return
            weapon == Content.weapons.lastIndex -> if (rng.unit() < 0.35f) PickupKind.CRATE else PickupKind.RATIONS
            else -> if (rng.unit() < 0.6f) PickupKind.CRATE else PickupKind.RATIONS
        }
        val p = pickups.take() ?: return
        p.x = x.coerceIn(30f, stageW - 30f)
        p.y = y
        p.t = 0f
        p.kind = kind
    }

    private fun stepEggs(dt: Float) {
        val r = Tuning.SHIP_RADIUS + Tuning.EGG_RADIUS
        for (i in eggs.count - 1 downTo 0) {
            val e = eggs[i]
            e.x += e.vx * dt
            e.y += e.vy * dt
            e.spin += dt * 3f
            if (e.y > STAGE_H + 24f || e.x < -30f || e.x > stageW + 30f) {
                eggs.removeAt(i)
            } else if (vulnerable && within(e.x - ship.x, e.y - ship.y, r)) {
                events.push(EventType.EGG_SPLAT, e.x, e.y)
                eggs.removeAt(i)
                downShip()
            }
        }
    }

    private val vulnerable get() = ship.alive && ship.protect <= 0f

    private fun stepBodies() {
        if (!vulnerable) return
        if (boss.active && abs(ship.x - boss.x) < 58f && abs(ship.y - boss.y) < 46f) {
            downShip()
            return
        }
        for (i in 0 until birds.count) {
            val b = birds[i]
            if (abs(ship.x - b.x) < b.halfW + 6f && abs(ship.y - b.y) < b.halfH + 7f) {
                damageBird(i, 3, b.x, b.y)
                downShip()
                return
            }
        }
    }

    private fun downShip() {
        ship.alive = false
        ship.deadT = 0f
        ship.vx = 0f
        ship.vy = 0f
        lives--
        sectorStats.deaths++
        totals.deaths++
        events.push(EventType.DEATH, ship.x, ship.y, lives)
    }

    private fun stepPickups(dt: Float) {
        for (i in pickups.count - 1 downTo 0) {
            val p = pickups[i]
            p.t += dt
            p.y += Tuning.PICKUP_SPEED * dt
            if (p.y > STAGE_H + 26f) {
                pickups.removeAt(i)
            } else if (ship.alive && abs(p.x - ship.x) < 34f && abs(p.y - ship.y) < 32f) {
                pickups.removeAt(i)
                collect(p)
            }
        }
    }

    private fun collect(p: Pickup) {
        if (p.kind == PickupKind.CRATE) {
            val maxed = weapon == Content.weapons.lastIndex
            if (!maxed) weapon++
            events.push(EventType.CRATE, p.x, p.y, if (maxed) Tuning.OVERSTOCK_SCORE else Tuning.PICKUP_SCORE, weapon)
            award(if (maxed) Tuning.OVERSTOCK_SCORE else Tuning.PICKUP_SCORE)
        } else {
            missileCount = min(Tuning.MISSILES_CAP, missileCount + 1)
            events.push(EventType.RATIONS, p.x, p.y, Tuning.PICKUP_SCORE, missileCount)
            award(Tuning.PICKUP_SCORE)
        }
    }

    private fun award(points: Int) {
        score = min(Tuning.SCORE_LIMIT - 1, score + points)
        sectorStats.score += points
        while (score >= nextLifeScore) {
            nextLifeScore += Tuning.EXTRA_LIFE_EVERY
            if (lives in 1 until Tuning.LIVES_CAP) {
                lives++
                events.push(EventType.EXTRA_LIFE, ship.x, ship.y, lives)
            }
        }
    }

    private fun finishCommander() {
        events.push(EventType.BOSS_DOWN, boss.x, boss.y, Tuning.COMMANDER_SCORE)
        for (i in 0 until birds.count) events.push(EventType.BIRD_DOWN, birds[i].x, birds[i].y, 0, birds[i].type)
        for (i in 0 until eggs.count) events.push(EventType.EGG_SPLAT, eggs[i].x, eggs[i].y)
        sectorStats.downed++
        totals.downed++
        award(Tuning.COMMANDER_SCORE)
        if (!ship.alive) homeShip()
        clearField()
        ship.protect = 0f
        lifeBonus = max(1, lives) * Tuning.LIFE_BONUS
        award(lifeBonus)
        // Sector repair.
        lives = min(Tuning.LIVES_CAP, max(1, lives) + 1)
        missileCount = min(Tuning.MISSILES_CAP, missileCount + 1)
        // Leaving during the outro already continues with the next sector.
        checkpoint = if (sector == Content.sectors.lastIndex) null else snapshot(sector + 1, 0)
        outroT = 0f
        mode = SimMode.OUTRO
    }
}
