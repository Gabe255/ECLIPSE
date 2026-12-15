package com.eclipse.launcher.feature.start

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import com.eclipse.launcher.core.design.grab
import com.eclipse.launcher.core.design.press
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.settings.EclipseSettings
import com.eclipse.launcher.core.settings.Presets

/** What the Start menu can do. */
class StartMenuActions(
    val search: () -> Unit, val addGames: () -> Unit, val pods: () -> Unit, val themes: () -> Unit,
    val settings: () -> Unit, val change: ((EclipseSettings) -> EclipseSettings) -> Unit,
    val status: () -> Unit = {},
)

/**
 * Cocoon-style Start menu: Start opens it from anywhere. Search, Add games, Presets (save, switch, delete
 * whole Home setups), Pods, Theme Studio, Settings. B or Start closes it.
 */
@Composable
fun StartMenu(settings: EclipseSettings, a: StartMenuActions, onClose: () -> Unit) {
    val c = Eclipse.colors
    var presetsOpen by remember { mutableStateOf(false) }
    BackHandler { if (presetsOpen) presetsOpen = false else onClose() }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).pointerInput(Unit) { detectTapGestures(onTap = { onClose() }) }) {
        Column(Modifier.fillMaxHeight().width(340.dp).padding(16.dp).clip(RoundedCornerShape(22.dp))
            .background(c.space.copy(alpha = 0.92f)).border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
            .pointerInput(Unit) { detectTapGestures { } }.padding(16.dp)) {
            Text(if (presetsOpen) "Presets" else "Start", style = MaterialTheme.typography.headlineSmall, color = c.text)
            Text(if (presetsOpen) "A: switch to it  ·  Y: delete" else "B or START closes", style = MaterialTheme.typography.labelMedium, color = c.textFaint,
                modifier = Modifier.padding(bottom = 12.dp))
            val first = remember(presetsOpen) { FocusRequester() }
            LaunchedEffect(presetsOpen) { first.grab() }
            if (!presetsOpen) {
                val items = listOf<Triple<String, String, () -> Unit>>(
                    Triple("⌕", "Search", { onClose(); a.search() }),
                    Triple("+", "Add games", { onClose(); a.addGames() }),
                    Triple("▣", "Presets", { presetsOpen = true }),
                    Triple("★", "Orbit", { onClose(); a.pods() }),
                    Triple("◐", "Theme Studio", { onClose(); a.themes() }),
                    Triple("◔", "Status", { onClose(); a.status() }),
                    Triple("⚙", "Settings", { onClose(); a.settings() }),
                )
                items.forEachIndexed { i, (g, label, go) -> MenuRow(g, label, null, if (i == 0) Modifier.focusRequester(first) else Modifier, onClick = go) }
            } else {
                val list = Presets.list(settings)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    item {
                        MenuRow("+", "Save current Home", "Layout, widgets, dock, wallpaper, colours, sounds", Modifier.focusRequester(first)) {
                            a.change { Presets.save(it, Presets.nextName(it)) }
                        }
                    }
                    items(list.size) { i ->
                        val p = list[i]
                        MenuRow("▣", p.name, java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(java.util.Date(p.savedAt)),
                            onY = { a.change { Presets.delete(it, p.name) } }) { a.change { Presets.apply(it, p) }; onClose() }
                    }
                    if (list.isEmpty()) item { Text("No presets yet. Save your Home as it is now, change things, and switch back any time.",
                        style = MaterialTheme.typography.bodyMedium, color = c.textDim, modifier = Modifier.padding(8.dp)) }
                }
            }
        }
    }
}

@Composable
private fun MenuRow(glyph: String, label: String, sub: String?, modifier: Modifier = Modifier, onY: (() -> Unit)? = null, onClick: () -> Unit) {
    val c = Eclipse.colors
    val src = remember { MutableInteractionSource() }
    val f by src.collectIsFocusedAsState()
    val sounds = com.eclipse.launcher.core.design.LocalUiSounds.current
    LaunchedEffect(f) { if (f) sounds?.play(com.eclipse.launcher.core.design.UiSounds.Kind.MOVE) }
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (f) c.accent.copy(alpha = 0.28f) else Color.Transparent)
        .onPreviewKeyEvent { e -> if (onY != null && e.type == KeyEventType.KeyDown && e.key == Key.ButtonY) { onY(); true } else false }
        .press(src) { sounds?.play(com.eclipse.launcher.core.design.UiSounds.Kind.SELECT); onClick() }
        .padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(glyph, style = MaterialTheme.typography.titleLarge, color = if (f) c.accent else c.textDim, modifier = Modifier.width(34.dp))
        Column {
            Text(label, style = MaterialTheme.typography.titleMedium, color = c.text)
            sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.textDim) }
        }
    }
}
