package com.eclipse.launcher

import android.view.KeyEvent
import com.eclipse.launcher.core.input.StickPad
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StickPadTest {
    @Test fun noFlickerNearTheEdge() {
        val presses = mutableListOf<Int>()
        val pad = StickPad { presses += it }
        // A thumb resting around half-way, wobbling: one press, not a stream of them
        for (v in listOf(0.52f, 0.48f, 0.51f, 0.45f, 0.53f, 0.4f, 0.5f)) pad.update(v, 0.02f)
        assertEquals(listOf(KeyEvent.KEYCODE_DPAD_RIGHT), presses)
        // Let go, then push again: a second press
        pad.update(0.1f, 0f); pad.update(0.7f, 0f)
        assertEquals(2, presses.size)
        pad.stop()
    }

    @Test fun directionChangeIsImmediate() {
        val presses = mutableListOf<Int>()
        val pad = StickPad { presses += it }
        pad.update(0.9f, 0f); pad.update(0f, 0.9f)
        assertEquals(listOf(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN), presses)
        pad.stop()
    }

    @Test fun rightStickScrolls() {
        val presses = mutableListOf<Int>()
        val pad = StickPad { presses += it }
        pad.update(0f, 0f, -0.9f)
        assertEquals(listOf(KeyEvent.KEYCODE_DPAD_UP), presses)
        pad.stop()
    }
}
