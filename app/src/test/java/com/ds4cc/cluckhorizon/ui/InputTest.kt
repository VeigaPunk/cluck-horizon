package com.ds4cc.cluckhorizon.ui

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.ds4cc.cluckhorizon.sim.Checkpoint
import com.ds4cc.cluckhorizon.sim.SimMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class InputTest {
    private fun flight(settings: Settings = Settings()) = Rig(Device.phone, prepare = { save(settings) }).apply {
        flyTo(0, 0)
        frames(10)
    }

    @Test
    fun dragIsRelativeAndNeverJumps() = flight().run {
        val x = sim.ship.x
        press(0, 200f, 200f)
        frames(20)
        assertEquals("landing a finger far away moves nothing", x, sim.ship.x, 0.5f)
        drag(0, 300f, 200f)
        frames(60)
        assertTrue("a 100 unit drag moved ${sim.ship.x - x}", sim.ship.x - x in 100f..160f)
        lift(0)
        val rest = sim.ship.x
        frames(60)
        assertEquals("the ship stays where it was put", rest, sim.ship.x, 6f)
    }

    @Test
    fun liftingTheFirstFingerHandsOverWithoutAJump() = flight().run {
        press(0, 300f, 300f)
        press(1, 800f, 350f)
        frames(5)
        lift(0)
        val x = sim.ship.x
        drag(1, 801f, 350f)
        frames(40)
        assertEquals(x, sim.ship.x, 4f)
        drag(1, 841f, 350f)
        frames(40)
        assertTrue(sim.ship.x > x + 25f)
    }

    @Test
    fun missileButtonLaunchesOncePerTap() = flight().run {
        val m = game.controls.missile
        val before = sim.missileCount
        press(0, 300f, 300f)
        press(1, m.x, m.y)
        frames(30)
        assertEquals(before - 1, sim.missileCount)
        assertTrue(game.controls.dragging)
        lift(1)
        press(1, m.x, m.y)
        frames(3)
        assertEquals(before - 2, sim.missileCount)
    }

    @Test
    fun pauseNeedsAReleaseOnTheButton() = flight().run {
        val p = game.controls.pause
        press(0, p.x, p.y)
        frames(2)
        drag(0, 300f, 400f)
        lift(0)
        frames(2)
        assertEquals(Screen.PLAY, game.screen)
        tap(p.x, p.y)
        frames(2)
        assertEquals(Screen.PAUSE, game.screen)
        val before = sim.waveT
        frames(60)
        assertEquals("time stands still", before, sim.waveT, 0f)
    }

    @Test
    fun stickAndFireTogether() = flight(Settings(stick = true)).run {
        val x = sim.ship.x
        press(0, 250f, 400f)
        drag(0, 320f, 400f)
        press(1, game.controls.fire.x, game.controls.fire.y)
        frames(150)
        assertTrue(sim.ship.x > x + 40f)
        assertTrue(sim.bullets.count > 0)
        lift(0)
        frames(90)
        val rest = sim.ship.x
        frames(20)
        assertEquals("the ship coasts to a stop", rest, sim.ship.x, 1.5f)
        assertTrue("fire is still held", game.controls.fire.held)
    }

    @Test
    fun dragFireSetting() {
        for (always in listOf(true, false)) flight(Settings(alwaysFire = always)).run {
            frames(260)
            assertEquals(always, sim.sectorStats.shots > 0)
            press(0, 300f, 300f)
            frames(60)
            assertTrue(sim.sectorStats.shots > 0)
        }
    }

    @Test
    fun gamepad() = flight().run {
        fun stick(x: Float) {
            val p = MotionEvent.PointerProperties().apply { id = 0 }
            val c = MotionEvent.PointerCoords().apply { setAxisValue(MotionEvent.AXIS_X, x) }
            val e = MotionEvent.obtain(0, 0, MotionEvent.ACTION_MOVE, 1, arrayOf(p), arrayOf(c), 0, 0, 1f, 1f, 3, 0, InputDevice.SOURCE_JOYSTICK, 0)
            assertTrue(game.motion(e))
            e.recycle()
        }
        val x = sim.ship.x
        stick(-1f)
        frames(30)
        assertTrue(sim.ship.x < x - 40f)
        stick(0f)
        val missiles = sim.missileCount
        game.key(KeyEvent.KEYCODE_BUTTON_B, true)
        game.key(KeyEvent.KEYCODE_BUTTON_B, true, repeat = true)
        assertEquals(missiles - 1, sim.missileCount)
        game.key(KeyEvent.KEYCODE_BUTTON_START, true)
        assertEquals(Screen.PAUSE, game.screen)
        game.key(KeyEvent.KEYCODE_BUTTON_B, true)
        assertEquals("B backs out of a menu", Screen.PLAY, game.screen)
        assertFalse(game.key(KeyEvent.KEYCODE_VOLUME_DOWN, true))
    }

    @Test
    fun hammeringFireDoesNotDismissTheResults() {
        Rig(Device.phone).run {
            flyTo(2, 1, lives = 1)
            play(120f, pilot = false)
            assertEquals(Screen.GAME_OVER, game.screen)
            game.key(KeyEvent.KEYCODE_SPACE, true)
            game.key(KeyEvent.KEYCODE_SPACE, true)
            tap(game.viewport!!.centreX, 430f)
            assertEquals(Screen.GAME_OVER, game.screen)
            frames(60)
            // The first press only shows the focus, the second confirms.
            repeat(2) { game.key(KeyEvent.KEYCODE_ENTER, true) }
            assertEquals("retry from the checkpoint", Screen.PLAY, game.screen)
            assertEquals(1, sim.wave)
            assertEquals(2, sim.sector)
            assertEquals(3, sim.lives)
        }
    }

    @Test
    fun saveAndQuitKeepsTheCheckpoint() = Rig(Device.phone).run {
        flyTo(3, 2)
        game.pause()
        game.quitToTitle()
        assertNull(game.sim)
        assertEquals(3, store.checkpoint!!.sector)
        assertEquals(2, store.checkpoint!!.wave)
        game.continueFlight()
        assertEquals(2, sim.wave)
        assertEquals(SimMode.PLAY, sim.mode)
        game.back(); game.back(); game.back(); game.quitToTitle(); game.back()
        assertEquals("back on the title leaves the app", 1, exits)
    }

    @Test
    fun settingsPersist() = Rig(Device.phone).run {
        val s = Settings(music = 0, effects = 10, stick = true, alwaysFire = false, haptics = false, reducedMotion = true, leftHanded = true)
        game.applySettings(s)
        assertEquals(s, Store(RuntimeEnvironment.getApplication()).settings)
    }

    @Test
    fun damagedPreferencesFallBack() {
        val app = RuntimeEnvironment.getApplication()
        val prefs = app.getSharedPreferences(Store.FILE, 0)
        prefs.edit().clear()
            .putString(Store.BEST, "lots").putInt(Store.UNLOCKED, 99).putInt(Store.SECTOR_BEST + 2, -5)
            .putInt(Store.HOW_TO, 1).putString(Store.CHECKPOINT, "7|garbage|;;").putBoolean(Store.SECTOR_START, true)
            .putInt("music", 400).putString("stick", "yes").commit()
        Store(app).run {
            assertEquals(0, best)
            assertEquals(0, unlocked)
            assertEquals(0, sectorBest(2))
            assertFalse(howToSeen)
            assertNull(checkpoint)
            assertNull(sectorStart)
            assertEquals(Settings(), settings)
        }
        // A well-formed checkpoint for a sector that was never opened is refused too.
        prefs.edit().clear().putString(Store.CHECKPOINT, Checkpoint(6, 1, 100, 3, 2, 1).encode()).commit()
        assertNull(Store(app).checkpoint)
    }
}
