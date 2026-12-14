package com.eclipse.launcher

import android.view.KeyEvent
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.display.HubController
import com.eclipse.launcher.core.library.SystemCatalog
import com.eclipse.launcher.feature.dashboard.SystemTile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Bottom-screen navigation: the grid, opening a system, the dock and Back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HubControllerTest {
    private fun key(h: HubController, code: Int) = h.key(KeyEvent(KeyEvent.ACTION_DOWN, code))
    private fun hub(n: Int = 6) = HubController().apply {
        systems = SystemCatalog.all.take(n).map { SystemTile(it, 3) }
        systemColumns = 4
        dock = listOf("Home" to {}, "Settings" to {})
        refreshFocus()
    }

    @Test fun movesAroundTheGridAndIntoTheDock() {
        val h = hub()
        key(h, KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals(1, h.state.value.systemIndex)
        key(h, KeyEvent.KEYCODE_DPAD_DOWN); assertEquals(5, h.state.value.systemIndex)
        key(h, KeyEvent.KEYCODE_DPAD_DOWN); assertEquals(HubController.Zone.DOCK, h.state.value.zone)
        key(h, KeyEvent.KEYCODE_DPAD_UP); assertEquals(HubController.Zone.GRID, h.state.value.zone)
        key(h, KeyEvent.KEYCODE_DPAD_LEFT); key(h, KeyEvent.KEYCODE_DPAD_LEFT); assertEquals(4, h.state.value.systemIndex)
    }

    @Test fun shorterLastRowLandsOnTheLastItem() {
        val h = hub()
        key(h, KeyEvent.KEYCODE_DPAD_RIGHT); key(h, KeyEvent.KEYCODE_DPAD_RIGHT); key(h, KeyEvent.KEYCODE_DPAD_RIGHT)
        key(h, KeyEvent.KEYCODE_DPAD_DOWN); assertEquals(5, h.state.value.systemIndex)
    }

    @Test fun aOpensASystemAndLaunchesAGameBGoesBack() {
        val h = hub()
        var launched: String? = null
        h.onLaunch = { launched = it.uri }
        key(h, KeyEvent.KEYCODE_BUTTON_A)
        assertEquals(SystemCatalog.all[0].id, h.state.value.systemId)
        h.games = listOf(GameEntity("u1", SystemCatalog.all[0].id, "One", "one", "one.bin", null, 1, "f", 1, 1))
        h.refreshFocus()
        assertTrue(h.focus.value is HubController.Focus.Game)
        key(h, KeyEvent.KEYCODE_BUTTON_A); assertEquals("u1", launched)
        assertTrue(key(h, KeyEvent.KEYCODE_BUTTON_B)); assertEquals(null, h.state.value.systemId)
        assertFalse(key(h, KeyEvent.KEYCODE_BUTTON_B))
    }
}
