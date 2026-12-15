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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Settings must work with only a controller: A opens a category, and the first row there takes focus right away. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-land-xhdpi", sdk = [34])
@OptIn(ExperimentalTestApi::class)
class SettingsNavTest {
    @get:Rule val rule = createComposeRule()

    private fun press(k: Key) { rule.onRoot().performKeyInput { pressKey(k) }; rule.mainClock.advanceTimeBy(80); rule.waitForIdle() }

    @Test fun openCategoryThenChangeFirstSetting() {
        var changes = 0
        rule.setContent {
            EclipseTheme(mode = ThemeMode.DARK, reducedMotion = true) {
                SettingsScreen(EclipseSettings(), emptyList(), ScanState.Idle, { changes++ }, {}, {}, {}, {}, {})
            }
        }
        rule.mainClock.advanceTimeBy(300); rule.waitForIdle()
        press(Key.Enter)               // opens "Look & feel"
        rule.mainClock.advanceTimeBy(300); rule.waitForIdle()
        val before = changes
        press(Key.DirectionRight)      // first row is the Appearance pills: right changes it
        assertTrue("The first setting in a category did not respond to the D-pad (no focus after opening it)", changes > before)
    }

}
