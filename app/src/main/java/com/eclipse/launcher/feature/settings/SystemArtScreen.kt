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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import coil.compose.AsyncImage
import com.eclipse.launcher.EclipseApp
import com.eclipse.launcher.core.art.SystemArt
import com.eclipse.launcher.core.design.CosmicBackground
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.EclipseButton
import com.eclipse.launcher.core.design.Eyebrow
import com.eclipse.launcher.core.design.FocusCard
import com.eclipse.launcher.feature.dashboard.SystemArtImage
import com.eclipse.launcher.feature.dashboard.SystemTile
import kotlinx.coroutines.launch

/**
 * System art: pick the iiSU icon pack (downloaded only when chosen) to give
 * every system a proper picture at once, or set one system's picture from the device.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SystemArtScreen(systems: List<SystemTile>, onPickImage: ((ByteArray) -> Unit) -> Unit, onBack: () -> Unit) {
    val c = Eclipse.colors
    val art = (LocalContext.current.applicationContext as EclipseApp).systemArt
    val scope = rememberCoroutineScope()
    val version by art.version.collectAsState()
    var packs by remember { mutableStateOf<Result<List<SystemArt.Pack>>?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { packs = art.packs() }
    val doneFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(60); runCatching { doneFocus.requestFocus() } }
    val installed = remember(version) { art.installedPack() }

    CosmicBackground {
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 40.dp), verticalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(vertical = 28.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Eyebrow("Theme Studio")
                        Text("SYSTEM ART", style = MaterialTheme.typography.displayMedium, color = c.text)
                        Text(installed?.let { "Using: $it" } ?: "Using ECLIPSE's own art. Packs below are optional.", style = MaterialTheme.typography.bodyMedium, color = c.textDim)
                    }
                    if (installed != null) EclipseButton("Use ECLIPSE art", { art.clearAll(); status = "Back to ECLIPSE's own art." })
                    Spacer(Modifier.size(10.dp))
                    EclipseButton("Done", onBack, Modifier.focusRequester(doneFocus), primary = true)
                }
                status?.let { Text(it, style = MaterialTheme.typography.titleMedium, color = c.accent, modifier = Modifier.padding(top = 8.dp)) }
            }
            item {
                Eyebrow("Packs")
                Spacer(Modifier.height(8.dp))
                when (val p = packs) {
                    null -> Text("Loading packs…", style = MaterialTheme.typography.bodyLarge, color = c.textDim)
                    else -> p.fold({ list ->
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            for (pack in list) {
                                FocusCard(onClick = {
                                    if (busy) return@FocusCard
                                    busy = true; status = "Downloading ${pack.name}…"
                                    scope.launch {
                                        val r = art.install(pack) { i, n -> status = "Downloading ${pack.name}… ${i + 1} of $n" }
                                        status = r.fold({ "${pack.name}: $it systems updated." }, { it.message ?: "That pack couldn't be downloaded." })
                                        busy = false
                                    }
                                }, modifier = Modifier.size(width = 220.dp, height = 150.dp)) {
                                    Box(Modifier.fillMaxSize()) {
                                        AsyncImage(pack.thumbnail, pack.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f))))
                                        Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
                                            Text((if (installed?.startsWith(pack.name + " by") == true) "✓ " else "") + pack.name, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1)
                                            if (pack.authors.isNotEmpty()) Text("by " + pack.authors.joinToString(", "), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.75f), maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }, { e ->
                        Column {
                            Text(e.message ?: "Couldn't load the pack list.", style = MaterialTheme.typography.bodyLarge, color = c.textDim)
                            EclipseButton("Try again", { packs = null; scope.launch { packs = art.packs() } })
                        }
                    })
                }
                Text(SystemArt.CREDIT, style = MaterialTheme.typography.bodySmall, color = c.textFaint, modifier = Modifier.padding(top = 8.dp))
            }
            item { Eyebrow("Your systems  ·  A = use a picture from your device  ·  X = reset") }
            items(systems, key = { it.system.id }) { t ->
                FocusCard(onClick = { onPickImage { bytes -> art.setCustom(t.system.id, bytes); status = "${t.system.name}: picture set." } },
                    modifier = Modifier.size(width = 520.dp, height = 96.dp)
                        .then(Modifier.onX { art.clear(t.system.id); status = "${t.system.name}: reset." })) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val own = remember(version) { art.file(t.system.id)?.absolutePath }
                        SystemArtImage(t.copy(art = own, artVersion = version), Modifier.size(width = 170.dp, height = 96.dp), nameSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp))
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            Text(t.system.name, style = MaterialTheme.typography.titleMedium, color = c.text)
                            Text(if (own != null) "Has its own picture" else "Uses game art", style = MaterialTheme.typography.bodyMedium, color = c.textDim)
                        }
                    }
                }
            }
        }
    }
}

/** Y button (the item-menu button) on a focused item. */
private fun Modifier.onX(action: () -> Unit) = this.onPreviewKeyEvent { e ->
    if (e.key == Key.ButtonY || e.key == Key.Y) { if (e.type == KeyEventType.KeyUp) action(); true } else false
}
