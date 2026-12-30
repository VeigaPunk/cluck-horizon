package com.ds4cc.cluckhorizon

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.View.MeasureSpec.EXACTLY
import android.view.View.MeasureSpec.makeMeasureSpec
import com.ds4cc.cluckhorizon.audio.AudioEngine
import com.ds4cc.cluckhorizon.audio.Songs
import com.ds4cc.cluckhorizon.ui.GameView
import com.ds4cc.cluckhorizon.ui.Screen
import com.ds4cc.cluckhorizon.ui.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The real activity, view, audio engine and event dispatch, across old and new Android versions. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [26, 29, 31, 35], qualifiers = "w914dp-h411dp-land-420dpi")
class MainActivityTest {
    private lateinit var controller: ActivityController<MainActivity>
    private val view: GameView get() = controller.get().view
    private val game get() = view.game
    private lateinit var canvas: Canvas

    @Before
    fun freshInstall() {
        RuntimeEnvironment.getApplication().getSharedPreferences(Store.FILE, 0).edit().clear().commit()
        controller = Robolectric.buildActivity(MainActivity::class.java)
    }

    private fun size(w: Int, h: Int) {
        view.measure(makeMeasureSpec(w, EXACTLY), makeMeasureSpec(h, EXACTLY))
        view.layout(0, 0, w, h)
    }

    private fun open() {
        controller.create().start().resume().visible()
        controller.windowFocusChanged(true)
        size(2400, 1080)
        canvas = Canvas(Bitmap.createBitmap(2400, 1080, Bitmap.Config.ARGB_8888))
    }

    private fun draw(n: Int) = repeat(n) {
        SystemClock.setCurrentTimeMillis(SystemClock.uptimeMillis() + 16)
        view.draw(canvas)
    }

    private fun touch(action: Int, vararg points: Triple<Int, Float, Float>) {
        val now = SystemClock.uptimeMillis()
        val props = points.map { MotionEvent.PointerProperties().apply { id = it.first; toolType = MotionEvent.TOOL_TYPE_FINGER } }
        val coords = points.map { MotionEvent.PointerCoords().apply { x = it.second; y = it.third; pressure = 1f; size = 1f } }
        val e = MotionEvent.obtain(now, now, action, points.size, props.toTypedArray(), coords.toTypedArray(), 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
        assertTrue(view.dispatchTouchEvent(e))
        e.recycle()
    }

    private fun tapStage(x: Float, y: Float) {
        val vp = game.viewport!!
        val p = Triple(0, x * vp.scale + vp.offsetX, y * vp.scale + vp.offsetY)
        touch(MotionEvent.ACTION_DOWN, p)
        touch(MotionEvent.ACTION_UP, p)
    }

    private fun press(code: Int) {
        assertTrue(view.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code)))
        assertTrue(view.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code)))
    }

    /** Title, instructions, flight: the path of a first launch, by touch alone. */
    private fun startFlight() {
        draw(3)
        assertEquals(Screen.TITLE, game.screen)
        val vp = game.viewport!!
        val play = generateSequence(540f * 0.45f) { it + 12f }.takeWhile { it < 540f * 0.8f }
        for (y in play) {
            tapStage(vp.centreX, y)
            if (game.screen != Screen.TITLE) break
        }
        assertEquals("a first flight opens with the instructions", Screen.HOW_TO, game.screen)
        draw(3)
        tapStage((vp.safeLeft + vp.safeRight) / 2f, vp.safeBottom - 40f)
        assertEquals(Screen.PLAY, game.screen)
    }

    @Test
    fun wholeLifecycleWithTouches() {
        open()
        startFlight()
        assertTrue(game.store.howToSeen)
        draw(5)
        assertTrue(view.keepScreenOn)
        val startX = game.sim!!.ship.x
        touch(MotionEvent.ACTION_DOWN, Triple(0, 900f, 700f))
        for (i in 1..20) {
            touch(MotionEvent.ACTION_MOVE, Triple(0, 900f + i * 20f, 700f))
            draw(1)
        }
        // A second finger fires a missile without disturbing the first.
        val vp = game.viewport!!
        val m = game.controls.missile
        val missile = Triple(1, m.x * vp.scale + vp.offsetX, m.y * vp.scale + vp.offsetY)
        val thumb = Triple(0, 1300f, 700f)
        val second = 1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT
        touch(MotionEvent.ACTION_POINTER_DOWN or second, thumb, missile)
        assertTrue(game.controls.dragging)
        touch(MotionEvent.ACTION_POINTER_UP or second, thumb, missile)
        assertTrue(game.controls.dragging)
        draw(2)

        controller.pause()
        assertEquals("leaving the app pauses", Screen.PAUSE, game.screen)
        assertFalse("held fingers are released", game.controls.dragging)
        // The finger that was down lifts only now; nothing may react to it.
        touch(MotionEvent.ACTION_UP, thumb)
        assertEquals(Screen.PAUSE, game.screen)
        controller.stop().start().resume()
        draw(4)
        assertEquals("coming back stays paused", Screen.PAUSE, game.screen)
        assertFalse(view.keepScreenOn)
        game.back()
        assertEquals(Screen.PLAY, game.screen)
        draw(3)
        assertTrue(game.sim!!.ship.x != startX || game.sim!!.ship.y > 0f)
        controller.windowFocusChanged(false)
        assertEquals("focus loss pauses", Screen.PAUSE, game.screen)
        shadowOf(Looper.getMainLooper()).idle()
        controller.pause().stop().destroy()
        // A late frame or event after teardown must be harmless.
        view.draw(canvas)
        touch(MotionEvent.ACTION_DOWN, Triple(0, 10f, 10f))
    }

    @Test
    fun windowChangesMidFlight() {
        open()
        startFlight()
        draw(5)
        val sim = game.sim
        size(0, 0)
        draw(2)
        touch(MotionEvent.ACTION_DOWN, Triple(0, 0f, 0f))
        touch(MotionEvent.ACTION_CANCEL, Triple(0, 0f, 0f))
        size(1200, 1080)
        draw(2)
        size(2400, 1080)
        draw(2)
        assertEquals("the flight survives every resize", sim, game.sim)
        assertEquals(sim!!.stageW, game.viewport!!.stageW, 0f)
        controller.pause().stop().destroy()
    }

    @Test
    fun keyboardOnly() {
        open()
        draw(2)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_ENTER)
        assertEquals(Screen.HOW_TO, game.screen)
        press(KeyEvent.KEYCODE_ENTER)
        assertEquals(Screen.PLAY, game.screen)
        draw(2)
        press(KeyEvent.KEYCODE_ESCAPE)
        assertEquals(Screen.PAUSE, game.screen)
        press(KeyEvent.KEYCODE_P)
        assertEquals(Screen.PLAY, game.screen)
        assertFalse("volume keys stay with the system", view.onKeyDown(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_UP)))
        controller.pause().stop().destroy()
    }

    @Test
    fun titleMusicIsRequestedAtStartup() {
        open()
        val audio = MainActivity::class.java.getDeclaredField("audio").apply { isAccessible = true }.get(controller.get())
        val music = AudioEngine::class.java.getDeclaredField("music").apply { isAccessible = true }.get(audio)
        val wanted = music.javaClass.getDeclaredField("wanted").apply { isAccessible = true }.get(music)
        assertEquals(Songs.title, wanted)
        controller.pause().stop().destroy()
    }

    @Test
    fun relaunchContinuesTheFlight() {
        open()
        startFlight()
        draw(3)
        controller.pause().stop().destroy()
        controller = Robolectric.buildActivity(MainActivity::class.java)
        open()
        draw(2)
        assertEquals(Screen.TITLE, game.screen)
        assertNotNull(game.store.checkpoint)
        game.continueFlight()
        assertEquals(Screen.PLAY, game.screen)
        assertEquals(View.VISIBLE, view.visibility)
        controller.pause().stop().destroy()
    }
}
