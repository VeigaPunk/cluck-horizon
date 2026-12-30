package com.ds4cc.cluckhorizon.ui

import android.graphics.Canvas
import com.ds4cc.cluckhorizon.render.Backdrop
import com.ds4cc.cluckhorizon.sim.GameSim
import kotlin.math.abs

/** What a screen may ask of the game around it. */
interface Host {
    val store: Store
    val sim: GameSim?

    fun go(screen: Screen)
    fun startSector(sector: Int)
    fun continueFlight()
    fun retryFromCheckpoint()
    fun restartSector()
    fun nextSector()
    fun resumePlay()
    fun quitToTitle()
    fun applySettings(settings: Settings)
    fun exitApp()
    fun tick()
}

enum class Screen { TITLE, SECTORS, SETTINGS, HOW_TO, PLAY, PAUSE, CLEAR, GAME_OVER, VICTORY }

/** Base for every non-flight screen: owns widgets, touch and pad focus. */
abstract class Menu(protected val host: Host, protected val kit: Kit) {
    protected val vp get() = kit.vp
    protected val widgets = ArrayList<Widget>()

    /** Overlays draw over the frozen playfield; full screens bring their own backdrop. */
    open val overlay = false

    /** Input is ignored for this long after the screen opens. */
    protected open val settleTime = 0f

    /** Seconds since the screen opened. */
    protected var t = 0f
    private var focus = -1
    private var held = -1
    private var heldPointer = -1
    private var inside = false

    open fun update(dt: Float) {
        t += dt
    }

    /** Draws everything beneath the widgets. */
    abstract fun paint(c: Canvas, backdrop: Backdrop)

    open fun back() = Unit

    /** Tapping empty space; used to skip count-ups. */
    protected open fun tapElsewhere() = Unit

    fun draw(c: Canvas, backdrop: Backdrop) {
        paint(c, backdrop)
        for (i in widgets.indices) widgets[i].draw(c, kit, i == focus, i == held && inside)
    }

    fun touchDown(id: Int, x: Float, y: Float) {
        if (heldPointer != -1 || t < settleTime) return
        focus = -1
        held = widgets.indexOfFirst { it.enabled && it.r.contains(x, y) }
        heldPointer = id
        inside = held >= 0
        if (held >= 0) widgets[held].dragTo(x)
    }

    fun touchMove(id: Int, x: Float, y: Float) {
        if (id != heldPointer || held < 0) return
        val r = widgets[held].r
        val slack = vp.dp(16f)
        inside = x > r.left - slack && x < r.right + slack && y > r.top - slack && y < r.bottom + slack
        widgets[held].dragTo(x)
    }

    fun touchUp(id: Int) {
        if (id != heldPointer) return
        val w = held
        val hit = inside
        cancelTouch()
        if (w >= 0 && hit) {
            host.tick()
            widgets[w].tap()
        } else if (w < 0) tapElsewhere()
    }

    fun cancelTouch() {
        held = -1
        heldPointer = -1
        inside = false
    }

    fun pad(action: PadInput.Action) {
        if (t < settleTime) return
        when (action) {
            PadInput.Action.CONFIRM -> {
                if (focus < 0) focus = firstFocus() else {
                    host.tick()
                    widgets.getOrNull(focus)?.tap()
                }
            }
            PadInput.Action.LEFT, PadInput.Action.RIGHT, PadInput.Action.UP, PadInput.Action.DOWN -> steer(action)
            PadInput.Action.BACK, PadInput.Action.PAUSE -> back()
            else -> Unit
        }
    }

    private fun firstFocus() = widgets.indexOfFirst { it.enabled }

    protected fun resetFocus() {
        focus = -1
    }

    private fun steer(a: PadInput.Action) {
        val from = widgets.getOrNull(focus)
        if (from == null) {
            focus = firstFocus()
            return
        }
        val horizontal = a == PadInput.Action.LEFT || a == PadInput.Action.RIGHT
        val sign = if (a == PadInput.Action.LEFT || a == PadInput.Action.UP) -1 else 1
        if (horizontal && from.nudge(sign)) return
        var best = Float.MAX_VALUE
        var pick = focus
        for (i in widgets.indices) {
            val w = widgets[i]
            if (i == focus || !w.enabled) continue
            val dx = w.r.centerX() - from.r.centerX()
            val dy = w.r.centerY() - from.r.centerY()
            val along = (if (horizontal) dx else dy) * sign
            val across = abs(if (horizontal) dy else dx)
            if (along < 8f) continue
            val cost = along + across * 2.2f
            if (cost < best) {
                best = cost
                pick = i
            }
        }
        focus = pick
    }

    /** For gamepad users the main action starts focused. */
    fun focusFirst() {
        focus = firstFocus()
    }
}
