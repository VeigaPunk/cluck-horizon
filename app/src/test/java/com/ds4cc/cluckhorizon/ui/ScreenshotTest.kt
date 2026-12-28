package com.ds4cc.cluckhorizon.ui

import android.graphics.Bitmap
import com.ds4cc.cluckhorizon.sim.BossState
import com.ds4cc.cluckhorizon.sim.Checkpoint
import com.ds4cc.cluckhorizon.sim.Content
import com.ds4cc.cluckhorizon.sim.GameSim
import com.ds4cc.cluckhorizon.sim.SimMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders every screen through the real game code. With -Dcluck.shots the PNGs are kept for review. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ScreenshotTest {
    private fun assertDrawn(b: Bitmap) {
        val seen = HashSet<Int>()
        for (y in 0 until b.height step 37) for (x in 0 until b.width step 41) {
            val p = b.getPixel(x, y)
            assertEquals("uncovered pixel at $x,$y", 255, p ushr 24)
            seen += p
        }
        assertTrue("only ${seen.size} colours", seen.size > 60)
    }

    private fun Rig.keep(name: String) = assertDrawn(shot(name))

    private val midGame: Store.() -> Unit = {
        unlock(4)
        offerBest(48250)
        intArrayOf(9120, 12480, 11060, 15540).forEachIndexed { i, s -> offerSectorBest(i, s) }
        saveCheckpoint(Checkpoint(4, 2, 41200, 3, 2, 2))
    }

    @Test
    fun menus() {
        for (d in Device.all + Device.small + Device.fold) {
            Rig(d).apply { frames(40); keep("title-first") }
            Rig(d, prepare = midGame).apply {
                frames(90)
                keep("title")
                game.go(Screen.SECTORS); frames(5); keep("sectors")
                game.go(Screen.TITLE)
                game.go(Screen.SETTINGS); frames(5); keep("settings")
                game.go(Screen.TITLE)
                game.go(Screen.HOW_TO); frames(60); keep("howto")
            }
        }
        Rig(Device.phone, prepare = { save(Settings(stick = true)) }).apply { game.go(Screen.HOW_TO); frames(30); keep("howto-stick") }
    }

    @Test
    fun everySectorMidWave() {
        for (sector in Content.sectors.indices) {
            val wave = intArrayOf(2, 1, 2, 2, 3, 4, 1, 0)[sector]
            fun busy(s: GameSim) = s.eggs.count >= 2 && s.pickups.count > 0 && s.waveT > 3f && s.birds.count >= 4 && s.bullets.count > 1
            val rig = (40L..160L).firstNotNullOfOrNull { seed ->
                Rig(Device.phone, seed).takeIf {
                    it.flyTo(sector, wave, weapon = sector / 2)
                    it.play(25f, until = ::busy)
                    it.game.screen == Screen.PLAY && busy(it.sim)
                }
            }
            checkNotNull(rig) { "sector ${sector + 1} never got busy" }.frames(1)
            rig.keep("sector-${sector + 1}")
        }
        for (d in listOf(Device.hd, Device.tablet, Device.small)) Rig(d, seed = 3).apply {
            flyTo(4, 2)
            play(30f) { it.eggs.count >= 3 && it.waveT > 4f }
            keep("play")
        }
    }

    @Test
    fun beltsAndColumns() {
        for ((sector, wave) in listOf(1 to 3, 1 to 4, 6 to 2)) Rig(Device.phone, seed = 8).apply {
            flyTo(sector, wave)
            play(9f)
            keep("stream-${sector + 1}-${wave + 1}")
        }
    }

    @Test
    fun everyCommanderWithTelegraph() {
        for (sector in Content.sectors.indices) Rig(Device.phone, seed = 60L + sector).apply {
            flyTo(sector, 5, weapon = 0, missiles = 0)
            play(40f) { it.boss.active && it.boss.state == BossState.WARN && it.boss.warn < 0.4f && it.boss.specialIndex > sector % 2 }
            frames(2)
            keep("boss-${sector + 1}")
        }
    }

    @Test
    fun banners() {
        Rig(Device.phone).apply {
            game.startSector(0); frames(50); keep("banner-sector")
            flyTo(3, 2); frames(40); keep("banner-wave")
            flyTo(3, 5); frames(40); keep("banner-boss")
        }
        Rig(Device.hd, prepare = midGame).apply { flyTo(2, 1); frames(40); keep("banner-wave") }
    }

    @Test
    fun pauseAndSettingsOverAFlight() {
        for (d in Device.all + Device.small) Rig(d).apply {
            flyTo(2, 0)
            play(5f)
            game.pause()
            assertEquals(Screen.PAUSE, game.screen)
            frames(5)
            keep("pause")
            game.go(Screen.SETTINGS); frames(5)
            if (d === Device.phone) keep("pause-settings")
            game.back()
            assertEquals("settings return to the pause screen", Screen.PAUSE, game.screen)
        }
    }

    @Test
    fun sectorClear() {
        for (d in Device.all + Device.small) Rig(d).apply {
            flyTo(4, 5, weapon = 3, lives = 5)
            play(200f) { it.mode == SimMode.OUTRO && it.outroT > 0.5f }
            if (d === Device.phone) keep("outro")
            play(5f)
            assertEquals(Screen.CLEAR, game.screen)
            frames(20)
            if (d === Device.phone) keep("clear-early")
            frames(160)
            keep("clear")
            assertEquals(5, store.unlocked)
            assertEquals(5, store.checkpoint!!.sector)
        }
    }

    @Test
    fun gameOver() {
        for (d in Device.all + Device.small) Rig(d).apply {
            flyTo(5, 1, lives = 1, score = 30250)
            play(120f, pilot = false)
            assertEquals(Screen.GAME_OVER, game.screen)
            frames(160)
            keep("gameover")
        }
    }

    @Test
    fun victory() {
        for (d in Device.all + Device.small) {
            for (seed in 1L..8L) {
                val rig = Rig(d, seed)
                rig.flyTo(7, 5, weapon = 3, lives = 5, missiles = 6, score = 98200)
                rig.play(260f)
                if (rig.game.screen != Screen.VICTORY) continue
                rig.frames(300)
                rig.keep("victory")
                assertEquals(null, rig.store.checkpoint)
                break
            }
        }
    }

    @Test
    fun controlLayouts() {
        Rig(Device.phone, prepare = { save(Settings(stick = true)) }).apply {
            flyTo(0, 3); play(5f)
            press(0, 230f, 400f); drag(0, 285f, 370f)
            press(1, game.controls.fire.x, game.controls.fire.y)
            frames(4)
            keep("stick")
        }
        Rig(Device.phone, prepare = { save(Settings(stick = true, leftHanded = true)) }).apply {
            flyTo(0, 3); play(5f)
            press(0, 900f, 400f); drag(0, 850f, 420f)
            frames(4)
            keep("stick-left")
        }
        Rig(Device.phone, prepare = { save(Settings(leftHanded = true)) }).apply { flyTo(3, 1); play(5f); keep("drag-left") }
        Rig(Device.small, prepare = { save(Settings(stick = true)) }).apply { flyTo(3, 1); play(5f); keep("stick") }
    }

    @Test
    fun deathAndRespawn() {
        Rig(Device.phone).apply {
            flyTo(0, 0, lives = 3)
            play(120f, pilot = false) { !it.ship.alive && it.ship.deadT > 0.12f }
            keep("death")
            play(5f, pilot = false) { it.ship.alive && it.ship.protect < 1.7f }
            keep("respawn")
        }
    }
}
