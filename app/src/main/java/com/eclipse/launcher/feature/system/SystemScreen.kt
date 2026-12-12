package com.eclipse.launcher.feature.system

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.CosmicBackground
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.EclipseButton
import com.eclipse.launcher.core.design.Eyebrow
import com.eclipse.launcher.core.design.FocusCard
import com.eclipse.launcher.core.design.HintChip
import com.eclipse.launcher.core.design.SystemPlanet
import com.eclipse.launcher.core.library.GameSystem

/**
 * A system's own space: its planet and identity on the left, the game list in the middle, and the
 * focused game's details with Play on the right.
 */
@Composable
fun SystemScreen(
    system: GameSystem,
    games: List<GameEntity>,
    onPlay: (GameEntity) -> Unit,
    onDetails: (GameEntity) -> Unit,
    onBack: () -> Unit,
) {
    val c = Eclipse.colors
    var focused by remember(games) { mutableStateOf(games.firstOrNull()) }
    val firstItem = remember { FocusRequester() }
    LaunchedEffect(games.isNotEmpty()) { if (games.isNotEmpty()) runCatching { firstItem.requestFocus() } }

    CosmicBackground(tint = system.tint) {
        Row(Modifier.fillMaxSize().padding(horizontal = 36.dp, vertical = 28.dp)) {
            Column(Modifier.width(240.dp).fillMaxHeight()) {
                SystemPlanet(system, Modifier.size(200.dp), showLabel = false)
                Eyebrow("${system.maker} · ${system.year}")
                Text(system.name.uppercase(), style = MaterialTheme.typography.headlineMedium, color = c.text)
                Text("${games.size} ${if (games.size == 1) "game" else "games"}", style = MaterialTheme.typography.bodyMedium, color = c.textDim)
                Spacer(Modifier.weight(1f))
                EclipseButton("Back", onBack)
            }
            Spacer(Modifier.width(24.dp))
            LazyColumn(
                Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 12.dp, horizontal = 8.dp),
            ) {
                items(games, key = { it.uri }) { g ->
                    val mod = Modifier.fillMaxWidth().height(58.dp)
                        .onFocusChanged { if (it.isFocused) focused = g }
                        .let { if (g == games.first()) it.focusRequester(firstItem) else it }
                    FocusCard(onClick = { onPlay(g) }, modifier = mod, shape = RoundedCornerShape(14.dp), focusScale = 1.02f) { f ->
                        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(if (f) c.accent else system.tint.copy(alpha = 0.6f)))
                            Spacer(Modifier.width(14.dp))
                            Text(g.title, style = MaterialTheme.typography.titleMedium, color = if (f) c.text else c.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            if (g.favorite) Text("★", color = c.warning)
                            g.region?.let { Text("  $it", style = MaterialTheme.typography.labelMedium, color = c.textFaint) }
                        }
                    }
                }
            }
            Spacer(Modifier.width(24.dp))
            Column(Modifier.width(280.dp).fillMaxHeight()) {
                val g = focused
                if (g != null) {
                    Eyebrow("Selected")
                    Text(g.title, style = MaterialTheme.typography.titleLarge, color = c.text, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(8.dp))
                    Text(g.fileName, style = MaterialTheme.typography.bodyMedium, color = c.textFaint, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (g.lastPlayedAt == null) "Not played from ECLIPSE yet" else "Launched ${g.launchCount}× from ECLIPSE",
                        style = MaterialTheme.typography.bodyMedium, color = c.textDim,
                    )
                    Spacer(Modifier.weight(1f))
                    EclipseButton("Play", { onPlay(g) }, Modifier.fillMaxWidth(), primary = true)
                    Spacer(Modifier.height(10.dp))
                    EclipseButton("Details", { onDetails(g) }, Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { HintChip("A", "Play"); HintChip("B", "Back") }
            }
        }
    }
}
