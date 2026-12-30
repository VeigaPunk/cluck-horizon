package com.ds4cc.cluckhorizon.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class RulesTest {
    private fun GameSim.run(seconds: Float, each: (GameSim) -> Unit = {}) {
        repeat((seconds / Tuning.DT).toInt()) {
            step()
            each(this)
            events.clear()
        }
    }

    private fun GameSim.count(type: EventType) = (0 until events.size).count { events.type(it) == type }

    @Test
    fun checkpointRoundTripsAndRestoresTheEncounter() {
        val sim = GameSim(1200f, 4)
        sim.startSector(1)
        val bot = Autopilot(sim)
        while (sim.wave < 3) {
            bot.drive(Tuning.DT)
            sim.step()
            sim.events.clear()
        }
        val saved = sim.checkpoint!!
        assertEquals(3, saved.wave)
        assertEquals(saved, Checkpoint.decode(saved.encode(), unlocked = 1))

        val again = GameSim(1200f, 99)
        again.resume(saved)
        assertEquals(saved.score, again.score)
        assertEquals(saved.lives, again.lives)
        assertEquals(saved.missiles, again.missileCount)
        assertEquals(saved.weapon, again.weapon)
        assertEquals(saved.sector, again.sector)
        assertEquals("the restored run writes the same checkpoint", saved, again.checkpoint)
        assertTrue(again.ship.protect > 0f)
    }

    @Test
    fun commanderCheckpointGoesStraightToTheCommander() {
        val sim = GameSim(1200f, 4)
        sim.resume(Checkpoint(6, 5, 1000, 2, 1, 3))
        sim.run(4f)
        assertTrue(sim.boss.active)
        assertEquals("CONVOY QUEEN", sim.encounterName)
    }

    @Test
    fun chargeComesStraightDownTheDrawnLane() {
        val sim = GameSim(960f, 12)
        sim.resume(Checkpoint(2, Content.sectors[2].waves.size, 0, 5, 0, 0))
        val bot = Autopilot(sim)
        var guard = 0
        while (!(sim.boss.active && sim.boss.state == BossState.FIGHT && sim.boss.specialIndex == 0) && guard++ < 6000) {
            sim.ship.protect = 5f
            bot.drive(Tuning.DT)
            sim.step()
            sim.events.clear()
        }
        assertEquals(BossState.FIGHT, sim.boss.state)
        assertEquals(0, sim.boss.specialIndex)
        // Put the ship on the far side of the boss just before it telegraphs its first special.
        sim.boss.x = 820f
        sim.ship.x = 100f
        sim.boss.specialT = Tuning.DT * 0.5f
        sim.step()
        assertEquals(BossState.WARN, sim.boss.state)
        assertEquals(Special.CHARGE, sim.boss.pending)
        // The lane is drawn where the ship was, and the boss lines up with it while it warns.
        assertEquals(100f, sim.boss.laneX, 0.01f)
        assertTrue(abs(sim.boss.laneX - sim.boss.x) > 500f)
        while (sim.boss.state == BossState.WARN) {
            sim.ship.protect = 5f
            sim.step()
            sim.events.clear()
        }
        assertEquals(BossState.CHARGE, sim.boss.state)
        while (sim.boss.state == BossState.CHARGE) {
            assertEquals(sim.boss.laneX, sim.boss.x, 0.5f)
            sim.ship.protect = 5f
            sim.step()
            sim.events.clear()
        }
    }

    @Test
    fun resumeSeedsSectorStatsFromSectorStart() {
        val start = Checkpoint(1, 0, 2000, 3, 2, 1, 40, 10, 0, 100, 20)
        val saved = Checkpoint(1, 3, 12500, 4, 3, 2, 95, 40, 2, 350, 80)
        val sim = GameSim(1200f, 9)
        sim.resume(saved, start)
        assertEquals(10500, sim.sectorStats.score)
        assertEquals(55f, sim.sectorStats.seconds, 0.001f)
        assertEquals(30, sim.sectorStats.downed)
        assertEquals(2, sim.sectorStats.deaths)
        assertEquals(250, sim.sectorStats.shots)
        assertEquals(60, sim.sectorStats.hits)
        assertEquals(saved.seconds.toFloat(), sim.totals.seconds, 0.001f)

        val freshWave = GameSim(1200f, 9)
        freshWave.resume(saved.copy(wave = 0), start)
        assertEquals(0, freshWave.sectorStats.score)

        val otherSector = GameSim(1200f, 9)
        otherSector.resume(saved, start.copy(sector = 2))
        assertEquals(0, otherSector.sectorStats.score)

        // Callers without a sector start (and published saves) still resume cleanly.
        otherSector.resume(saved)
        assertEquals(saved.score, otherSector.score)
        assertEquals(0, otherSector.sectorStats.score)
    }

    @Test
    fun commanderDefeatSavesNextSectorDuringOutro() {
        val sim = GameSim(1200f, 5)
        sim.resume(Checkpoint(0, 5, 2000, 5, 6, 3))
        val bot = Autopilot(sim)
        while (sim.mode == SimMode.PLAY) {
            bot.drive(Tuning.DT)
            sim.step()
            sim.events.clear()
        }
        assertEquals(SimMode.OUTRO, sim.mode)
        val next = sim.checkpoint
        assertNotNull(next)
        assertEquals(1, next!!.sector)
        assertEquals(0, next.wave)
        assertEquals(sim.score, next.score)
        assertEquals(sim.lives, next.lives)
        sim.run(Tuning.OUTRO_S - 0.5f)
        assertEquals(SimMode.OUTRO, sim.mode)
        assertEquals(1, sim.checkpoint!!.sector)
    }

    @Test
    fun corruptCheckpointsAreRejected() {
        val good = Checkpoint(2, 1, 4000, 3, 2, 1, 60, 20, 1, 300, 100)
        assertNotNull(Checkpoint.decode(good.encode(), 2))
        assertNull("sector not unlocked", Checkpoint.decode(good.encode(), 1))
        val bad = listOf(
            null, "", "garbage", "1,2,3", "1,2,1,4000,3,2,1,60,20,1,300,x", "9,2,1,4000,3,2,1,60,20,1,300,100",
            good.copy(sector = -1).encode(), good.copy(sector = 8).encode(), good.copy(wave = 6).encode(),
            good.copy(wave = -1).encode(), good.copy(score = -5).encode(), good.copy(score = Int.MAX_VALUE).encode(),
            good.copy(lives = 0).encode(), good.copy(lives = 6).encode(), good.copy(missiles = 7).encode(),
            good.copy(weapon = 4).encode(), good.copy(hits = 301).encode(), good.copy(seconds = -1).encode(),
            good.encode() + ",1", "1,99999999999,0,0,3,2,0,0,0,0,0,0",
        )
        for (text in bad) assertNull("accepted: $text", Checkpoint.decode(text, 7))
    }

    @Test
    fun firstKillDropsACrateAndTheSecondDropsRations() {
        val sim = GameSim(1200f, 3)
        sim.startSector(0)
        val bot = Autopilot(sim)
        val drops = ArrayList<PickupKind>()
        var seen = 0
        while (sim.totals.downed < 2) {
            bot.drive(Tuning.DT)
            sim.step()
            if (sim.totals.downed > seen) {
                seen = sim.totals.downed
                drops += sim.pickups[sim.pickups.count - 1].kind
            }
            sim.events.clear()
        }
        assertEquals(listOf(PickupKind.CRATE, PickupKind.RATIONS), drops)
    }

    @Test
    fun livesWeaponsAndMissilesStayWithinTheirCaps() {
        val sim = GameSim(1200f, 1)
        sim.startSector(0)
        val bot = Autopilot(sim)
        var extraLives = 0
        var t = 0f
        while (sim.mode != SimMode.WIN && sim.mode != SimMode.GAME_OVER && t < 2000f) {
            if (sim.mode == SimMode.CLEAR) sim.nextSector()
            bot.drive(Tuning.DT)
            sim.step()
            extraLives += sim.count(EventType.EXTRA_LIFE)
            sim.events.clear()
            assertTrue(sim.lives in 0..Tuning.LIVES_CAP)
            assertTrue(sim.missileCount in 0..Tuning.MISSILES_CAP)
            assertTrue(sim.weapon in Content.weapons.indices)
            assertTrue(sim.ship.x in 0f..sim.stageW && sim.ship.y in Tuning.SHIP_MIN_Y..Tuning.SHIP_MAX_Y)
            t += Tuning.DT
        }
        assertEquals(SimMode.WIN, sim.mode)
        assertEquals("the top weapon was reached", Content.weapons.lastIndex, sim.weapon)
        assertTrue("$extraLives extra lives", extraLives >= 1)
    }

    @Test
    fun extraLifeArrivesWhenTheScoreCrossesFiveThousand() {
        val sim = GameSim(1200f, 8)
        sim.resume(Checkpoint(0, 1, 4900, 2, 2, 1))
        val bot = Autopilot(sim)
        var livesWhenAwarded = -1
        var t = 0f
        while (livesWhenAwarded < 0 && t < 60f) {
            bot.drive(Tuning.DT)
            sim.step()
            if (sim.count(EventType.EXTRA_LIFE) > 0) livesWhenAwarded = sim.lives
            sim.events.clear()
            t += Tuning.DT
        }
        assertTrue(sim.score >= 5000)
        assertEquals(3 - sim.totals.deaths, livesWhenAwarded)
    }

    @Test
    fun respawnTakesOnePointTwoSecondsThenProtectsForTwo() {
        val sim = GameSim(1200f, 2)
        sim.startSector(0)
        while (sim.count(EventType.DEATH) == 0) {
            sim.events.clear()
            sim.step()
        }
        val lives = sim.lives
        assertEquals(2, lives)
        var down = 0f
        while (!sim.ship.alive) {
            sim.step()
            down += Tuning.DT
        }
        assertEquals(1.2f, down, 0.03f)
        assertEquals(2f, sim.ship.protect, 0.03f)
        while (sim.ship.protect > 0f) {
            sim.step()
            assertTrue("hit while protected", sim.ship.alive)
        }
        assertEquals(lives, sim.lives)
    }

    @Test
    fun everyTelegraphIsFollowedByExactlyOneSpecial() {
        for (sector in Content.sectors.indices) {
            val sim = GameSim(1200f, 20L + sector)
            sim.resume(Checkpoint(sector, Content.sectors[sector].waves.size, 0, 5, 0, 0))
            val bot = Autopilot(sim)
            var open = -1
            var sinceWarn = 0f
            var specials = 0
            var t = 0f
            while (sim.mode == SimMode.PLAY && t < 60f) {
                bot.drive(Tuning.DT)
                sim.setFire(false)
                val eggsBefore = sim.eggs.count
                sim.step()
                sinceWarn += Tuning.DT
                for (i in 0 until sim.events.size) when (sim.events.type(i)) {
                    EventType.BOSS_WARN -> {
                        assertEquals("overlapping telegraph", -1, open)
                        open = sim.events.detail(i)
                        sinceWarn = 0f
                    }
                    EventType.BOSS_SPECIAL -> {
                        assertEquals("special without its telegraph", open, sim.events.detail(i))
                        val expected = if (open == Special.CHARGE.ordinal) Tuning.CHARGE_TELEGRAPH_S else Tuning.TELEGRAPH_S
                        assertEquals(expected, sinceWarn, 0.03f)
                        if (open == Special.RADIAL.ordinal) {
                            val burst = Content.sectors[sector].boss.burst
                            assertTrue("one burst only", sim.eggs.count - eggsBefore in burst - 3..burst + 2)
                        }
                        open = -1
                        specials++
                    }
                    else -> Unit
                }
                sim.events.clear()
                t += Tuning.DT
            }
            assertTrue("sector ${sector + 1} commander only used $specials specials", specials >= 2)
        }
    }

    @Test
    fun pauseFreezesEverything() {
        val sim = GameSim(1200f, 5)
        sim.startSector(3)
        sim.setFire(true)
        sim.run(8f)
        fun shot() = listOf<Any>(
            sim.score, sim.ship.x, sim.waveT, sim.eggs.count, sim.bullets.count, sim.totals.seconds,
            if (sim.birds.count > 0) sim.birds[0].x else 0f, if (sim.eggs.count > 0) sim.eggs[0].y else 0f,
        )
        val before = shot()
        sim.paused = true
        sim.setAxis(1f, 0f)
        assertFalse(sim.launchMissile())
        sim.run(5f)
        assertEquals(before, shot())
        sim.paused = false
        sim.run(0.5f)
        assertTrue(before != shot())
    }

    @Test
    fun dragMovesTheShipRelativelyWithACappedSpeed() {
        val sim = GameSim(1200f, 5)
        sim.startSector(0)
        val x0 = sim.ship.x
        sim.dragBegin()
        sim.step()
        assertEquals("touching down does not move the ship", x0, sim.ship.x, 0.001f)
        sim.dragBy(300f, 0f)
        var last = sim.ship.x
        repeat(240) {
            sim.step()
            assertTrue(sim.ship.x - last <= Tuning.DRAG_MAX_SPEED * Tuning.DT + 0.01f)
            last = sim.ship.x
        }
        assertEquals(x0 + 300f * Tuning.DRAG_GAIN, sim.ship.x, 1f)
        sim.dragBy(-5000f, 5000f)
        repeat(480) { sim.step() }
        assertEquals(Tuning.SHIP_MARGIN_X, sim.ship.x, 1f)
        assertEquals(Tuning.SHIP_MAX_Y, sim.ship.y, 1f)
        sim.dragBy(20f, 0f)
        repeat(60) { sim.step() }
        assertTrue("no dead zone at the wall", sim.ship.x > Tuning.SHIP_MARGIN_X + 20f)
    }

    @Test
    fun missileHurtsTheCommanderByTwelve() {
        val sim = GameSim(1200f, 5)
        sim.resume(Checkpoint(0, 5, 0, 5, 6, 0))
        while (!sim.boss.active || sim.boss.state == BossState.ENTER) sim.step()
        sim.events.clear()
        val hp = sim.boss.hp
        assertTrue(sim.launchMissile())
        while (sim.count(EventType.MISSILE_BLAST) == 0) {
            sim.events.clear()
            sim.step()
        }
        assertEquals(hp - Tuning.MISSILE_DAMAGE, sim.boss.hp)
    }

    @Test
    fun commanderClearRepairsALifeAndAddsAMissile() {
        val sim = GameSim(1200f, 5)
        sim.resume(Checkpoint(0, 5, 0, 2, 0, 3))
        val bot = Autopilot(sim)
        var lives = 0
        var missiles = 0
        while (sim.mode == SimMode.PLAY) {
            lives = sim.lives
            missiles = sim.missileCount
            bot.drive(Tuning.DT)
            sim.step()
            sim.events.clear()
        }
        assertEquals(SimMode.OUTRO, sim.mode)
        assertEquals(lives + 1, sim.lives)
        assertEquals(minOf(6, missiles + 1), sim.missileCount)
        assertEquals(lives * Tuning.LIFE_BONUS, sim.lifeBonus)
        sim.run(3f)
        assertEquals(SimMode.CLEAR, sim.mode)
        sim.nextSector()
        assertEquals(1, sim.sector)
        assertEquals(SimMode.PLAY, sim.mode)
    }

    @Test
    fun badTimeStepsAreIgnored() {
        val sim = GameSim(1200f, 5)
        sim.startSector(0)
        val gap = sim.gapT
        sim.step(Float.NaN)
        sim.step(-1f)
        sim.step(0f)
        assertEquals(gap, sim.gapT, 0f)
        assertTrue(GameSim(5000f, 1).stageW == Tuning.MAX_STAGE_W && GameSim(10f, 1).stageW == Tuning.MIN_STAGE_W)
    }

    @Test
    fun steadyFlightAllocatesNothing() {
        val threads = java.lang.management.ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        val id = @Suppress("DEPRECATION") Thread.currentThread().id
        val sim = GameSim(1200f, 4)
        fun fly(steps: Int) = repeat(steps) {
            sim.setAxis(if (it / 90 % 2 == 0) 1f else -1f, 0f)
            sim.setFire(true)
            sim.step()
            sim.events.clear()
        }
        // The first rounds warm the code up; the last one is measured.
        for (sector in 0..2) {
            sim.startSector(sector)
            fly(500)
            val before = threads.getThreadAllocatedBytes(id)
            fly(1200)
            val used = threads.getThreadAllocatedBytes(id) - before
            if (sector == 2) assertTrue("$used bytes in ten seconds of flight", used < 8_000)
        }
    }
}
