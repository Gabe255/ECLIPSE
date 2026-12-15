package com.eclipse.launcher.core.input

import android.view.KeyEvent

/** What a button means inside ECLIPSE, independent of the physical controller. */
enum class UiAction { CONFIRM, BACK, MENU, OPTIONS, PAGE_LEFT, PAGE_RIGHT, SWAP_LAYOUT, SEARCH, SORT, FAVORITE, SWAP_SCREENS, PREV_SYSTEM, NEXT_SYSTEM }

/**
 * Central controller mapping. Compose already moves focus with the D-pad and confirms with
 * DPAD_CENTER/ENTER, so gamepad face buttons are translated to those keys here. The Controller Hub
 * will edit this table (remapping, Nintendo-style A/B swap) without touching any screen.
 */
object InputMap {
    var swapConfirmBack: Boolean = false

    /** Translates a gamepad key to the key Compose understands, or null to leave it alone. */
    fun translate(keyCode: Int): Int? = when (keyCode) {
        KeyEvent.KEYCODE_BUTTON_A -> if (swapConfirmBack) KeyEvent.KEYCODE_BACK else KeyEvent.KEYCODE_DPAD_CENTER
        KeyEvent.KEYCODE_BUTTON_B -> if (swapConfirmBack) KeyEvent.KEYCODE_DPAD_CENTER else KeyEvent.KEYCODE_BACK
        else -> null
    }

    fun action(keyCode: Int): UiAction? = when (keyCode) {
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MENU -> UiAction.MENU
        KeyEvent.KEYCODE_BUTTON_SELECT -> UiAction.SORT
        // Y item menu, X swap screens, LB / RB previous / next tab or filter (on Homes without tabs RB opens the
        // status panel), L3 changes rows, R3 searches.
        KeyEvent.KEYCODE_BUTTON_Y -> UiAction.OPTIONS
        KeyEvent.KEYCODE_BUTTON_X -> UiAction.SWAP_SCREENS
        KeyEvent.KEYCODE_BUTTON_L1 -> UiAction.PAGE_LEFT
        KeyEvent.KEYCODE_BUTTON_R1 -> UiAction.PAGE_RIGHT
        KeyEvent.KEYCODE_BUTTON_THUMBL -> UiAction.SWAP_LAYOUT
        KeyEvent.KEYCODE_BUTTON_THUMBR -> UiAction.SEARCH
        else -> null
    }
}

/** Shortcut buttons (L1/R1, X, R3…) delivered to whichever screen is showing. */
val LocalUiActions = androidx.compose.runtime.staticCompositionLocalOf<kotlinx.coroutines.flow.SharedFlow<UiAction>> {
    kotlinx.coroutines.flow.MutableSharedFlow()
}
