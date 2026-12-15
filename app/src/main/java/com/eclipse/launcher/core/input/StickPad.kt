package com.eclipse.launcher.core.input

import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import kotlin.math.abs

/**
 * Turns the left stick (and a D-pad that reports as a hat) into D-pad presses, the same way on both screens.
 * Push past 50% to start; a direction only lets go below 35%, so a stick held near the edge doesn't flicker
 * between pressed and released. Holding repeats, getting faster the longer it's held.
 */
class StickPad(private val press: (Int) -> Unit) {
    private val handler = Handler(Looper.getMainLooper())
    private var dir = 0
    private var steps = 0
    private var fast = false
    private val repeat = object : Runnable {
        override fun run() {
            if (dir == 0) return
            press(dir); steps++
            handler.postDelayed(this, if (fast) 45L else maxOf(55L, 150L - steps * 12L))
        }
    }

    /** [x]/[y] from -1 to 1; [scroll] is the right stick's up/down, which scrolls fast. */
    fun update(x: Float, y: Float, scroll: Float = 0f) {
        val held = dir != 0 && !fast
        val on = 0.5f; val off = 0.35f
        val (next, nextFast) = when {
            abs(scroll) > on || (fast && dir != 0 && abs(scroll) > off) -> (if (scroll < 0) KeyEvent.KEYCODE_DPAD_UP else KeyEvent.KEYCODE_DPAD_DOWN) to true
            // Keep the current direction while it's still pushed past the release point
            held && dirStrength(dir, x, y) > off -> dir to false
            abs(x) < on && abs(y) < on -> 0 to false
            abs(x) >= abs(y) -> (if (x < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT) to false
            else -> (if (y < 0) KeyEvent.KEYCODE_DPAD_UP else KeyEvent.KEYCODE_DPAD_DOWN) to false
        }
        if (next != dir || nextFast != fast) {
            handler.removeCallbacks(repeat)
            dir = next; fast = nextFast; steps = 0
            if (dir != 0) { press(dir); handler.postDelayed(repeat, if (fast) 120L else 320L) }
        }
    }

    fun stop() { handler.removeCallbacks(repeat); dir = 0; fast = false }

    private fun dirStrength(d: Int, x: Float, y: Float) = when (d) {
        KeyEvent.KEYCODE_DPAD_LEFT -> -x; KeyEvent.KEYCODE_DPAD_RIGHT -> x
        KeyEvent.KEYCODE_DPAD_UP -> -y; KeyEvent.KEYCODE_DPAD_DOWN -> y
        else -> 0f
    }
}
