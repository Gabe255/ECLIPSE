package com.eclipse.launcher

import android.view.KeyEvent
import com.eclipse.launcher.core.input.InputMap
import com.eclipse.launcher.core.input.UiAction
import org.junit.Assert.assertEquals
import org.junit.Test

class InputMapTest {
    @Test fun shouldersSwitchTabsBothWays() {
        assertEquals(UiAction.PAGE_LEFT, InputMap.action(KeyEvent.KEYCODE_BUTTON_L1))
        assertEquals(UiAction.PAGE_RIGHT, InputMap.action(KeyEvent.KEYCODE_BUTTON_R1))
    }

    @Test fun everyTabActionHasAButton() {
        val reachable = (0..KeyEvent.getMaxKeyCode()).mapNotNull { InputMap.action(it) }.toSet()
        for (a in listOf(UiAction.PAGE_LEFT, UiAction.PAGE_RIGHT, UiAction.OPTIONS, UiAction.MENU, UiAction.SWAP_SCREENS)) {
            assert(a in reachable) { "$a has no button" }
        }
    }
}
