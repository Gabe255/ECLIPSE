package com.eclipse.launcher

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.Accent
import com.eclipse.launcher.core.design.EclipseTheme
import com.eclipse.launcher.core.design.ThemeMode
import com.eclipse.launcher.core.library.SystemCatalog
import com.eclipse.launcher.core.settings.EclipseSettings
import com.eclipse.launcher.feature.dashboard.DashboardActions
import com.eclipse.launcher.feature.dashboard.DashboardState
import com.eclipse.launcher.feature.dashboard.Dashboards
import com.eclipse.launcher.feature.dashboard.SystemTile
import com.eclipse.launcher.feature.game.GameDetailScreen
import com.eclipse.launcher.feature.settings.ThemeStudioScreen
import com.eclipse.launcher.feature.system.SystemScreen
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders key screens at a handheld landscape size (Odin-class 16:9) to PNGs for review. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-land-xhdpi", sdk = [34])
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val noop = object : DashboardActions {
        override fun openSystem(id: String) {}; override fun openGame(uri: String) {}; override fun launchGame(uri: String) {}
        override fun openSettings() {}; override fun openThemeStudio() {}; override fun addGameFolder() {}; override fun openSearch() {}
        override fun launchApp(packageName: String) {}
    }

    private fun game(t: String, sys: String, played: Long? = null) = GameEntity("content://g/$t", sys, t, t.lowercase(), "$t (USA).bin", "USA", 50_000_000, "f", 1, 1, launchCount = if (played != null) 2 else 0, lastPlayedAt = played)

    private fun state(settings: EclipseSettings, empty: Boolean = false): DashboardState {
        val ids = listOf("psx", "ps2", "psp", "gba", "snes", "n64", "nds", "dreamcast", "genesis")
        val recent = listOf(game("Spyro the Dragon", "psx", 5), game("Metroid Fusion", "gba", 4), game("Okami", "ps2", 3))
        return DashboardState(
            systems = if (empty) emptyList() else ids.mapIndexed { i, id -> SystemTile(SystemCatalog.byId(id)!!, 12 + i * 7) },
            continuePlaying = recent.first(), recentlyPlayed = recent, recentlyAdded = recent, favorites = emptyList(),
            settings = settings, hasSources = !empty, scanning = false,
        )
    }

    private fun shot(name: String, mode: ThemeMode = ThemeMode.DARK, accent: Accent = Accent.NEBULA, content: @Composable () -> Unit) {
        rule.setContent { EclipseTheme(mode = mode, accent = accent.color, reducedMotion = true) { content() } }
        rule.onRoot().captureRoboImage("build/shots/$name.png")
    }

    @Test fun homeOriginalDark() { val s = EclipseSettings(); shot("home_original_dark") { Dashboards.byId("eclipse").Render(state(s), noop) } }
    @Test fun homeOriginalLight() { val s = EclipseSettings(themeMode = ThemeMode.LIGHT); shot("home_original_light", ThemeMode.LIGHT, Accent.AURORA) { Dashboards.byId("eclipse").Render(state(s), noop) } }
    @Test fun homeGrid() { shot("home_grid") { Dashboards.byId("grid").Render(state(EclipseSettings(dashboard = "grid")), noop) } }
    @Test fun homePocket() { val s = EclipseSettings(dashboard = "pocket"); shot("home_pocket_dark") { Dashboards.byId("pocket").Render(state(s), noop) } }
    @Test fun homePocketLight() { val s = EclipseSettings(dashboard = "pocket"); shot("home_pocket_light", ThemeMode.LIGHT) { Dashboards.byId("pocket").Render(state(s), noop) } }
    @Test fun homeCinema() { shot("home_cinema") { Dashboards.byId("cinema").Render(state(EclipseSettings(dashboard = "cinema")), noop) } }
    @Test fun homeBlocks() { shot("home_blocks") { Dashboards.byId("blocks").Render(state(EclipseSettings(dashboard = "blocks")), noop) } }
    @Test fun homeSimple() { shot("home_simple", ThemeMode.LIGHT) { Dashboards.byId("simple").Render(state(EclipseSettings(dashboard = "simple")), noop) } }
    @Test fun library() {
        val s = state(EclipseSettings())
        shot("library") { com.eclipse.launcher.feature.library.LibraryScreen(com.eclipse.launcher.feature.library.LibrarySection.GAMES,
            (s.recentlyAdded + s.recentlyPlayed).distinctBy { it.uri }, s.systems, emptyList(), emptyList(), {}, {}, {}, {}) }
    }
    @Test fun entertainment() {
        val m = listOf("YouTube" to com.eclipse.launcher.core.apps.MediaKind.WATCH, "Netflix" to com.eclipse.launcher.core.apps.MediaKind.WATCH,
            "Twitch" to com.eclipse.launcher.core.apps.MediaKind.LIVE, "Spotify" to com.eclipse.launcher.core.apps.MediaKind.MUSIC)
            .map { (n, k) -> com.eclipse.launcher.core.apps.MediaApp(com.eclipse.launcher.core.apps.AppEntry("test.$n", n), k) }
        shot("entertainment") { com.eclipse.launcher.feature.entertainment.EntertainmentScreen(m, {}, {}) }
    }
    @Test fun artPicker() {
        val g = game("Super Metroid", "snes")
        val picks = (1..9).map { com.eclipse.launcher.core.art.CoverArt.Choice("file:///none/$it.png", "file:///none/$it.png", if (it % 2 == 0) "SteamGridDB" else "libretro") }
        shot("art_picker") { com.eclipse.launcher.feature.game.ArtPicker(g, true, {}, { Result.success(picks) }, { _, _ -> Result.success(Unit) }, { _, _ -> Result.success(Unit) }, {}) }
    }
    @Test fun artPickerEmpty() {
        shot("art_picker_empty", ThemeMode.LIGHT) { com.eclipse.launcher.feature.game.ArtPicker(game("Chrono Trigger", "snes"), false, {}, { Result.success(emptyList()) }, { _, _ -> Result.success(Unit) }, { _, _ -> Result.success(Unit) }, {}) }
    }
    @Test fun homeEmpty() { val s = EclipseSettings(); shot("home_empty") { Dashboards.byId("eclipse").Render(state(s, empty = true), noop) } }
    @Test fun systemScreen() {
        val games = listOf("Crash Bandicoot", "Final Fantasy VII", "Metal Gear Solid", "Spyro the Dragon", "Tekken 3", "Vagrant Story").map { game(it, "psx") }
        shot("system_psx") { SystemScreen(SystemCatalog.byId("psx")!!, games, {}, {}, { _, _ -> }, {}) }
    }
    @Test fun systemScreenBright() {
        val games = listOf("Lantern Road", "Cloud Post", "Puzzle Cafe", "Garden Guard", "Doodle Hero", "Coin Comet", "Deep Blue Diver", "Mint Mystery", "Fox Trails").map { game(it, "nds") }
        shot("system_nds") { SystemScreen(SystemCatalog.byId("nds")!!, games, {}, {}, { _, _ -> }, {}) }
    }
    private fun console(id: String) {
        val names = listOf("Lantern Road", "Cloud Post", "Puzzle Cafe", "Garden Guard", "Doodle Hero", "Coin Comet", "Deep Blue Diver", "Mint Mystery", "Fox Trails", "Star Ferry", "Rocket Pals", "Night Train")
        shot("console_$id") { SystemScreen(SystemCatalog.byId(id)!!, names.map { game(it, id) }, {}, {}, { _, _ -> }, {}) }
    }
    /** The lower-screen half of a console page, as the second screen draws it. */
    private fun bottom(id: String) {
        val names = listOf("Lantern Road", "Cloud Post", "Puzzle Cafe", "Garden Guard", "Doodle Hero", "Coin Comet")
        val games = names.map { game(it, id).copy(releaseYear = 2010, developer = "Little Lamp", players = "1-4",
            description = "Guide a lantern-bearer through a sleepy town at night, lighting the streets one by one and helping the neighbours find their way home.") }
        val sys = SystemCatalog.byId(id)!!
        shot("bottom_$id") {
            androidx.compose.runtime.CompositionLocalProvider(com.eclipse.launcher.feature.system.LocalConsolePart provides com.eclipse.launcher.feature.system.ConsolePart.BOTTOM) {
                com.eclipse.launcher.feature.system.ConsolePage(com.eclipse.launcher.feature.system.ConsoleSkin.forSystem(id)!!,
                    com.eclipse.launcher.feature.system.SkinProps(games, sys, null, {}, {}, listOf("All"), 0, {}, {}, {}, "A-Z", active = true))
            }
        }
    }
    @Test fun bottom_wii() = bottom("wii")
    @Test fun bottom_psp() = bottom("psp")
    @Test fun bottom_3ds() = bottom("3ds")
    @Test fun console_ps2() = console("ps2")
    @Test fun console_ps4() = console("ps4")
    @Test fun console_xbox() = console("xbox")
    @Test fun console_amiga() = console("amiga")
    @Test fun console_c64() = console("c64")
    @Test fun console_msx() = console("msx")
    @Test fun console_saturn() = console("saturn")
    @Test fun console_pce() = console("pce")
    @Test fun console_nes() = console("nes")
    @Test fun console_genesis() = console("genesis")
    @Test fun console_steam() = console("steam")
    @Test fun console_windows() = console("windows")
    @Test fun console_psx() = console("psx")
    @Test fun console_psvita() = console("psvita")
    @Test fun console_wiiu() = console("wiiu")
    @Test fun console_nds() = console("nds")
    @Test fun console_dreamcast() = console("dreamcast")
    @Test fun console_remote() = console("remote")
    @Test fun console_psp() = console("psp")
    @Test fun console_wii() = console("wii")
    @Test fun console_switch() = console("switch")
    @Test fun console_3ds() = console("3ds")
    @Test fun console_xbox360() = console("xbox360")
    @Test fun console_gc() = console("gc")
    @Test fun console_snes() = console("snes")
    @Test fun pods() {
        val games = listOf("Spyro the Dragon", "Tekken 3", "Fox Trails").mapIndexed { i, n -> game(n, "psx", 5).copy(playSeconds = 3600L * (3 - i) + 600, launchCount = 4 - i, lastPlayedAt = 1_700_000_000_000L + i) }
        shot("pods_log") { com.eclipse.launcher.feature.pods.PodsScreen(games, {}, {}, {}) }
    }
    @Test fun gameDetail() { shot("game_detail") { GameDetailScreen(game("Spyro the Dragon", "psx", 5), SystemCatalog.byId("psx")!!, emptyList(), listOf("DuckStation"), {}, {}, {}, {}) } }
    @Test fun settingsLight() { shot("settings_light", ThemeMode.LIGHT) { com.eclipse.launcher.feature.settings.SettingsScreen(EclipseSettings(themeMode = ThemeMode.LIGHT), emptyList(), com.eclipse.launcher.core.library.ScanState.Idle, {}, {}, {}, {}, {}, {}) } }
    @Test fun widgets() {
        val st = state(EclipseSettings(widgets = com.eclipse.launcher.core.settings.WIDGETS.keys.toList()))
        shot("widgets") { com.eclipse.launcher.feature.dashboard.WidgetStrip(st.copy(favorites = st.recentlyPlayed.take(2), totalPlaySeconds = 41_000, mostPlayed = st.recentlyPlayed.first()), noop) }
    }
    @Test fun hubSystems() {
        val dual = com.eclipse.launcher.core.display.DualScreen(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        shot("hub_systems") { com.eclipse.launcher.feature.hub.HubScreen(state(EclipseSettings()), null, dual, {}, {}) }
    }
    @Test fun hubNowPlaying() {
        val dual = com.eclipse.launcher.core.display.DualScreen(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        shot("hub_now_playing") { com.eclipse.launcher.feature.hub.HubScreen(state(EclipseSettings()), game("Spyro the Dragon", "psx", 5) to System.currentTimeMillis() - 754_000, dual, {}, {}) }
    }
    @Test fun dualTopSystem() {
        val st = state(EclipseSettings())
        shot("dual_top_system") { com.eclipse.launcher.feature.hub.DualShowcase(com.eclipse.launcher.core.display.HubController.Focus.System(st.systems[1])) }
    }
    @Test fun dualTopGame() {
        val g = game("Okami", "ps2", 3).copy(description = "Take on the role of Amaterasu, the sun goddess, and restore beauty to a cursed land.", genre = "Action", releaseYear = 2006, playSeconds = 9000)
        shot("dual_top_game") { com.eclipse.launcher.feature.hub.DualShowcase(com.eclipse.launcher.core.display.HubController.Focus.Game(g, null)) }
    }
    @Test fun themeStudio() { shot("theme_studio") { ThemeStudioScreen(EclipseSettings(), {}, {}) } }

    /** Every system's default card (no art pack), to check the drawn console outlines. */
    @Test fun consoleCards() {
        shot("console_cards") {
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier) {
                SystemCatalog.all.chunked(7).forEach { row ->
                    androidx.compose.foundation.layout.Row {
                        row.forEach { sys ->
                            com.eclipse.launcher.core.design.ConsoleCard(sys,
                                androidx.compose.ui.Modifier.padding(3.dp).size(width = 131.dp, height = 96.dp)
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp)), nameSize = 11.sp)
                        }
                    }
                }
            }
        }
    }

    /** Three moments of every system intro (text left out), to check the motion reads at each stage. */
    @Test fun introFrames() {
        val picks = listOf("gc", "ps2", "psx", "ps3", "psvita", "ps4", "wii", "switch", "nds", "n64", "gba", "genesis", "dreamcast", "xbox360", "3ds", "arcade")
        shot("intro_frames") {
            androidx.compose.foundation.layout.Column {
                picks.chunked(4).forEach { row ->
                    androidx.compose.foundation.layout.Row {
                        row.forEach { id ->
                            val sys = SystemCatalog.byId(id)!!
                            val style = com.eclipse.launcher.feature.system.IntroStyle.of(id)
                            androidx.compose.foundation.layout.Row(androidx.compose.ui.Modifier.padding(2.dp)) {
                                listOf(0.25f, 0.55f, 0.9f).forEach { t ->
                                    androidx.compose.foundation.Canvas(androidx.compose.ui.Modifier.size(width = 78.dp, height = 130.dp).background(style.background(sys))) { style.draw(this, t, sys) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
