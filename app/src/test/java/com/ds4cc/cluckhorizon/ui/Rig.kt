package com.ds4cc.cluckhorizon.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import com.ds4cc.cluckhorizon.saveShot
import com.ds4cc.cluckhorizon.sim.Autopilot
import com.ds4cc.cluckhorizon.sim.Checkpoint
import com.ds4cc.cluckhorizon.sim.GameSim
import org.robolectric.RuntimeEnvironment

/** A window to test in: pixel size, density, and the camera cutout on the left. */
class Device(val label: String, val w: Int, val h: Int, val density: Float, val cutout: Int = 0) {
    companion object {
        val phone = Device("phone", 2400, 1080, 2.625f, cutout = 110)
        val hd = Device("hd", 1920, 1080, 2.625f)
        val tablet = Device("tablet", 2000, 1200, 1.5f)
        val small = Device("small", 1280, 720, 2f)
        val fold = Device("fold", 2208, 1840, 2.4f)
        val all = listOf(phone, hd, tablet)
    }
}

/** Drives the real [Game] the way the view does: frames, touches and keys. */
class Rig(val device: Device, seed: Long = 5, prepare: Store.() -> Unit = {}) {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val bitmap = Bitmap.createBitmap(device.w, device.h, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(bitmap)
    var exits = 0
    val game: Game

    init {
        context.getSharedPreferences(Store.FILE, Context.MODE_PRIVATE).edit().clear().commit()
        Store(context).apply { markHowToSeen(); prepare() }
        game = Game(context, device.density, null, { seed }) { exits++ }
        game.resize(device.w, device.h, left = device.cutout)
    }

    val sim: GameSim get() = game.sim!!
    val store get() = game.store

    fun frames(n: Int, dt: Float = 1f / 60f) = repeat(n) { game.frame(canvas, dt) }

    // Frames nobody looks at go to a one-pixel canvas, where every draw call is rejected cheaply.
    private val blind = Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888))

    /** Plays through the real frame loop; the pilot steers with key presses. */
    fun play(seconds: Float, pilot: Boolean = true, until: (GameSim) -> Boolean = { false }) {
        val bot = Autopilot(sim)
        repeat((seconds * 60).toInt()) {
            if (game.screen != Screen.PLAY || until(sim)) return
            if (pilot) {
                bot.drive(1f / 60f)
                game.key(KeyEvent.KEYCODE_DPAD_LEFT, bot.ax < 0f)
                game.key(KeyEvent.KEYCODE_DPAD_RIGHT, bot.ax > 0f)
                game.key(KeyEvent.KEYCODE_DPAD_UP, bot.ay < 0f)
                game.key(KeyEvent.KEYCODE_DPAD_DOWN, bot.ay > 0f)
            }
            game.frame(blind, 1f / 60f)
        }
    }

    fun flyTo(sector: Int, wave: Int, weapon: Int = 2, lives: Int = 4, missiles: Int = 3, score: Int = 12840) {
        store.unlock(sector)
        store.saveCheckpoint(Checkpoint(sector, wave, score, lives, missiles, weapon, 180, 60, 1, 900, 300))
        game.continueFlight()
    }

    fun shot(name: String): Bitmap {
        game.frame(canvas, 0f)
        saveShot("${device.label}-$name", bitmap)
        return bitmap
    }

    // ---- touch, in stage units ----

    private val down = LinkedHashMap<Int, FloatArray>()

    fun press(id: Int, x: Float, y: Float) {
        val vp = game.viewport!!
        down[id] = floatArrayOf(x * vp.scale + vp.offsetX, y * vp.scale + vp.offsetY)
        val index = down.keys.indexOf(id)
        send(if (down.size == 1) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_POINTER_DOWN or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT))
    }

    fun drag(id: Int, x: Float, y: Float) {
        val vp = game.viewport!!
        down[id] = floatArrayOf(x * vp.scale + vp.offsetX, y * vp.scale + vp.offsetY)
        send(MotionEvent.ACTION_MOVE)
    }

    fun lift(id: Int) {
        val index = down.keys.indexOf(id)
        send(if (down.size == 1) MotionEvent.ACTION_UP else MotionEvent.ACTION_POINTER_UP or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT))
        down.remove(id)
    }

    fun tap(x: Float, y: Float) {
        press(0, x, y)
        lift(0)
    }

    private fun send(action: Int) {
        val now = SystemClock.uptimeMillis()
        val props = down.keys.map { MotionEvent.PointerProperties().apply { id = it; toolType = MotionEvent.TOOL_TYPE_FINGER } }.toTypedArray()
        val coords = down.values.map { MotionEvent.PointerCoords().apply { x = it[0]; y = it[1]; pressure = 1f; size = 1f } }.toTypedArray()
        val e = MotionEvent.obtain(now, now, action, props.size, props, coords, 0, 0, 1f, 1f, 0, 0, 0x1002, 0)
        game.touch(e)
        e.recycle()
    }
}
