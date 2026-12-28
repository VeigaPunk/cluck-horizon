package com.ds4cc.cluckhorizon.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.os.Build
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import com.ds4cc.cluckhorizon.audio.AudioEngine
import kotlin.math.abs
import kotlin.math.roundToInt

/** Hosts [Game] in a vsync-paced view: every draw advances real time and schedules the next one. */
@SuppressLint("ViewConstructor")
class GameView(context: Context, audio: AudioEngine?, onExit: () -> Unit) : View(context) {
    val game = Game(context, resources.displayMetrics.density, audio, onExit = onExit)
    private var lastFrame = 0L

    var running = false
        set(value) {
            if (field == value) return
            field = value
            lastFrame = 0L
            if (value) postInvalidateOnAnimation() else game.pause()
        }

    private val cutout = IntArray(4)

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        contentDescription = context.applicationInfo.loadLabel(context.packageManager)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        relayout()
    }

    private fun relayout() = game.resize(width, height, cutout[0], cutout[1], cutout[2], cutout[3])

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        // Bars are hidden, so only the camera cutout and rounded waterfall edges matter.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val i = insets.getInsets(WindowInsets.Type.displayCutout())
            cutout[0] = i.left; cutout[1] = i.top; cutout[2] = i.right; cutout[3] = i.bottom
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val d = insets.displayCutout
            cutout[0] = d?.safeInsetLeft ?: 0
            cutout[1] = d?.safeInsetTop ?: 0
            cutout[2] = d?.safeInsetRight ?: 0
            cutout[3] = d?.safeInsetBottom ?: 0
        }
        if (width > 0) relayout()
        return super.onApplyWindowInsets(insets)
    }

    override fun onDraw(canvas: Canvas) {
        val now = System.nanoTime()
        val dt = if (lastFrame == 0L) 0f else steady((now - lastFrame) / 1e9f)
        lastFrame = now
        game.frame(canvas, dt)
        val playing = game.screen == Screen.PLAY
        if (keepScreenOn != playing) keepScreenOn = playing
        if (running) postInvalidateOnAnimation()
    }

    /** Snaps near-multiples of the step to the exact value (no judder) and drops long stalls. */
    private fun steady(raw: Float): Float {
        val dt = raw.coerceIn(0f, 0.1f)
        val steps = (dt * 120f).roundToInt()
        val snapped = steps / 120f
        return if (steps > 0 && abs(snapped - dt) < 0.0012f) snapped else dt
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) requestUnbufferedDispatch(event)
        game.touch(event)
        return true
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean =
        game.key(keyCode, true, event.repeatCount > 0) || super.onKeyDown(keyCode, event)

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        game.key(keyCode, false) || super.onKeyUp(keyCode, event)

    override fun onGenericMotionEvent(event: MotionEvent): Boolean =
        game.motion(event) || super.onGenericMotionEvent(event)

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) game.pause()
    }
}
