package com.eclipse.launcher

import androidx.compose.runtime.CompositionLocalProvider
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
import com.eclipse.launcher.feature.system.ConsolePage
import com.eclipse.launcher.feature.system.ConsolePart
import com.eclipse.launcher.feature.system.ConsoleSkin
import com.eclipse.launcher.feature.system.LocalConsolePart
import com.eclipse.launcher.feature.system.SkinProps
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Opens every system's console menu with no games, one game and many games, on the top and bottom screen,
 * and drives it with the D-pad. Catches crashes (empty lists, out-of-range indexes) and menus that ignore the controller.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-land-xhdpi", sdk = [34])
@OptIn(ExperimentalTestApi::class)
class ConsoleRobustnessTest {
    @get:Rule val rule = createComposeRule()

    private fun games(sys: String, n: Int) = (0 until n).map {
        GameEntity("content://g/$sys/$it", sys, "Game $it", "game $it", "Game $it.bin", "USA", 1_000, "f", 1, 1,
            lastPlayedAt = if (it % 3 == 0) 1_000L + it else null, launchCount = it % 3, playSeconds = it * 400L, releaseYear = 1990 + it % 30, genre = "Action")
    }

    private val sizes = listOf(0, 1, 40)
    private val presses = listOf(Key.DirectionRight, Key.DirectionRight, Key.DirectionDown, Key.DirectionRight, Key.DirectionDown, Key.DirectionDown,
        Key.DirectionLeft, Key.DirectionUp, Key.DirectionUp, Key.DirectionUp, Key.DirectionDown, Key.DirectionRight, Key.DirectionLeft, Key.DirectionLeft)

    private fun ids() = SystemCatalog.all.map { it.id }.filter { ConsoleSkin.forSystem(it) != null }

    private fun run(part: ConsolePart) {
        var sys by mutableStateOf(ids().first())
        var n by mutableStateOf(0)
        var filter by mutableStateOf(0)
        val focused = mutableSetOf<String>()
        rule.setContent {
            EclipseTheme(mode = ThemeMode.DARK, reducedMotion = true) {
                CompositionLocalProvider(LocalConsolePart provides part) {
                    val s = SystemCatalog.byId(sys)!!
                    val list = games(sys, n)
                    androidx.compose.runtime.key(sys, n) {
                        ConsolePage(ConsoleSkin.forSystem(sys)!!, SkinProps(list, s, null, { focused += "$sys:${it.uri}" }, {},
                            listOf("All", "Favorites", "Recent"), filter, { filter = it }, {}, {}, "A-Z", active = true))
                    }
                }
            }
        }
        val failures = mutableListOf<String>()
        val deaf = mutableListOf<String>()
        for (id in ids()) for (size in sizes) {
            try {
                sys = id; n = size; filter = 0
                rule.mainClock.advanceTimeBy(300); rule.waitForIdle()
                if (part == ConsolePart.TOP) {
                    for (k in presses) { rule.onRoot().performKeyInput { pressKey(k) }; rule.mainClock.advanceTimeBy(40) }
                    rule.waitForIdle()
                    if (size == 40 && focused.count { it.startsWith("$id:") } < 2) deaf += id
                }
            } catch (t: Throwable) {
                failures += "$id with $size games: ${t::class.simpleName}: ${t.message?.take(160)}"
            }
        }
        assertTrue("Crashes:\n" + failures.joinToString("\n"), failures.isEmpty())
        assertTrue("Menus that never moved with the D-pad: $deaf", deaf.isEmpty())
    }

    @Test fun topScreen() = run(ConsolePart.TOP)
    @Test fun bottomScreen() = run(ConsolePart.BOTTOM)
}
