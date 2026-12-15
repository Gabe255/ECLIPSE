package com.eclipse.launcher.feature.setup

import com.eclipse.launcher.core.design.grab
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.eclipse.launcher.core.data.SourceEntity
import com.eclipse.launcher.core.design.CosmicBackground
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.EclipseButton
import com.eclipse.launcher.core.design.Eyebrow
import com.eclipse.launcher.core.library.ScanState
import com.eclipse.launcher.feature.settings.SteamGridKey

/**
 * First-time setup, like other frontends do it: game folders, a data folder, which emulators are installed, and
 * optional art. Every step can be changed later in Settings; only a game folder is really needed.
 */
@Composable
fun SetupScreen(
    sources: List<SourceEntity>,
    scan: ScanState,
    dataFolderLabel: String?,
    emulators: List<String>,
    hasSteamGridKey: Boolean,
    onAddFolder: () -> Unit,
    onChooseDataFolder: () -> Unit,
    onSteamGridKey: (String?) -> Unit,
    onFinish: () -> Unit,
) {
    val c = Eclipse.colors
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.grab() }
    CosmicBackground {
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 48.dp), contentPadding = PaddingValues(vertical = 32.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
            item {
                Eyebrow("Welcome")
                Text("SET UP ECLIPSE", style = MaterialTheme.typography.displayMedium, color = c.text)
                Text("Four quick steps. You can change all of this later in Settings.", style = MaterialTheme.typography.bodyLarge, color = c.textDim)
            }
            item {
                Step("1", "Your games", if (sources.isEmpty()) "Pick the folder your ROMs are in (for example ROMs on your SD card). Subfolders named after systems (psx, ps2, switch…) are sorted automatically."
                    else sources.joinToString("\n") { "✓ ${it.label}" } + "\n" + when (scan) {
                        is ScanState.Running -> "Scanning… ${scan.gamesFound} games so far"
                        is ScanState.Done -> "${scan.gamesFound} games found"
                        ScanState.Idle -> ""
                    })
                Spacer(Modifier.height(8.dp))
                EclipseButton(if (sources.isEmpty()) "Add game folder" else "Add another folder", onAddFolder, primary = sources.isEmpty(), modifier = Modifier.focusRequester(first))
            }
            item {
                Step("2", "Data folder", dataFolderLabel?.let { "✓ $it" }
                    ?: "Not required. A folder where ECLIPSE keeps a copy of cover art and backups, so they survive reinstalling. An empty folder named ECLIPSE works well.")
                Spacer(Modifier.height(8.dp))
                EclipseButton(if (dataFolderLabel == null) "Choose data folder" else "Change", onChooseDataFolder)
            }
            item {
                Step("3", "Emulators", if (emulators.isEmpty()) "No emulators found yet. Install the ones you use (for example RetroArch, Dolphin, Eden, Azahar, DuckStation, ARMSX2, PPSSPP). ECLIPSE finds them automatically."
                    else "Found: " + emulators.joinToString(", ") + ".\nECLIPSE picks one per system; change it in Settings → Emulators.")
            }
            item {
                Step("4", "Cover art", "Free cover art downloads automatically.")
                Spacer(Modifier.height(8.dp))
                SteamGridKey(hasSteamGridKey, onSteamGridKey)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    EclipseButton(if (sources.isEmpty()) "Skip for now" else "Done", onFinish, primary = sources.isNotEmpty())
                }
            }
        }
    }
}

@Composable
private fun Step(n: String, title: String, body: String) {
    val c = Eclipse.colors
    Column(Modifier.widthIn(max = 760.dp)) {
        Text("STEP $n", style = MaterialTheme.typography.labelMedium, color = c.accent)
        Text(title, style = MaterialTheme.typography.headlineMedium, color = c.text)
        Text(body, style = MaterialTheme.typography.bodyLarge, color = c.textDim)
    }
}
