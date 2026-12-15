package com.eclipse.launcher.feature.settings

import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.eclipse.launcher.BuildConfig
import com.eclipse.launcher.core.data.SourceEntity
import com.eclipse.launcher.core.design.Accent
import com.eclipse.launcher.core.design.CosmicBackground
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.EclipseButton
import com.eclipse.launcher.core.design.Eyebrow
import com.eclipse.launcher.core.design.FocusCard
import com.eclipse.launcher.core.design.SystemPlanet
import com.eclipse.launcher.core.design.ThemeMode
import com.eclipse.launcher.core.library.ScanState
import com.eclipse.launcher.core.library.SystemCatalog
import com.eclipse.launcher.core.settings.EclipseSettings
import com.eclipse.launcher.feature.dashboard.Dashboards

/** Settings categories, grouped the way Cocoon groups them. */
private enum class Section(val label: String, val glyph: String, val blurb: String) {
    LOOK("Look & feel", "◐", "Light or dark, sounds, guide, Theme Studio"),
    LAYOUT("Grid & layout", "▦", "Home style, dock, widgets, systems on Home"),
    LIBRARY("Library & data", "▤", "Game folders, Android games, art, backups"),
    INTEGRATIONS("Integrations", "⇄", "RetroAchievements, ScreenScraper, SteamGridDB"),
    EMULATORS("Emulators", "▶", "Which emulator each system uses"),
    CONTROLS("Controls", "✚", "Buttons, A/B swap"),
    SCREENS("Screens", "▭", "Second screen, home app, display check"),
    SYSTEM("System & advanced", "⚙", "Startup, fast boot, motion"),
    ABOUT("About ECLIPSE", "ⓘ", "Version and privacy"),
}

/** What the Display page shows: every display Android reports, and the second-screen actions. */
data class DisplayUi(
    val lines: List<String> = emptyList(),
    val second: String? = null,
    val hubShowing: Boolean = false,
    val onOpen: () -> Unit = {},
    val onSwap: () -> Unit = {},
    val onMakeHome: () -> Unit = {},
    val onMove: () -> Unit = {},
)

/** One line of the Emulators page: a system you have games for, and the emulators installed for it. */
data class EmulatorRow(val system: com.eclipse.launcher.core.library.GameSystem, val installed: List<com.eclipse.launcher.core.launch.InstalledEmulator>, val suggestions: List<String>)

/** Settings: categories on the left, one category's options on the right. */
@Composable
fun SettingsScreen(
    settings: EclipseSettings,
    sources: List<SourceEntity>,
    scan: ScanState,
    onChange: ((EclipseSettings) -> EclipseSettings) -> Unit,
    onAddFolder: () -> Unit,
    onRemoveFolder: (String) -> Unit,
    onRescan: () -> Unit,
    onThemeStudio: () -> Unit,
    onBack: () -> Unit,
    emulatorRows: List<EmulatorRow> = emptyList(),
    artData: ArtDataUi? = null,
    androidApps: List<com.eclipse.launcher.core.apps.AppEntry> = emptyList(),
    androidGames: Set<String> = emptySet(),
    onAndroidGame: (String, Boolean) -> Unit = { _, _ -> },
    displayUi: DisplayUi = DisplayUi(),
) {
    var sectionName by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var lastSection by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    val section = sectionName?.let { Section.valueOf(it) }
    androidx.activity.compose.BackHandler { if (section != null) sectionName = null else onBack() }
    // When a category opens, its first row takes the controller's focus; going back lands on the category you came from.
    val firstRow = remember(section) { FirstRow() }
    LaunchedEffect(section) { if (section != null) { kotlinx.coroutines.delay(80); runCatching { firstRow.focus.requestFocus() } } }
    val c = Eclipse.colors
    CosmicBackground {
        if (section == null) {
            SettingsHome(onPick = { sectionName = it.name; lastSection = it.name }, onBack = onBack, initial = lastSection?.let { Section.valueOf(it) })
            return@CosmicBackground
        }
        androidx.compose.runtime.CompositionLocalProvider(LocalFirstRow provides firstRow) {
        Column(Modifier.fillMaxSize().padding(horizontal = 36.dp, vertical = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Settings", style = MaterialTheme.typography.titleMedium, color = c.textDim)
                Text("  ▸  ", style = MaterialTheme.typography.titleMedium, color = c.textFaint)
                Text(section.label, style = MaterialTheme.typography.headlineSmall, color = c.text)
                Spacer(Modifier.weight(1f))
                Text("B  Categories", style = MaterialTheme.typography.labelLarge, color = c.textFaint)
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                when (section) {
                    Section.LOOK -> {
                        item { Pills("Appearance", ThemeMode.entries.map { it to when (it) { ThemeMode.SYSTEM -> "System"; ThemeMode.DARK -> "Dark"; ThemeMode.LIGHT -> "Light" } }, settings.themeMode) { m -> onChange { it.copy(themeMode = m) } } }
                        item { Toggle("Sound effects", "Soft clicks when you move, open and go back.", settings.uiSounds) { v -> onChange { it.copy(uiSounds = v) } } }
                        item { Pills("Sound pack", com.eclipse.launcher.core.design.SoundSynth.PACKS, settings.soundPack) { v -> onChange { it.copy(soundPack = v) } } }
                        item { Pills("Sound volume", listOf(0 to "Off", 25 to "25%", 50 to "50%", 70 to "70%", 100 to "100%"), listOf(0, 25, 50, 70, 100).minByOrNull { kotlin.math.abs(it - settings.soundVolume) } ?: 70) { v -> onChange { it.copy(soundVolume = v) } } }
                        for ((k, label) in listOf("MOVE" to "Sound when moving", "SELECT" to "Sound when opening", "BACK" to "Sound when going back", "LAUNCH" to "Sound when a game starts")) {
                            item { Toggle(label, "Part of the sound pack above.", k !in settings.soundOff) { v -> onChange { it.copy(soundOff = if (v) it.soundOff - k else it.soundOff + k) } } }
                        }
                        item { Toggle("Guide", "A little helper that shows what the buttons do on each screen.", settings.guide) { v -> onChange { it.copy(guide = v) } } }
                        item { Toggle("Intro sounds", "Short tones with the system intros.", settings.introSounds) { v -> onChange { it.copy(introSounds = v) } } }
                        item { SettingRow("Theme Studio", "Accent colour, wallpaper, home style, system art", onClick = onThemeStudio) { Text("›", style = MaterialTheme.typography.titleLarge, color = c.textDim) } }
                    }
                    Section.LAYOUT -> {
                        item { Header("Home") }
                        item { Choice("Home style", com.eclipse.launcher.feature.dashboard.Dashboards.all.map { it.id to it.name }, settings.dashboard) { d -> onChange { it.copy(dashboard = d) } } }
                        item { Pills("Rows", (1..5).map { it to it.toString() }, settings.homeRows) { n -> onChange { it.copy(homeRows = n) } } }
                        item { Pills("One-row style", listOf("standard" to "Standard", "carousel" to "Carousel", "coverflow" to "Cover Flow", "docket" to "Ribbon"), settings.oneRowStyle) { v -> onChange { it.copy(oneRowStyle = v) } } }
                        item { Pills("Tile shape", listOf("square" to "Square", "wide" to "Wide", "tall" to "Tall"), settings.tileShape) { v -> onChange { it.copy(tileShape = v) } } }
                        item { Toggle("Names on tiles", "Show each system's name on its tile.", settings.tileNames) { v -> onChange { it.copy(tileNames = v) } } }
                        item { Toggle("Glass panels", "See-through panels for the clock, status and dock, so your wallpaper shows through.", settings.glass) { v -> onChange { it.copy(glass = v) } } }
                        item { Toggle("Moving wallpaper", "A slow drift on the wallpaper behind Home.", settings.wallMotion) { v -> onChange { it.copy(wallMotion = v) } } }
                        item { Toggle("Dock", "The row of shortcuts and pinned apps at the bottom of Home. Pin apps from the Apps tab with Y.", settings.showDock) { v -> onChange { it.copy(showDock = v) } } }
                        item { Header("Widgets · press down from your systems on Home to reach them") }
                        for ((id, label) in com.eclipse.launcher.core.settings.WIDGETS) {
                            val on = id in settings.widgets
                            val pos = settings.widgets.indexOf(id)
                            item {
                                SettingRow(if (on) "${pos + 1}.  $label" else label, when (id) {
                                    "recent" -> "The last games you played, one press to jump back in."
                                    "favorites" -> "Games you starred."
                                    "stats" -> "Games, systems, total play time and your most played game."
                                    else -> "The time and today's date."
                                } + if (on) "  ·  ◀ ▶ move" else "", onClick = { onChange { st -> st.copy(widgets = if (on) st.widgets - id else st.widgets + id) } },
                                    onLeft = if (on) ({ onChange { st -> st.copy(widgets = moveUp(st.widgets, id)) } }) else null,
                                    onRight = if (on) ({ onChange { st -> st.copy(widgets = moveUp(st.widgets.reversed(), id).reversed()) } }) else null) {
                                    Text(if (on) "On" else "Off", style = MaterialTheme.typography.titleSmall, color = if (on) c.accent else c.textFaint)
                                }
                            }
                        }
                        item { Header("System pages") }
                        item { Toggle("Console-style system pages", "Each system's page looks like that console's own menu: a wave menu for PlayStation, channels for Wii, a home row for Switch, two screens for DS and 3DS, shelves for cartridge systems.", settings.consolePages) { v -> onChange { it.copy(consolePages = v) } } }
                        item { Toggle("System intros", "Each system plays its own short intro when you open it.", settings.systemIntros) { v -> onChange { it.copy(systemIntros = v) } } }
                        item { Header("Systems on Home") }
                        item { Toggle("Show systems with no games", "Off: Home only shows systems ECLIPSE found games for.", settings.showEmptySystems) { v -> onChange { it.copy(showEmptySystems = v) } } }
                        item { Text("A: show or hide  ·  ◀ ▶: move earlier or later. On Home you can also press X on a system to pick it up and move it.", style = MaterialTheme.typography.bodyMedium, color = c.textDim, modifier = Modifier.padding(start = 18.dp, bottom = 6.dp)) }
                        item {
                            Choice<String>("Sort systems", listOf("maker" to "By maker", "year" to "By release year", "name" to "A–Z"), "") { how ->
                                onChange { st -> st.copy(systemOrder = SystemCatalog.all.sortedWith(when (how) {
                                    "maker" -> compareBy<com.eclipse.launcher.core.library.GameSystem>({ it.maker }, { it.year })
                                    "year" -> compareBy { it.year }
                                    else -> compareBy { it.name }
                                }).map { it.id }) }
                            }
                        }
                        val order = orderedIds(settings)
                        items(order, key = { it }) { id ->
                            val s = SystemCatalog.byId(id) ?: return@items
                            val hidden = id in settings.hiddenSystems
                            SettingRow(s.name, null, onClick = { onChange { st -> st.copy(hiddenSystems = if (hidden) st.hiddenSystems - id else st.hiddenSystems + id) } },
                                onLeft = { onChange { st -> st.copy(systemOrder = moveUp(orderedIds(st), id)) } },
                                onRight = { onChange { st -> st.copy(systemOrder = moveUp(orderedIds(st).reversed(), id).reversed()) } }) {
                                Text(if (hidden) "Hidden" else "Shown", style = MaterialTheme.typography.titleSmall, color = if (hidden) c.textFaint else c.accent)
                            }
                        }
                    }
                    Section.LIBRARY -> {
                        item {
                            Text(when (scan) {
                                is ScanState.Running -> "Scanning ${scan.folder}: ${scan.filesSeen} files checked, ${scan.gamesFound} games"
                                is ScanState.Done -> "Last scan: ${scan.gamesFound} games (${scan.added} new, ${scan.removed} removed)" + scan.errors.joinToString("") { "\n• $it" }
                                ScanState.Idle -> "ECLIPSE reads game folders you choose. It never copies or changes your game files."
                            }, style = MaterialTheme.typography.bodyLarge, color = c.textDim)
                        }
                        items(sources, key = { it.treeUri }) { s ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(s.label, style = MaterialTheme.typography.titleMedium, color = c.text)
                                    Text(s.lastScanError ?: "${s.lastScanCount} games", style = MaterialTheme.typography.bodyMedium, color = if (s.lastScanError != null) c.warning else c.textDim)
                                }
                                EclipseButton("Remove", { onRemoveFolder(s.treeUri) })
                            }
                        }
                        item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { EclipseButton("Add game folder", onAddFolder, primary = true); EclipseButton("Rescan", onRescan) } }
                        item {
                            Text("Android games and ports", style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.padding(start = 18.dp, top = 22.dp))
                            Text("ECLIPSE adds apps that Android marks as games and leaves out emulators. Ports and games that don't mark themselves: turn them on here. A: in or out.",
                                style = MaterialTheme.typography.bodyMedium, color = c.textDim, modifier = Modifier.padding(start = 18.dp, bottom = 4.dp))
                        }
                        items(androidApps.sortedWith(compareByDescending<com.eclipse.launcher.core.apps.AppEntry> { it.packageName in androidGames }.thenBy { it.label.lowercase() }), key = { "app-" + it.packageName }) { a ->
                            val on = a.packageName in androidGames
                            SettingRow(a.label, a.packageName, onClick = { onAndroidGame(a.packageName, !on) }) {
                                Text(if (on) "Game" else "Not a game", style = MaterialTheme.typography.titleSmall, color = if (on) c.accent else c.textFaint)
                            }
                        }
                        if (artData != null) {
                            item { Header("Art and data") }
                        item { Text("Sources, in order", style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.padding(start = 18.dp)) }
                        item { Text("Each source only fills what the ones above it missed. A: turn on or off  ·  ◀ ▶: move up or down.", style = MaterialTheme.typography.bodyMedium, color = c.textDim, modifier = Modifier.padding(start = 18.dp, bottom = 4.dp)) }
                        items(settings.artSources, key = { "src-$it" }) { id ->
                            val off = id in settings.artSourcesOff
                            val (name, gives) = when (id) {
                                "folder" -> "Your data folder" to "Art you saved yourself in media/<system>/covers, screenshots, logos"
                                "steamgriddb" -> "SteamGridDB" to "Covers, wide backgrounds, logos · needs your free key"
                                "screenscraper" -> "ScreenScraper" to "Descriptions, genre, year, developer, covers, logos · free account"
                                else -> "libretro-thumbnails" to "Covers and screenshots · free, no account"
                            }
                            val ready = when (id) {
                                "folder" -> artData.dataFolderLabel != null
                                "steamgriddb" -> artData.hasSteamGridKey
                                "screenscraper" -> artData.screenScraperReady
                                else -> true
                            }
                            val i = settings.artSources.indexOf(id)
                            SettingRow("${i + 1}.  $name", gives,
                                onClick = { onChange { st -> st.copy(artSourcesOff = if (off) st.artSourcesOff - id else st.artSourcesOff + id) } },
                                onLeft = { onChange { st -> st.copy(artSources = moveUp(st.artSources, id)) } },
                                onRight = { onChange { st -> st.copy(artSources = moveUp(st.artSources.reversed(), id).reversed()) } }) {
                                Text(when { off -> "Off"; !ready -> "Not set up"; else -> "On" }, style = MaterialTheme.typography.titleSmall,
                                    color = when { off -> c.textFaint; !ready -> c.warning; else -> c.accent })
                            }
                        }
                        artSection(artData, settings, onChange)
                        }
                    }
                    Section.INTEGRATIONS -> {
                        if (artData != null) {
                            item { IntegrationStatus(artData) }
                            item { RetroAchievementsLogin() }
                            item { ScreenScraperLogin(artData) }
                            item { SteamGridKey(artData.hasSteamGridKey, artData.onSteamGridKey) }
                        }
                    }
                    Section.EMULATORS -> {
                        item { Text("ECLIPSE finds the emulators you have installed. Pick which one each system uses; a game can still override it in its details.", style = MaterialTheme.typography.bodyLarge, color = c.textDim) }
                        if (emulatorRows.isEmpty()) item { Text("Add a game folder first. Systems you have games for show up here.", style = MaterialTheme.typography.bodyMedium, color = c.textFaint) }
                        items(emulatorRows, key = { it.system.id }) { row ->
                            if (row.installed.isEmpty()) {
                                SettingRow(row.system.name, if (row.suggestions.isEmpty()) "No Android emulator known for this system yet." else "Try: ${row.suggestions.joinToString(", ")}", onClick = {}) {
                                    Text("Not installed", style = MaterialTheme.typography.titleSmall, color = c.warning)
                                }
                            } else {
                                val chosen = settings.emulatorChoice[row.system.id]?.takeIf { id -> row.installed.any { it.id == id } } ?: row.installed.first().id
                                Choice(row.system.name, row.installed.map { it.id to it.name }, chosen) { id ->
                                    onChange { st -> st.copy(emulatorChoice = st.emulatorChoice + (row.system.id to id)) }
                                }
                            }
                        }
                    }
                    Section.CONTROLS -> {
                        item { Toggle("Button prompts", "The A Open · B Back hints along the bottom of screens.", settings.showHints) { v -> onChange { it.copy(showHints = v) } } }
                        item { Toggle("Swap A and B", "Nintendo-style: the right button opens, the bottom button goes back.", settings.swapAB) { v -> onChange { it.copy(swapAB = v) } } }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                for ((k, v) in listOf(
                                    "D-pad / left stick" to "Move. Hold the stick and it speeds up",
                                    "Right stick" to "Scroll fast up and down",
                                    "A" to "Open or play.  Hold A: the item menu",
                                    "B" to "Back",
                                    "Y" to "Item menu (options, change art, move, hide).  Pin or unpin apps",
                                    "X" to "Swap screens (two-screen devices)",
                                    "LB" to "Next tab or filter",
                                    "RB" to "Favorite a game.  On Home: the status panel",
                                    "L2 / R2" to "Jump five places",
                                    "L3" to "Change rows: one row, grid, smaller grid",
                                    "R3" to "Search",
                                    "SELECT" to "Sort",
                                    "START" to "Settings",
                                    "Touch" to "Tap to open, long-press for the item menu, pinch a grid to zoom",
                                )) Row {
                                    Text(k, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.width(190.dp))
                                    Text(v, style = MaterialTheme.typography.bodyLarge, color = c.textDim)
                                }
                            }
                        }
                    }
                    Section.SCREENS -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Eyebrow("Home app")
                                Text("Make ECLIPSE what the Home button opens. Android asks you to confirm; you can switch back any time in Android's settings.", style = MaterialTheme.typography.bodyMedium, color = c.textDim)
                                EclipseButton("Make ECLIPSE the home app", displayUi.onMakeHome, primary = true)
                            }
                        }
                        item { Toggle("Use the second screen", "On devices with two screens (like the AYN Thor), ECLIPSE puts your systems and dock on the second screen and Now Playing while you play. X swaps the screens.", settings.dualScreen) { v -> onChange { it.copy(dualScreen = v) } } }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Eyebrow("Display check")
                                Text(
                                    when {
                                        displayUi.second == null -> "This device reports one screen, so ECLIPSE runs on one screen."
                                        displayUi.hubShowing -> "Second screen in use: ${displayUi.second}"
                                        else -> "Second screen found but not in use: ${displayUi.second}"
                                    }, style = MaterialTheme.typography.bodyLarge, color = c.text,
                                )
                                Text("Two-screen mode hasn't been tested on an AYN Thor yet. If something looks wrong, a screenshot of this page helps fix it.", style = MaterialTheme.typography.bodyMedium, color = c.textDim)
                                Spacer(Modifier.height(6.dp))
                                Text("What Android reports:", style = MaterialTheme.typography.titleSmall, color = c.textDim)
                                for (l in displayUi.lines) Text(l, style = MaterialTheme.typography.bodyMedium, color = c.text)
                            }
                        }
                        if (displayUi.second != null) item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                EclipseButton(if (displayUi.hubShowing) "Reopen second screen" else "Open second screen", displayUi.onOpen, primary = !displayUi.hubShowing)
                                EclipseButton("Swap screens", displayUi.onSwap)
                                EclipseButton("Move ECLIPSE to the other screen", displayUi.onMove)
                            }
                        }
                    }
                    Section.SYSTEM -> {
                        item { Toggle("Startup animation", "Play the ECLIPSE boot sequence when the app starts.", settings.bootAnimation) { v -> onChange { it.copy(bootAnimation = v) } } }
                        item { Toggle("Startup animation every time", "Also play it each time you come back to ECLIPSE from your other apps (not after a game).", settings.bootEvery) { v -> onChange { it.copy(bootEvery = v) } } }
                        item { Toggle("Fast boot", "Skip every splash: the startup animation and the system intros.", settings.fastBoot) { v -> onChange { it.copy(fastBoot = v) } } }
                        item { Toggle("Reduce motion", "Turns off zooms, fades and slides.", settings.reducedMotion) { v -> onChange { it.copy(reducedMotion = v) } } }
                    }
                    Section.ABOUT -> {
                        item { Eyebrow("ECLIPSE"); Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleLarge, color = c.text) }
                        item { Text("Your library and settings stay on this device. ECLIPSE has no analytics or tracking. ECLIPSE does not include games, BIOS files or emulators.", style = MaterialTheme.typography.bodyLarge, color = c.textDim) }
                    }
                    null -> {}

                }
            }
        }
        }
    }
}

/** The first Settings page: every category as a large card, like Cocoon on a small screen. */
@Composable
private fun SettingsHome(onPick: (Section) -> Unit, onBack: () -> Unit, initial: Section? = null) {
    val c = Eclipse.colors
    val first = remember { androidx.compose.ui.focus.FocusRequester() }
    val start = initial?.ordinal ?: 0
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(60); runCatching { first.requestFocus() } }
    Column(Modifier.fillMaxSize().padding(horizontal = 36.dp, vertical = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Settings", style = MaterialTheme.typography.headlineMedium, color = c.text)
            Spacer(Modifier.weight(1f))
            Text("A  Open    B  Back", style = MaterialTheme.typography.labelLarge, color = c.textFaint)
        }
        Spacer(Modifier.height(16.dp))
        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(androidx.compose.foundation.lazy.grid.GridCells.Adaptive(220.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.weight(1f)) {
            items(Section.entries.size) { i ->
                val sec = Section.entries[i]
                com.eclipse.launcher.core.design.FocusCard(onClick = { onPick(sec) }, focusScale = 1.04f,
                    modifier = (if (i == start) Modifier.focusRequester(first) else Modifier).fillMaxWidth().height(120.dp)) { f ->
                    Column(Modifier.fillMaxSize().padding(16.dp)) {
                        Text(sec.glyph, style = MaterialTheme.typography.headlineMedium, color = if (f) c.accent else c.textDim)
                        Spacer(Modifier.weight(1f))
                        Text(sec.label, style = MaterialTheme.typography.titleMedium, color = c.text)
                        Text(sec.blurb, style = MaterialTheme.typography.bodySmall, color = c.textDim, maxLines = 2)
                    }
                }
            }
        }
    }
}

/** A small section heading inside a category. */
@Composable
private fun Header(text: String) = Eyebrow(text, Modifier.padding(start = 18.dp, top = 18.dp, bottom = 6.dp))

/** Short choices as pills (all options visible). ◀ ▶ or A changes it, like Cocoon's pill selectors. */
@Composable
private fun <T> Pills(title: String, options: List<Pair<T, String>>, selected: T, onPick: (T) -> Unit) {
    val c = Eclipse.colors
    val idx = options.indexOfFirst { it.first == selected }
    fun step(d: Int) { if (options.isNotEmpty()) onPick(options[if (idx < 0) 0 else (idx + d + options.size) % options.size].first) }
    SettingRow(title, null, onClick = { step(1) }, onLeft = { step(-1) }, onRight = { step(1) }) {
        Row(Modifier.clip(RoundedCornerShape(50)).background(c.surfaceHigh).padding(3.dp)) {
            options.forEachIndexed { i, (_, label) ->
                Text(label, style = MaterialTheme.typography.titleSmall, color = if (i == idx) c.onAccent else c.textDim,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (i == idx) c.accent else androidx.compose.ui.graphics.Color.Transparent)
                        .padding(horizontal = 14.dp, vertical = 5.dp))
            }
        }
    }
}

/** One line per online service: whether its login works, like Cocoon's Integrations page. */
@Composable
private fun IntegrationStatus(a: ArtDataUi) {
    val c = Eclipse.colors
    val ra = (androidx.compose.ui.platform.LocalContext.current.applicationContext as com.eclipse.launcher.EclipseApp).achievements
    Column(Modifier.padding(start = 18.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for ((name, ok, note) in listOf(
            Triple("RetroAchievements", ra.signedIn, if (ra.signedIn) "Signed in as ${ra.user}" else "Not signed in"),
            Triple("ScreenScraper", a.screenScraperReady, when { !a.screenScraperReady -> "Needs a developer login"; a.screenScraperUser != null -> "Signed in as ${a.screenScraperUser}"; else -> "Ready, no account" }),
            Triple("SteamGridDB", a.hasSteamGridKey, if (a.hasSteamGridKey) "Key saved" else "No key"),
        )) Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(9.dp).clip(RoundedCornerShape(50)).background(if (ok) androidx.compose.ui.graphics.Color(0xFF4ADE80) else c.textFaint))
            Text(name, style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.padding(start = 10.dp).width(170.dp))
            Text(note, style = MaterialTheme.typography.bodyMedium, color = c.textDim)
        }
        Text("Everything here is optional and free. Logins are stored encrypted on this device.", style = MaterialTheme.typography.bodySmall, color = c.textFaint)
    }
}

private fun orderedIds(s: EclipseSettings): List<String> {
    val all = SystemCatalog.all.map { it.id }
    return s.systemOrder.filter { it in all } + all.filter { it !in s.systemOrder }
}

private fun moveUp(order: List<String>, id: String): List<String> {
    val i = order.indexOf(id)
    if (i <= 0) return order
    return order.toMutableList().also { it[i] = it[i - 1]; it[i - 1] = id }
}

@Composable
private fun Toggle(title: String, sub: String, value: Boolean, onChange: (Boolean) -> Unit) {
    val c = Eclipse.colors
    SettingRow(title, sub, onClick = { onChange(!value) }) {
        Box(Modifier.size(width = 46.dp, height = 26.dp).clip(RoundedCornerShape(50)).background(if (value) c.accent else c.surfaceHigh)) {
            Box(Modifier.padding(3.dp).size(20.dp).clip(RoundedCornerShape(50)).background(if (value) c.onAccent else c.textFaint)
                .align(if (value) Alignment.CenterEnd else Alignment.CenterStart))
        }
    }
}

/** A choice as one row: A or ▶ for the next option, ◀ for the previous, like a console's settings list. */
@Composable
private fun <T> Choice(title: String, options: List<Pair<T, String>>, selected: T, onPick: (T) -> Unit) {
    val c = Eclipse.colors
    val idx = options.indexOfFirst { it.first == selected }
    fun step(d: Int) { if (options.isNotEmpty()) onPick(options[if (idx < 0) 0 else (idx + d + options.size) % options.size].first) }
    SettingRow(title, null, onClick = { step(1) }, onLeft = { step(-1) }, onRight = { step(1) }) {
        Text("◀", style = MaterialTheme.typography.labelLarge, color = c.textFaint)
        Text(options.getOrNull(idx)?.second ?: "Choose", style = MaterialTheme.typography.titleSmall, color = c.accent, maxLines = 1,
            modifier = Modifier.padding(horizontal = 12.dp).widthIn(min = 90.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text("▶", style = MaterialTheme.typography.labelLarge, color = c.textFaint)
    }
}

/**
 * One settings line: a soft highlight with an accent bar when focused instead of zooming, so moving
 * through a long list stays calm. ◀/▶ can change the value without leaving the row.
 */
internal class FirstRow { val focus = androidx.compose.ui.focus.FocusRequester(); var claimed = false }
/** Set while a Settings category is open: the first row drawn in it takes the controller's focus. */
internal val LocalFirstRow = androidx.compose.runtime.staticCompositionLocalOf<FirstRow?> { null }

@Composable
internal fun SettingRow(
    title: String,
    sub: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    compact: Boolean = false,
    onFocus: (() -> Unit)? = null,
    onLeft: (() -> Unit)? = null,
    onRight: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    val c = Eclipse.colors
    val firstRow = LocalFirstRow.current
    val isFirst = remember(firstRow) { firstRow != null && !firstRow.claimed.also { firstRow.claimed = true } }
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val sounds = com.eclipse.launcher.core.design.LocalUiSounds.current
    LaunchedEffect(focused) { if (focused) { sounds?.play(com.eclipse.launcher.core.design.UiSounds.Kind.MOVE); onFocus?.invoke() } }
    val bg by androidx.compose.animation.animateColorAsState(
        when { focused -> c.accentSoft; selected -> c.text.copy(alpha = 0.06f); else -> androidx.compose.ui.graphics.Color.Transparent },
        androidx.compose.animation.core.tween(Eclipse.motion.ms(110)), label = "row")
    Row(
        modifier.then(if (isFirst) Modifier.focusRequester(firstRow!!.focus) else Modifier).fillMaxWidth().heightIn(min = if (compact) 46.dp else 60.dp).clip(RoundedCornerShape(12.dp)).background(bg)
            .onPreviewKeyEvent { e ->
                if (e.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) false
                else when (e.key) {
                    androidx.compose.ui.input.key.Key.DirectionLeft -> onLeft?.let { it(); true } ?: false
                    androidx.compose.ui.input.key.Key.DirectionRight -> onRight?.let { it(); true } ?: false
                    else -> false
                }
            }
            .clickable(interactionSource = interaction, indication = null) { sounds?.play(com.eclipse.launcher.core.design.UiSounds.Kind.SELECT); onClick() }
            .focusable(interactionSource = interaction)
            .padding(end = 18.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.padding(start = 6.dp, end = 12.dp).size(width = 4.dp, height = 24.dp).clip(RoundedCornerShape(2.dp))
            .background(if (focused || selected) c.accent else androidx.compose.ui.graphics.Color.Transparent))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = if (focused || selected) c.text else c.text.copy(alpha = 0.85f), maxLines = 1)
            sub?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.textDim, maxLines = 2) }
        }
        trailing()
    }
}

/** Everything the Art & data section shows and does. */
class ArtDataUi(
    val status: String,
    val coverCount: Int,
    val hasSteamGridKey: Boolean,
    val dataFolderLabel: String?,
    val hidden: List<com.eclipse.launcher.core.data.GameEntity>,
    val onGetArt: () -> Unit,
    val onSteamGridKey: (String?) -> Unit,
    val onChooseDataFolder: () -> Unit,
    val onClearDataFolder: () -> Unit,
    val onBackupToFolder: () -> Unit,
    val onBackupToFile: () -> Unit,
    val onRestore: () -> Unit,
    val onUnhide: (String) -> Unit,
    val onRunSetup: () -> Unit,
    val screenScraperReady: Boolean = false,
    val screenScraperUser: String? = null,
    val onScreenScraperLogin: (String?, String?) -> Unit = { _, _ -> },
    val screenScraperBuiltIn: Boolean = false,
    val screenScraperStatus: String? = null,
    val onScreenScraperDev: (String?, String?) -> Unit = { _, _ -> },
    val onScreenScraperTest: () -> Unit = {},
    val onImportEsde: () -> Unit = {},
)

private fun androidx.compose.foundation.lazy.LazyListScope.artSection(a: ArtDataUi, settings: EclipseSettings, onChange: ((EclipseSettings) -> EclipseSettings) -> Unit = {}) {
    item {
        Eyebrow("Cover art")
        Text("${a.coverCount} games have art. ${a.status}", style = MaterialTheme.typography.bodyLarge, color = Eclipse.colors.textDim)
        Text("Free art comes from the libretro-thumbnails project. Nothing is guessed: a game with no match keeps its title card.",
            style = MaterialTheme.typography.bodyMedium, color = Eclipse.colors.textFaint)
        Spacer(Modifier.height(8.dp))
        EclipseButton("Scrape all games", a.onGetArt, primary = true)
    }
    item {
        Eyebrow("Import from ES-DE")
        Text("Already scraped in ES-DE? Pick your ES-DE folder (or its downloaded_media folder) and ECLIPSE uses its covers, screenshots, logos and game info. Art you already chose is kept.",
            style = MaterialTheme.typography.bodyLarge, color = Eclipse.colors.textDim)
        Spacer(Modifier.height(8.dp))
        EclipseButton("Import ES-DE art", a.onImportEsde)
    }
    item { Toggle("Find art automatically", "Look for art on its own after every scan. Off: new games have no art until you scrape or pick it.", settings.autoScrape) { v -> onChange { it.copy(autoScrape = v) } } }
    item {
        Eyebrow("Data folder")
        Text(a.dataFolderLabel?.let { "Using: $it" } ?: "Not set. Choose a folder (for example ECLIPSE on your SD card) and ECLIPSE also saves art and backups there, so they survive reinstalling the app.",
            style = MaterialTheme.typography.bodyLarge, color = Eclipse.colors.textDim)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EclipseButton(if (a.dataFolderLabel == null) "Choose data folder" else "Change", a.onChooseDataFolder, primary = a.dataFolderLabel == null)
            if (a.dataFolderLabel != null) EclipseButton("Stop using it", a.onClearDataFolder)
        }
    }
    item {
        Eyebrow("Backup")
        Text("Saves settings, favorites, hidden games, play time and emulator choices. Restoring adds to what's here and never deletes anything.",
            style = MaterialTheme.typography.bodyLarge, color = Eclipse.colors.textDim)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (a.dataFolderLabel != null) EclipseButton("Back up to data folder", a.onBackupToFolder, primary = true)
            EclipseButton("Back up to file", a.onBackupToFile)
            EclipseButton("Restore", a.onRestore)
        }
    }
    item {
        Eyebrow("Hidden games")
        if (a.hidden.isEmpty()) Text("None. Hide a game from its menu (X) and it shows up here.", style = MaterialTheme.typography.bodyMedium, color = Eclipse.colors.textFaint)
    }
    items(a.hidden, key = { "h" + it.uri }) { g ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("${g.title}  ·  ${SystemCatalog.byId(g.systemId)?.short ?: g.systemId}", style = MaterialTheme.typography.titleMedium, color = Eclipse.colors.text, modifier = Modifier.weight(1f))
            EclipseButton("Unhide", { a.onUnhide(g.uri) })
        }
    }
    item { EclipseButton("Run first-time setup again", a.onRunSetup) }
}

/**
 * ScreenScraper logins. It needs a developer login for the app (built in, or typed here once) and, optionally,
 * the user's own free account for more lookups a day. Passwords are stored encrypted and never shown again.
 */
@Composable
private fun ScreenScraperLogin(a: ArtDataUi) {
    val c = Eclipse.colors
    var devId by remember { mutableStateOf("") }
    var devPass by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    Column(Modifier.padding(start = 18.dp, top = 14.dp)) {
        Eyebrow("ScreenScraper · descriptions and info")
        Text(
            when {
                !a.screenScraperReady -> "ScreenScraper needs a developer login before it answers any app. Ask for one on the screenscraper.fr forum (it's free), then enter it below. Until then ScreenScraper is skipped and the other sources still work."
                a.screenScraperUser != null -> "Signed in as ${a.screenScraperUser}. Passwords are stored encrypted on this device."
                else -> "Ready. Sign in with your own free screenscraper.fr account for faster lookups and higher daily limits."
            }, style = MaterialTheme.typography.bodyLarge, color = c.textDim,
        )
        if (!a.screenScraperBuiltIn) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                androidx.compose.material3.OutlinedTextField(devId, { devId = it.trim() }, singleLine = true, modifier = Modifier.width(200.dp),
                    placeholder = { Text("Developer ID") })
                androidx.compose.material3.OutlinedTextField(devPass, { devPass = it }, singleLine = true, modifier = Modifier.width(200.dp),
                    placeholder = { Text("Developer password") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                EclipseButton(if (a.screenScraperReady) "Replace" else "Save", { if (devId.isNotBlank() && devPass.isNotBlank()) { a.onScreenScraperDev(devId, devPass); devId = ""; devPass = "" } }, primary = devId.isNotBlank() && devPass.isNotBlank())
                if (a.screenScraperReady) EclipseButton("Remove", { a.onScreenScraperDev(null, null) })
            }
        }
        if (a.screenScraperReady) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                androidx.compose.material3.OutlinedTextField(user, { user = it.trim() }, singleLine = true, modifier = Modifier.width(200.dp),
                    placeholder = { Text("Your user name") })
                androidx.compose.material3.OutlinedTextField(pass, { pass = it }, singleLine = true, modifier = Modifier.width(200.dp),
                    placeholder = { Text("Your password") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                EclipseButton("Sign in", { if (user.isNotBlank() && pass.isNotBlank()) { a.onScreenScraperLogin(user, pass); user = ""; pass = "" } }, primary = user.isNotBlank() && pass.isNotBlank())
                if (a.screenScraperUser != null) EclipseButton("Sign out", { a.onScreenScraperLogin(null, null) })
                EclipseButton("Test", a.onScreenScraperTest)
            }
        }
        a.screenScraperStatus?.let { Spacer(Modifier.height(6.dp)); Text(it, style = MaterialTheme.typography.bodyLarge, color = c.text) }
    }
}

/** RetroAchievements: the user's own name and free Web API key, stored encrypted. Sign out removes both. */
@Composable
fun RetroAchievementsLogin() {
    val c = Eclipse.colors
    val ra = (androidx.compose.ui.platform.LocalContext.current.applicationContext as com.eclipse.launcher.EclipseApp).achievements
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var user by remember { mutableStateOf("") }
    var key by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(if (ra.signedIn) "Signed in as ${ra.user}." else null) }
    var signedIn by remember { mutableStateOf(ra.signedIn) }
    Column(Modifier.padding(top = 14.dp)) {
        Eyebrow("RetroAchievements · achievements and crowns")
        Text(if (signedIn) "Your key is stored encrypted on this device. Games that match get an Achievements tab, and mastered games get a crown."
            else "Sign in with your free retroachievements.org account: user name, plus the Web API key from its Settings → Keys page.",
            style = MaterialTheme.typography.bodyLarge, color = c.textDim)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!signedIn) {
                androidx.compose.material3.OutlinedTextField(user, { user = it.trim() }, singleLine = true, modifier = Modifier.width(200.dp), placeholder = { Text("User name") })
                androidx.compose.material3.OutlinedTextField(key, { key = it.trim() }, singleLine = true, modifier = Modifier.width(240.dp), placeholder = { Text("Web API key") },
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                EclipseButton("Sign in", {
                    if (user.isNotBlank() && key.isNotBlank()) {
                        ra.signIn(user, key); user = ""; key = ""; signedIn = true; status = "Checking…"
                        scope.launch { status = ra.check() }
                    }
                }, primary = user.isNotBlank() && key.isNotBlank())
            } else {
                EclipseButton("Test", { status = "Checking…"; scope.launch { status = ra.check() } })
                EclipseButton("Sign out", { ra.signIn(null, null); signedIn = false; status = null })
            }
        }
        status?.let { Spacer(Modifier.height(6.dp)); Text(it, style = MaterialTheme.typography.bodyLarge, color = c.text) }
    }
}

/** SteamGridDB key entry. The key itself is never shown again after saving. */
@Composable
fun SteamGridKey(has: Boolean, onSave: (String?) -> Unit) {
    val c = Eclipse.colors
    var text by remember { mutableStateOf("") }
    Column {
        Eyebrow("SteamGridDB · extra art")
        Text(if (has) "Key saved (stored encrypted on this device). Used for Switch covers, missing covers and wide hero banners."
            else "Add your own free key for Switch covers and wide hero banners: on steamgriddb.com sign in, open Preferences → API, and copy the key.",
            style = MaterialTheme.typography.bodyLarge, color = c.textDim)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            androidx.compose.material3.OutlinedTextField(text, { text = it.trim() }, singleLine = true, modifier = Modifier.width(360.dp),
                placeholder = { Text(if (has) "Paste a new key to replace it" else "Paste your API key") },
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
            EclipseButton("Save", { if (text.isNotBlank()) { onSave(text); text = "" } }, primary = text.isNotBlank())
            if (has) EclipseButton("Remove", { onSave(null) })
        }
    }
}

/** Theme Studio: dashboard preset, accent and appearance, with a live preview of the current look. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeStudioScreen(settings: EclipseSettings, onChange: ((EclipseSettings) -> EclipseSettings) -> Unit, onBack: () -> Unit, onPickWallpaper: () -> Unit = {}, onSystemArt: () -> Unit = {}) {
    val c = Eclipse.colors
    CosmicBackground {
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 40.dp), verticalArrangement = Arrangement.spacedBy(18.dp), contentPadding = PaddingValues(vertical = 28.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Eyebrow("Make it yours"); Text("THEME STUDIO", style = MaterialTheme.typography.displayMedium, color = c.text) }
                    EclipseButton("Done", onBack, primary = true)
                }
            }
            item {
                Eyebrow("Dashboard")
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    for (d in Dashboards.all) {
                        val sel = d.id == settings.dashboard
                        FocusCard(onClick = { onChange { it.copy(dashboard = d.id) } }, modifier = Modifier.size(width = 280.dp, height = 110.dp),
                            background = if (sel) c.accentSoft else c.surface) {
                            Column(Modifier.padding(16.dp)) {
                                Text((if (sel) "✓ " else "") + d.name, style = MaterialTheme.typography.titleMedium, color = c.text)
                                Text(d.description, style = MaterialTheme.typography.bodyMedium, color = c.textDim, maxLines = 2)
                            }
                        }
                    }
                }
                Text("More dashboard styles are on the way. Switching never changes your games or settings.", style = MaterialTheme.typography.bodyMedium, color = c.textFaint, modifier = Modifier.padding(top = 8.dp))
            }
            item {
                Eyebrow("Console intros")
                Spacer(Modifier.height(8.dp))
                Column(Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Toggle("System intros", "Each system plays its own short intro when you open it.", settings.systemIntros) { v -> onChange { it.copy(systemIntros = v) } }
                    Toggle("Intro sounds", "Short tones with the system intros.", settings.introSounds) { v -> onChange { it.copy(introSounds = v) } }
                    Toggle("Fast boot", "Skip every splash: the startup animation and the system intros.", settings.fastBoot) { v -> onChange { it.copy(fastBoot = v) } }
                }
            }
            item {
                Eyebrow("System art")
                Spacer(Modifier.height(8.dp))
                FocusCard(onClick = onSystemArt, modifier = Modifier.size(width = 440.dp, height = 96.dp), background = c.surface) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Change system art", style = MaterialTheme.typography.titleMedium, color = c.text)
                        Text("Pick an art pack for every system at once, or use your own picture for one.", style = MaterialTheme.typography.bodyMedium, color = c.textDim, maxLines = 2)
                    }
                }
            }
            item {
                Eyebrow("Wallpaper")
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    @Composable fun WallCard(id: String, label: String, onClick: () -> Unit, face: @Composable () -> Unit) {
                        val sel = settings.wallpaper == id
                        FocusCard(onClick = onClick, modifier = Modifier.size(width = 150.dp, height = 96.dp)) {
                            Box(Modifier.fillMaxSize()) {
                                face()
                                Text((if (sel) "✓ " else "") + label, style = MaterialTheme.typography.labelLarge, color = androidx.compose.ui.graphics.Color.White,
                                    modifier = Modifier.align(Alignment.BottomStart).padding(10.dp))
                            }
                        }
                    }
                    WallCard("art", "Game art", { onChange { it.copy(wallpaper = "art") } }) {
                        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(c.accent, c.space))))
                    }
                    for (w in com.eclipse.launcher.feature.dashboard.Wallpapers.builtIn) WallCard(w.id, w.label, { onChange { it.copy(wallpaper = w.id) } }) {
                        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(w.colors.reversed())))
                    }
                    WallCard("custom", "Your picture", onPickWallpaper) {
                        Box(Modifier.fillMaxSize().background(c.surfaceHigh), contentAlignment = Alignment.Center) { Text("+", style = MaterialTheme.typography.displayMedium, color = c.textDim) }
                    }
                }
                Text("Game art shows the focused system's last game behind Home. Your picture is copied into ECLIPSE, so the original can be moved or deleted.",
                    style = MaterialTheme.typography.bodyMedium, color = c.textFaint, modifier = Modifier.padding(top = 8.dp))
            }
            item {
                Eyebrow("Accent colour")
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    for (a in Accent.entries) {
                        val sel = a == settings.accent
                        FocusCard(onClick = { onChange { it.copy(accent = a) } }, modifier = Modifier.size(width = 120.dp, height = 84.dp)) {
                            Column(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(30.dp).clip(RoundedCornerShape(50)).background(a.color))
                                Spacer(Modifier.height(6.dp))
                                Text((if (sel) "✓ " else "") + a.label, style = MaterialTheme.typography.labelLarge, color = c.text)
                            }
                        }
                    }
                }
            }
            item {
                Eyebrow("Appearance")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (m in ThemeMode.entries) {
                        val label = when (m) { ThemeMode.SYSTEM -> "System default"; ThemeMode.DARK -> "Dark"; ThemeMode.LIGHT -> "Light" }
                        EclipseButton((if (m == settings.themeMode) "✓ " else "") + label, { onChange { it.copy(themeMode = m) } }, primary = m == settings.themeMode)
                    }
                }
            }
        }
    }
}
