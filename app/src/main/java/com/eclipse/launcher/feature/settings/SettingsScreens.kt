package com.eclipse.launcher.feature.settings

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

private enum class Section(val label: String) { APPEARANCE("Appearance"), HOME("Home & systems"), LIBRARY("Library"), ART("Art & data"), EMULATORS("Emulators"), CONTROLS("Controls"), ABOUT("About") }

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
) {
    var section by remember { mutableStateOf(Section.APPEARANCE) }
    val c = Eclipse.colors
    CosmicBackground {
        Row(Modifier.fillMaxSize().padding(horizontal = 36.dp, vertical = 28.dp)) {
            Column(Modifier.width(230.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SETTINGS", style = MaterialTheme.typography.headlineMedium, color = c.text)
                Spacer(Modifier.height(10.dp))
                for (s in Section.entries) {
                    FocusCard(onClick = { section = s }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp), focusScale = 1.03f,
                        background = if (s == section) c.accentSoft else c.surface) { f ->
                        Text(s.label, style = MaterialTheme.typography.titleMedium, color = if (f || s == section) c.text else c.textDim,
                            modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 16.dp))
                    }
                }
                Spacer(Modifier.weight(1f))
                EclipseButton("Back", onBack)
            }
            Spacer(Modifier.width(28.dp))
            LazyColumn(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(8.dp)) {
                when (section) {
                    Section.APPEARANCE -> {
                        item { Choice("Appearance", ThemeMode.entries.map { it to when (it) { ThemeMode.SYSTEM -> "System default"; ThemeMode.DARK -> "Dark"; ThemeMode.LIGHT -> "Light" } }, settings.themeMode) { m -> onChange { it.copy(themeMode = m) } } }
                        item { Toggle("Reduce motion", "Turns off zooms, fades and slides.", settings.reducedMotion) { v -> onChange { it.copy(reducedMotion = v) } } }
                        item { Toggle("Startup animation", "Play the ECLIPSE boot sequence when the app starts fresh.", settings.bootAnimation) { v -> onChange { it.copy(bootAnimation = v) } } }
                        item { Toggle("System intros", "A short intro in each system's colours when you open it.", settings.systemIntros) { v -> onChange { it.copy(systemIntros = v) } } }
                        item { Toggle("Sound effects", "Soft clicks when you move, open and go back.", settings.uiSounds) { v -> onChange { it.copy(uiSounds = v) } } }
                        item { EclipseButton("Open Theme Studio", onThemeStudio, primary = true) }
                    }
                    Section.HOME -> {
                        item { Toggle("Show systems with no games", "Off: Home only shows systems ECLIPSE found games for.", settings.showEmptySystems) { v -> onChange { it.copy(showEmptySystems = v) } } }
                        item { Text("Tip: on Home, press X on a system (or long-press it) to pick it up and move it with left/right.", style = MaterialTheme.typography.bodyMedium, color = c.textDim) }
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
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                SystemPlanet(s, Modifier.size(44.dp), showLabel = false)
                                Text(s.name, style = MaterialTheme.typography.titleMedium, color = if (hidden) c.textFaint else c.text, modifier = Modifier.weight(1f))
                                EclipseButton(if (hidden) "Show" else "Hide", { onChange { st -> st.copy(hiddenSystems = if (hidden) st.hiddenSystems - id else st.hiddenSystems + id) } })
                                EclipseButton("Up", { onChange { st -> st.copy(systemOrder = moveUp(orderedIds(st), id)) } })
                                EclipseButton("Down", { onChange { st -> st.copy(systemOrder = moveUp(orderedIds(st).reversed(), id).reversed()) } })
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
                    }
                    Section.ART -> if (artData != null) artSection(artData, settings)
                    Section.EMULATORS -> {
                        item { Text("ECLIPSE finds the emulators you have installed. Pick which one each system uses; a game can still override it in its details.", style = MaterialTheme.typography.bodyLarge, color = c.textDim) }
                        if (emulatorRows.isEmpty()) item { Text("Add a game folder first. Systems you have games for show up here.", style = MaterialTheme.typography.bodyMedium, color = c.textFaint) }
                        items(emulatorRows, key = { it.system.id }) { row ->
                            if (row.installed.isEmpty()) {
                                Column {
                                    Eyebrow(row.system.name)
                                    Text(if (row.suggestions.isEmpty()) "No Android emulator known for this system yet." else "Not installed. Try: ${row.suggestions.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodyMedium, color = c.warning)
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
                        item { Text("D-pad / left stick: move   ·   A: open   ·   B: back   ·   L1/R1: tabs and filters   ·   R3: row or grid   ·   START: settings", style = MaterialTheme.typography.bodyLarge, color = c.textDim) }
                        item { Text("Button remapping and the Controller Hub come in a later milestone.", style = MaterialTheme.typography.bodyMedium, color = c.textFaint) }
                    }
                    Section.ABOUT -> {
                        item { Eyebrow("ECLIPSE"); Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleLarge, color = c.text) }
                        item { Text("Your library and settings stay on this device. ECLIPSE has no analytics or tracking. ECLIPSE does not include games, BIOS files or emulators.", style = MaterialTheme.typography.bodyLarge, color = c.textDim) }
                    }
                }
            }
        }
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
    FocusCard(onClick = { onChange(!value) }, modifier = Modifier.fillMaxWidth().height(72.dp), shape = RoundedCornerShape(14.dp), focusScale = 1.02f) {
        Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = c.text)
                Text(sub, style = MaterialTheme.typography.bodyMedium, color = c.textDim)
            }
            Box(Modifier.size(width = 46.dp, height = 26.dp).clip(RoundedCornerShape(50)).background(if (value) c.accent else c.surfaceHigh)) {
                Box(Modifier.padding(3.dp).size(20.dp).clip(RoundedCornerShape(50)).background(if (value) c.onAccent else c.textFaint)
                    .align(if (value) Alignment.CenterEnd else Alignment.CenterStart))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Choice(title: String, options: List<Pair<T, String>>, selected: T, onPick: (T) -> Unit) {
    Column {
        Eyebrow(title)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for ((v, label) in options) EclipseButton((if (v == selected) "• " else "") + label, { onPick(v) }, primary = v == selected)
        }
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
)

private fun androidx.compose.foundation.lazy.LazyListScope.artSection(a: ArtDataUi, settings: EclipseSettings) {
    item {
        Eyebrow("Cover art")
        Text("${a.coverCount} games have art. ${a.status}", style = MaterialTheme.typography.bodyLarge, color = Eclipse.colors.textDim)
        Text("Free art comes from the libretro-thumbnails project. Nothing is guessed: a game with no match keeps its title card.",
            style = MaterialTheme.typography.bodyMedium, color = Eclipse.colors.textFaint)
        Spacer(Modifier.height(8.dp))
        EclipseButton("Look for missing art", a.onGetArt, primary = true)
    }
    item { SteamGridKey(a.hasSteamGridKey, a.onSteamGridKey) }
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
fun ThemeStudioScreen(settings: EclipseSettings, onChange: ((EclipseSettings) -> EclipseSettings) -> Unit, onBack: () -> Unit, onPickWallpaper: () -> Unit = {}) {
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
                                Text((if (sel) "● " else "") + d.name, style = MaterialTheme.typography.titleMedium, color = c.text)
                                Text(d.description, style = MaterialTheme.typography.bodyMedium, color = c.textDim, maxLines = 2)
                            }
                        }
                    }
                }
                Text("More dashboard styles are on the way. Switching never changes your games or settings.", style = MaterialTheme.typography.bodyMedium, color = c.textFaint, modifier = Modifier.padding(top = 8.dp))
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
                                Text((if (sel) "● " else "") + label, style = MaterialTheme.typography.labelLarge, color = androidx.compose.ui.graphics.Color.White,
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
                                Text((if (sel) "● " else "") + a.label, style = MaterialTheme.typography.labelLarge, color = c.text)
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
                        EclipseButton((if (m == settings.themeMode) "• " else "") + label, { onChange { it.copy(themeMode = m) } }, primary = m == settings.themeMode)
                    }
                }
            }
        }
    }
}
