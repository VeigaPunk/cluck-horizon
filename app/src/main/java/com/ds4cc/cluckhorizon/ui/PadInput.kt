package com.ds4cc.cluckhorizon.ui

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import kotlin.math.abs

/** Keyboard and gamepad state, plus their translation into menu actions. */
class PadInput {
    enum class Action { UP, DOWN, LEFT, RIGHT, CONFIRM, BACK, PAUSE, MISSILE, NONE }

    private var left = false
    private var right = false
    private var up = false
    private var down = false
    private var stickX = 0f
    private var stickY = 0f
    private var menuHeld = Action.NONE
    private var fireKeys = 0

    val fire get() = fireKeys != 0
    val axisX get() = if (left != right) (if (right) 1f else -1f) else stickX
    val axisY get() = if (up != down) (if (down) 1f else -1f) else stickY

    fun handles(code: Int) = action(code) != Action.NONE || fireBit(code) != 0

    /** Records the key and returns what it means to a menu or to the flight. */
    fun key(code: Int, pressed: Boolean): Action {
        when (code) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> left = pressed
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> right = pressed
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> up = pressed
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> down = pressed
        }
        val bit = fireBit(code)
        if (bit != 0) fireKeys = if (pressed) fireKeys or bit else fireKeys and bit.inv()
        return if (pressed) action(code) else Action.NONE
    }

    private fun fireBit(code: Int) = when (code) {
        KeyEvent.KEYCODE_SPACE -> 1
        KeyEvent.KEYCODE_Z -> 2
        KeyEvent.KEYCODE_BUTTON_A -> 4
        KeyEvent.KEYCODE_BUTTON_R1 -> 8
        else -> 0
    }

    private fun action(code: Int) = when (code) {
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> Action.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> Action.RIGHT
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> Action.UP
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> Action.DOWN
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_Z -> Action.CONFIRM
        KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT,
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X -> Action.MISSILE
        KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_P, KeyEvent.KEYCODE_BUTTON_START -> Action.PAUSE
        else -> Action.NONE
    }

    fun isStick(e: MotionEvent) =
        e.isFromSource(InputDevice.SOURCE_CLASS_JOYSTICK) && e.actionMasked == MotionEvent.ACTION_MOVE

    /** Reads the sticks; returns a menu step when the stick has just been pushed. */
    fun motion(e: MotionEvent): Action {
        stickX = strongest(e.getAxisValue(MotionEvent.AXIS_X), e.getAxisValue(MotionEvent.AXIS_HAT_X))
        stickY = strongest(e.getAxisValue(MotionEvent.AXIS_Y), e.getAxisValue(MotionEvent.AXIS_HAT_Y))
        val now = when {
            stickX > 0.6f -> Action.RIGHT
            stickX < -0.6f -> Action.LEFT
            stickY > 0.6f -> Action.DOWN
            stickY < -0.6f -> Action.UP
            else -> Action.NONE
        }
        val step = if (now != menuHeld) now else Action.NONE
        menuHeld = now
        return step
    }

    private fun strongest(a: Float, b: Float): Float {
        val v = if (abs(a) > abs(b)) a else b
        return if (abs(v) < 0.18f) 0f else v.coerceIn(-1f, 1f)
    }

    fun releaseAll() {
        left = false; right = false; up = false; down = false
        stickX = 0f; stickY = 0f
        fireKeys = 0
        menuHeld = Action.NONE
    }
}
