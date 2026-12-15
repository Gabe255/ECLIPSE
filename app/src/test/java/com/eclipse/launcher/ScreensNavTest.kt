package com.eclipse.launcher

import androidx.compose.ui.input.key.Key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.eclipse.launcher.core.design.EclipseTheme
import com.eclipse.launcher.core.design.ThemeMode
import com.eclipse.launcher.core.library.ScanState
import com.eclipse.launcher.core.settings.EclipseSettings
import com.eclipse.launcher.feature.settings.SettingsScreen
import org.junit.Assert.assertTrue
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.isFocused
import com.eclipse.launcher.core.apps.AppEntry
import com.eclipse.launcher.core.apps.MediaApp
import com.eclipse.launcher.core.apps.MediaKind
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.MenuOption
import com.eclipse.launcher.core.design.OptionsMenu
import com.eclipse.launcher.core.library.SystemCatalog
import com.eclipse.launcher.feature.dashboard.SystemTile
import com.eclipse.launcher.feature.entertainment.EntertainmentScreen
import com.eclipse.launcher.feature.game.GameDetailScreen
import com.eclipse.launcher.feature.library.LibraryScreen
import com.eclipse.launcher.feature.library.LibrarySection
import com.eclipse.launcher.feature.pods.PodsScreen
import com.eclipse.launcher.feature.start.StartMenu
import com.eclipse.launcher.feature.start.StartMenuActions
import org.junit.Assert.assertTrue
import com.github.takahirom.roborazzi.captureRoboImage
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Every main screen, controller only: something must be selected when it opens, and the D-pad must move it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-land-xhdpi", sdk = [34])
@OptIn(ExperimentalTestApi::class)
class ScreensNavTest {
    @get:Rule val rule = createComposeRule()
    private fun game(t: String, sys: String, n: Long) = GameEntity("content://g/$t", sys, t, t.lowercase(), "$t.bin", "USA", 1, "f", n, 1, launchCount = 1, lastPlayedAt = n, playSeconds = 600 * n)
    private val games = (1..12).map { game("Game $it", if (it % 2 == 0) "snes" else "psx", it.toLong()) }
    private val apps = (1..6).map { AppEntry("pkg.$it", "App $it") }

    private fun focusedBounds() = rule.onAllNodes(isFocused()).fetchSemanticsNodes().firstOrNull()?.boundsInRoot

    private fun check(name: String, problems: MutableList<String>, content: @Composable () -> Unit) {
        var show by androidx.compose.runtime.mutableStateOf(false)
        try {
            rule.setContent { EclipseTheme(mode = ThemeMode.DARK, reducedMotion = true) { content() } }
            rule.mainClock.advanceTimeBy(800); rule.waitForIdle()
            val start = focusedBounds()
            if (start == null) { rule.onRoot().captureRoboImage("build/shots/nav_" + name.replace(" ", "_") + ".png"); problems += "$name: nothing selected when it opens"; return }
            var moved = false
            for (k in listOf(Key.DirectionDown, Key.DirectionRight, Key.DirectionUp, Key.DirectionLeft)) {
                rule.onRoot().performKeyInput { pressKey(k) }; rule.mainClock.advanceTimeBy(150); rule.waitForIdle()
                val now = focusedBounds()
                if (now == null) { problems += "$name: selection disappeared after $k"; return }
                if (now != start) moved = true
            }
            if (!moved) problems += "$name: D-pad never moved the selection"
        } catch (t: Throwable) { problems += "$name: crashed: ${t::class.simpleName}: ${t.message?.take(160)}" }
    }

    private fun one(name: String, content: @Composable () -> Unit) {
        val problems = mutableListOf<String>(); check(name, problems, content)
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    private val tiles get() = SystemCatalog.all.take(8).map { SystemTile(it, 5) }

    @Test fun library() = one("Library") { LibraryScreen(LibrarySection.GAMES, games, tiles, apps, apps, {}, {}, {}, {}) }
    @Test fun librarySystems() = one("Library systems") { LibraryScreen(LibrarySection.SYSTEMS, games, tiles, apps, apps, {}, {}, {}, {}) }
    @Test fun gameDetail() = one("Game details") { GameDetailScreen(games[0], SystemCatalog.byId("psx")!!, emptyList(), emptyList(), {}, {}, {}, {}) }
    @Test fun pods() = one("Pods") { PodsScreen(games, {}, {}, {}) }
    @Test fun startMenu() = one("Start menu") { StartMenu(com.eclipse.launcher.core.settings.EclipseSettings(), StartMenuActions({}, {}, {}, {}, {}, {}), {}) }
    @Test fun entertainment() = one("Entertainment") { EntertainmentScreen(apps.mapIndexed { i, a -> MediaApp(a, MediaKind.entries[i % 4]) }, {}, {}) }
    @Test fun optionsMenu() = one("Options menu") { OptionsMenu("Game", listOf(MenuOption("Play") {}, MenuOption("Favorite") {}, MenuOption("Hide") {}), {}) }
    @Test fun setup() = one("First setup") { com.eclipse.launcher.feature.setup.SetupScreen(emptyList(), com.eclipse.launcher.core.library.ScanState.Idle, null, emptyList(), false, {}, {}, {}, {}) }
}
