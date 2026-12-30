import android.content.Context
import android.graphics.Canvas
import android.view.MotionEvent
import com.ds4cc.cluckhorizon.audio.AudioEngine
import com.ds4cc.cluckhorizon.ui.Game
import com.ds4cc.cluckhorizon.ui.Screen
import kotlin.math.abs
import kotlin.math.roundToInt
import web.WebGame
import web.density
import web.keepScreenOn
import web.play

/** The iPhone's GameView.kt and MainActivity.kt. */
private class CluckHorizon : WebGame {
    private val game = Game(Context(), density, AudioEngine())
    private var last = 0L
    private var awake: Boolean? = null

    override fun resize(width: Int, height: Int, left: Int, top: Int, right: Int, bottom: Int) = game.resize(width, height, left, top, right, bottom)

    override fun frame(canvas: Canvas, nanos: Long) {
        val dt = if (last == 0L) 0f else steady((nanos - last) / 1e9f)
        last = nanos
        game.frame(canvas, dt)
        val playing = game.screen == Screen.PLAY
        if (awake != playing) { awake = playing; keepScreenOn(playing) }
    }

    /** Snaps near-multiples of the step to the exact value (no judder) and drops long stalls. */
    private fun steady(raw: Float): Float {
        val dt = raw.coerceIn(0f, 0.1f)
        val steps = (dt * 120f).roundToInt()
        val snapped = steps / 120f
        return if (steps > 0 && abs(snapped - dt) < 0.0012f) snapped else dt
    }

    private fun touch(action: Int, id: Int, x: Float, y: Float) { game.touch(MotionEvent(action, id, x, y)) }
    override fun down(id: Int, x: Float, y: Float) = touch(MotionEvent.ACTION_DOWN, id, x, y)
    override fun move(id: Int, x: Float, y: Float) = touch(MotionEvent.ACTION_MOVE, id, x, y)
    override fun up(id: Int, x: Float, y: Float) = touch(MotionEvent.ACTION_UP, id, x, y)
    override fun cancel() = touch(MotionEvent.ACTION_CANCEL, 0, 0f, 0f)
    override fun key(code: Int, pressed: Boolean, repeat: Boolean) = game.key(code, pressed, repeat)
    override fun axes(x: Float, y: Float, hatX: Float, hatY: Float) {
        game.motion(MotionEvent(MotionEvent.ACTION_MOVE, axes = floatArrayOf(x, y, hatX, hatY)))
    }
    override fun pause() = game.pause()
    override fun resume() { last = 0L }
}

fun main() = play { CluckHorizon() }
