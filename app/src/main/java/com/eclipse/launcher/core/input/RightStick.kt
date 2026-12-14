package com.eclipse.launcher.core.input

import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The right analog stick as a pointer. Pages that show a cursor (the Wii hand, the Windows mouse) set [captured]
 * while they are on screen; the activity then sends the stick here instead of using it for fast scrolling.
 */
object RightStick {
    /** -1..1 on each axis, dead zone already removed. */
    val vec = MutableStateFlow(Offset.Zero)
    @Volatile var captured = 0

    fun update(x: Float, y: Float) {
        fun dz(v: Float) = if (kotlin.math.abs(v) < 0.18f) 0f else v
        vec.value = Offset(dz(x), dz(y))
    }

    /** Reads the right stick from a joystick event: Z/RZ on most pads, RX/RY on some. */
    fun axes(ev: android.view.MotionEvent): Pair<Float, Float> {
        val z = ev.getAxisValue(android.view.MotionEvent.AXIS_Z); val rz = ev.getAxisValue(android.view.MotionEvent.AXIS_RZ)
        if (z != 0f || rz != 0f) return z to rz
        return ev.getAxisValue(android.view.MotionEvent.AXIS_RX) to ev.getAxisValue(android.view.MotionEvent.AXIS_RY)
    }
}
