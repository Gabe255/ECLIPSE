package com.eclipse.launcher

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.EclipseTheme
import com.eclipse.launcher.core.design.ThemeMode
import com.eclipse.launcher.core.library.SystemCatalog
import com.eclipse.launcher.core.settings.EclipseSettings
import com.eclipse.launcher.feature.dashboard.DashboardActions
import com.eclipse.launcher.feature.dashboard.DashboardState
import com.eclipse.launcher.feature.dashboard.Dashboards
import com.eclipse.launcher.feature.dashboard.SystemTile
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Every Home style, empty and full, driven with the D-pad and A: nothing may crash, and A must open something. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-land-xhdpi", sdk = [34])
@OptIn(ExperimentalTestApi::class)
class HomeRobustnessTest {
    @get:Rule val rule = createComposeRule()

    private fun game(t: String, sys: String, played: Long?) = GameEntity("content://g/$t", sys, t, t.lowercase(), "$t.bin", "USA", 1_000, "f", 1, 1, launchCount = 1, lastPlayedAt = played)

    private fun state(id: String, full: Boolean, rows: Int): DashboardState {
        val recent = if (full) (1..8).map { game("Game $it", "snes", it.toLong()) } else emptyList()
        val s = EclipseSettings(dashboard = id, homeRows = rows)
        return DashboardState(
            systems = if (full) SystemCatalog.all.take(14).map { SystemTile(it, 10) } else emptyList(),
            continuePlaying = recent.firstOrNull(), recentlyPlayed = recent, recentlyAdded = recent, favorites = recent.take(2),
            settings = s, hasSources = full, scanning = false,
        )
    }

    @Test fun everyHomeStyle() {
        var id by mutableStateOf(Dashboards.all.first().id)
        var full by mutableStateOf(false)
        var rows by mutableStateOf(1)
        var acted = 0
        val actions = object : DashboardActions {
            override fun openSystem(id: String) { acted++ }; override fun openGame(uri: String) { acted++ }; override fun launchGame(uri: String) { acted++ }
            override fun openSettings() { acted++ }; override fun openThemeStudio() { acted++ }; override fun addGameFolder() { acted++ }; override fun openSearch() { acted++ }
            override fun launchApp(packageName: String) { acted++ }
            override fun openLibrary() { acted++ }; override fun openPods() { acted++ }; override fun openStream() { acted++ }; override fun openEntertainment() { acted++ }
        }
        rule.setContent {
            EclipseTheme(mode = ThemeMode.DARK, reducedMotion = true) {
                androidx.compose.runtime.key(id, full, rows) { Dashboards.byId(id).Render(state(id, full, rows), actions) }
            }
        }
        val crashes = mutableListOf<String>(); val dead = mutableListOf<String>()
        for (d in Dashboards.all) for (f in listOf(false, true)) for (r in listOf(1, 2, 3)) {
            if (r > 1 && (d.id != "grid" || !f)) continue
            try {
                id = d.id; full = f; rows = r; acted = 0
                rule.mainClock.advanceTimeBy(500); rule.waitForIdle()
                for (k in listOf(Key.DirectionRight, Key.DirectionRight, Key.DirectionDown, Key.DirectionLeft, Key.DirectionUp, Key.DirectionRight)) {
                    rule.onRoot().performKeyInput { pressKey(k) }; rule.mainClock.advanceTimeBy(60)
                }
                rule.onRoot().performKeyInput { pressKey(Key.Enter) }
                rule.mainClock.advanceTimeBy(300); rule.waitForIdle()
                if (f && acted == 0) dead += "${d.id} rows=$r"
            } catch (t: Throwable) { crashes += "${d.id} full=$f rows=$r: ${t::class.simpleName}: ${t.message?.take(160)}" }
        }
        assertTrue("Crashes:\n" + crashes.joinToString("\n"), crashes.isEmpty())
        assertTrue("A did nothing on: $dead", dead.isEmpty())
    }
}
