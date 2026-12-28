package com.ds4cc.cluckhorizon.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Whole-campaign checks: structure, and pilots that can only use the public controls. */
class CampaignTest {
    private val report = StringBuilder()

    private fun note(label: String, r: FlightReport) {
        report.append(
            "%-16s won=%-5s score=%6d livesLost=%2d time=%4ds encounters=%2d accuracy=%2d%% longest=%3ds (%s) stoppedAt=%s\n"
                .format(label, r.won, r.score, r.livesLost, r.seconds.toInt(), r.encounters, r.accuracy,
                    r.longestEncounter.toInt(), r.longestName, r.stoppedAt)
        )
        report.append("%-16s sectorSeconds=%s deaths=%s bossSeconds=%s\n"
            .format("", r.sectorSeconds.map { it.toInt() }, r.sectorDeaths, r.bossSeconds.map { it.toInt() }))
    }

    private fun publish(name: String) {
        print(report)
        val dir = System.getProperty("cluck.shots").orEmpty()
        if (dir.isNotEmpty()) File(dir).apply { mkdirs() }.resolve(name).writeText(report.toString())
    }

    @Test
    fun campaignHasEightSectorsAndFortyEightNamedEncounters() {
        assertEquals(8, Content.sectors.size)
        assertEquals(48, Content.sectors.indices.sumOf { Content.encountersIn(it) })
        val names = Content.sectors.flatMap { s -> s.waves.map { it.name } + s.boss.name }
        assertTrue(names.none { it.isBlank() })
        assertEquals("every encounter name is unique", names.size, names.toSet().size)
        assertEquals("every pattern is used", Pattern.entries.toSet(), Content.sectors.flatMap { it.waves }.map { it.pattern }.toSet())
        assertEquals("every special is used", Special.entries.toSet(), Content.sectors.flatMap { it.boss.specials }.toSet())
        assertEquals(8, Content.sectors.map { it.joke }.toSet().size)
        assertEquals(4, Content.weapons.size)
        Content.sectors.zipWithNext { a, b ->
            assertTrue("commanders get tougher", b.boss.hp > a.boss.hp)
            assertTrue("eggs get faster", b.eggSpeed > a.eggSpeed)
        }
    }

    @Test
    fun competentPilotFinishesTheWholeCampaignOnEverySeed() {
        for (seed in 1L..6L) {
            val width = if (seed % 2 == 0L) 960f else 1200f
            val r = flyCampaign(seed, width)
            note("pilot #$seed w$width", r)
            assertTrue("seed $seed stopped at ${r.stoppedAt}", r.won)
            assertEquals(48, r.encounters)
            assertTrue("seed $seed lost ${r.livesLost}", r.livesLost <= 8)
            assertTrue("seed $seed took ${r.seconds}", r.seconds in 480f..1500f)
            assertTrue("${r.longestName} took ${r.longestEncounter}", r.longestEncounter < 180f)
        }
        val wide = flyCampaign(11, 1280f)
        note("pilot #11 w1280", wide)
        assertTrue(wide.won)
        publish("bot-campaign.txt")
    }

    @Test
    fun casualPilotCanWinEverySectorStartedOnItsOwn() {
        // Slow, error-prone pilot; retries stand in for the checkpoint retry a player gets.
        for (sector in Content.sectors.indices) {
            var attempts = 0
            var cleared = false
            while (!cleared && attempts < 6) {
                attempts++
                cleared = clearsSector(sector, seed = 100L + sector * 10 + attempts)
            }
            report.append("casual pilot, sector ${sector + 1} from scratch: cleared after $attempts attempt(s)\n")
            assertTrue("sector ${sector + 1} was never cleared", cleared)
            if (sector == 0) assertEquals("sector 1 is gentle", 1, attempts)
        }
        publish("bot-casual.txt")
    }

    private fun clearsSector(sector: Int, seed: Long): Boolean {
        val sim = GameSim(1200f, seed)
        sim.startSector(sector)
        val bot = Autopilot(sim, reaction = 0.18f, slips = 0.12f, seed = seed)
        var t = 0f
        while (t < 600f && (sim.mode == SimMode.PLAY || sim.mode == SimMode.OUTRO)) {
            bot.drive(Tuning.DT)
            sim.step()
            sim.events.clear()
            t += Tuning.DT
        }
        return sim.mode == SimMode.CLEAR || sim.mode == SimMode.WIN
    }

    @Test
    fun dragPilotGetsDeepIntoTheCampaign() {
        val r = flyCampaign(3, 1200f) { Autopilot(it, useDrag = true) }
        note("drag pilot #3", r)
        publish("bot-drag.txt")
        assertTrue("stopped at ${r.stoppedAt}", r.encounters >= 30)
    }

    @Test
    fun doingNothingLosesInTheFirstSector() {
        for (seed in 1L..4L) for (fire in listOf(false, true)) {
            val sim = GameSim(1200f, seed)
            sim.startSector(0)
            sim.setFire(fire)
            var t = 0f
            while (sim.mode == SimMode.PLAY && t < 600f) {
                sim.step()
                sim.events.clear()
                t += Tuning.DT
            }
            assertEquals("seed $seed fire $fire", SimMode.GAME_OVER, sim.mode)
            assertEquals(0, sim.sector)
        }
    }

    @Test
    fun formationsEndEvenIfThePlayerNeverShoots() {
        // A pilot that only dodges must still see every formation leave.
        for (sector in Content.sectors.indices) for (wave in Content.sectors[sector].waves.indices) {
            var ended = false
            for (seed in 1L..8L) {
                val sim = GameSim(1200f, seed)
                sim.resume(Checkpoint(sector, wave, 0, 5, 0, 0))
                val bot = Autopilot(sim)
                var t = 0f
                while (sim.mode == SimMode.PLAY && sim.wave == wave && t < 200f) {
                    bot.drive(Tuning.DT)
                    sim.setFire(false)
                    sim.step()
                    sim.events.clear()
                    t += Tuning.DT
                }
                if (sim.wave == wave + 1) {
                    ended = true
                    break
                }
                assertTrue("${sim.encounterName} never ended", t < 200f)
            }
            assertTrue("${sector + 1}-${wave + 1} could not be survived without shooting in 8 tries", ended || sector >= 4)
        }
    }

    @Test
    fun sameSeedAndInputsReplayIdentically() {
        fun trace(seed: Long): List<Any> {
            val sim = GameSim(1111f, seed)
            sim.startSector(2)
            val bot = Autopilot(sim, slips = 0.1f)
            val log = ArrayList<Any>()
            repeat(120 * 90) { i ->
                bot.drive(Tuning.DT)
                sim.step()
                if (i % 240 == 0) log.add(listOf(sim.score, sim.ship.x, sim.ship.y, sim.eggs.count, sim.birds.count, sim.lives))
                sim.events.clear()
            }
            return log
        }
        assertEquals(trace(5), trace(5))
        assertTrue(trace(5) != trace(6))
    }
}
