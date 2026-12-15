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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import com.eclipse.launcher.core.art.CoverArt
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.input.LocalUiActions
import com.eclipse.launcher.core.input.UiAction
import com.eclipse.launcher.feature.game.ArtPicker
import com.github.takahirom.roborazzi.captureRoboImage
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Config
import org.junit.Assert.assertEquals
import kotlinx.coroutines.flow.MutableSharedFlow

/** The artwork screen with only a controller: reach the pictures, preview one, use it, switch to Background. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-land-xhdpi", sdk = [34])
@OptIn(ExperimentalTestApi::class)
class ArtPickerNavTest {
    @get:Rule val rule = createComposeRule()
    private fun press(k: Key) { rule.onRoot().performKeyInput { pressKey(k) }; rule.mainClock.advanceTimeBy(120); rule.waitForIdle() }

    @Test fun pickWithController() {
        val actions = MutableSharedFlow<UiAction>(extraBufferCapacity = 8)
        val used = mutableListOf<Pair<CoverArt.Kind, String>>()
        val loaded = mutableListOf<CoverArt.Kind>()
        var picked = 0
        val g = GameEntity("content://g/x", "snes", "Super Metroid", "super metroid", "x.sfc", null, 1, "f", 1, 1)
        val picks = (1..6).map { CoverArt.Choice("file:///n/$it.png", "file:///n/full$it.png", "libretro") }
        rule.setContent {
            EclipseTheme(mode = ThemeMode.DARK, reducedMotion = true) {
                CompositionLocalProvider(LocalUiActions provides actions) {
                    ArtPicker(g, true, { picked++ }, { k -> loaded += k; Result.success(picks) }, { k, ch -> used += k to ch.full; Result.success(Unit) }, { _, _ -> Result.success(Unit) }, {})
                }
            }
        }
        rule.mainClock.advanceTimeBy(300); rule.waitForIdle()
        rule.onNodeWithText("NOW").assertIsDisplayed()
        press(Key.DirectionDown)                       // From device -> first picture
        rule.onNodeWithText("PREVIEW").assertIsDisplayed()
        press(Key.DirectionRight)
        press(Key.Enter)
        rule.mainClock.advanceTimeBy(300); rule.waitForIdle()
        assertEquals(listOf(CoverArt.Kind.COVER to "file:///n/full2.png"), used)
        rule.onNodeWithText("Cover saved.").assertIsDisplayed()
        rule.onNodeWithText("✓").assertIsDisplayed()
        actions.tryEmit(UiAction.PAGE_RIGHT)
        rule.mainClock.advanceTimeBy(300); rule.waitForIdle()
        assertEquals(listOf(CoverArt.Kind.COVER, CoverArt.Kind.HERO), loaded)
        press(Key.DirectionDown); press(Key.Enter)
        rule.mainClock.advanceTimeBy(300); rule.waitForIdle()
        assertEquals(CoverArt.Kind.HERO to "file:///n/full1.png", used.last())
    }
}
