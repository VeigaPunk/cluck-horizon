package com.ds4cc.cluckhorizon.ui

import com.ds4cc.cluckhorizon.render.Viewport
import com.ds4cc.cluckhorizon.sim.GameSim
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** A round on-screen button in stage units. */
class RoundButton {
    var x = 0f
    var y = 0f
    var r = 0f
    var pointer = Controls.NONE
    val held get() = pointer != Controls.NONE

    fun contains(px: Float, py: Float, slack: Float) = hypot(px - x, py - y) <= r + slack
}

/**
 * In-flight touch input. Each finger is tracked by pointer id and owns exactly one role from the
 * moment it lands until it lifts, so fingers never steal from each other.
 */
class Controls {
    val missile = RoundButton()
    val fire = RoundButton()
    val pause = RoundButton()

    var stickMode = false
        private set
    private var leftHanded = false
    private var slack = 8f
    private var middle = 0f

    // Drag mode.
    private var dragPointer = NONE
    private var lastX = 0f
    private var lastY = 0f

    // Floating stick.
    var stickPointer = NONE
        private set
    var stickX = 0f
        private set
    var stickY = 0f
        private set
    var knobX = 0f
        private set
    var knobY = 0f
        private set
    var stickR = 60f
        private set

    val dragging get() = dragPointer != NONE

    private var missileQueued = false
    private var pauseQueued = false

    fun layout(vp: Viewport, settings: Settings) {
        stickMode = settings.stick
        leftHanded = settings.leftHanded
        slack = vp.dp(8f)
        middle = vp.centreX
        stickR = max(56f, vp.dp(46f))
        pause.r = max(25f, vp.dp(25f))
        pause.x = vp.safeRight - pause.r - 14f
        pause.y = vp.safeTop + pause.r + 10f
        val side = if (leftHanded) 1f else -1f
        val edge = if (leftHanded) vp.safeLeft else vp.safeRight
        val big = max(42f, vp.dp(37f))
        if (stickMode) {
            fire.r = max(48f, vp.dp(42f))
            fire.x = edge + side * (fire.r + 20f)
            fire.y = vp.safeBottom - fire.r - 18f
            missile.r = max(38f, vp.dp(33f))
            missile.x = fire.x + side * (fire.r * 0.55f + missile.r + 18f)
            missile.y = fire.y - fire.r - missile.r * 0.62f
        } else {
            fire.r = 0f
            missile.r = big
            missile.x = edge + side * (big + 18f)
            missile.y = vp.safeBottom - big - 16f
        }
    }

    fun down(id: Int, x: Float, y: Float, sim: GameSim) {
        when {
            pause.contains(x, y, slack) -> pause.pointer = id
            missile.contains(x, y, slack) -> {
                missile.pointer = id
                missileQueued = true
            }
            stickMode && fire.contains(x, y, slack) -> fire.pointer = id
            stickMode -> if (stickPointer == NONE && (x < middle) != leftHanded) {
                stickPointer = id
                stickX = x
                stickY = y
                knobX = x
                knobY = y
            }
            dragPointer == NONE -> beginDrag(id, x, y, sim)
        }
    }

    private fun beginDrag(id: Int, x: Float, y: Float, sim: GameSim) {
        dragPointer = id
        lastX = x
        lastY = y
        sim.dragBegin()
    }

    fun move(id: Int, x: Float, y: Float, sim: GameSim) {
        when (id) {
            missile.pointer, fire.pointer, pause.pointer -> Unit
            dragPointer -> {
                sim.dragBy(x - lastX, y - lastY)
                lastX = x
                lastY = y
            }
            stickPointer -> {
                val dx = x - stickX
                val dy = y - stickY
                val d = hypot(dx, dy)
                val k = if (d > stickR) stickR / d else 1f
                knobX = stickX + dx * k
                knobY = stickY + dy * k
            }
            // A spare finger takes over once the steering finger is gone.
            else -> if (!stickMode && dragPointer == NONE) beginDrag(id, x, y, sim)
        }
    }

    fun up(id: Int, x: Float, y: Float, sim: GameSim) {
        if (id == missile.pointer) missile.pointer = NONE
        if (id == fire.pointer) fire.pointer = NONE
        if (id == pause.pointer) {
            pause.pointer = NONE
            if (pause.contains(x, y, slack * 2f)) pauseQueued = true
        }
        if (id == stickPointer) stickPointer = NONE
        if (id == dragPointer) {
            dragPointer = NONE
            sim.dragEnd()
        }
    }

    fun releaseAll(sim: GameSim?) {
        missile.pointer = NONE
        fire.pointer = NONE
        pause.pointer = NONE
        stickPointer = NONE
        dragPointer = NONE
        missileQueued = false
        pauseQueued = false
        sim?.releaseControls()
    }

    fun takeMissile() = missileQueued.also { missileQueued = false }
    fun takePause() = pauseQueued.also { pauseQueued = false }

    /** Stick deflection with a small dead zone, -1..1. */
    val axisX get() = axis(knobX - stickX)
    val axisY get() = axis(knobY - stickY)

    private fun axis(d: Float): Float {
        if (stickPointer == NONE) return 0f
        val v = d / stickR
        if (v > -0.12f && v < 0.12f) return 0f
        return min(1f, max(-1f, v * 1.15f))
    }

    companion object {
        const val NONE = -1
    }
}
