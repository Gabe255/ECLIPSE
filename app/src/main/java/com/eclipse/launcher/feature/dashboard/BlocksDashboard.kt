package com.eclipse.launcher.feature.dashboard

import com.eclipse.launcher.core.design.keepFocus
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.GameCover
import com.eclipse.launcher.core.design.HintBar
import com.eclipse.launcher.core.design.StatusCluster
import com.eclipse.launcher.core.design.Tile
import com.eclipse.launcher.core.library.SystemCatalog

private val Green = Color(0xFF3FA535)

/**
 * "Blocks": a practical, content-rich home in the spirit of modern Xbox consoles. "Jump back in" covers, a row of
 * coloured blocks (library, systems, favourites, stream…), then recently added. The focused game's art sits behind.
 */
object BlocksDashboard : DashboardPreset {
    override val id = "blocks"
    override val name = "Blocks"
    override val description = "Jump back in, coloured blocks and rows of games, like a modern Xbox home."

    @Composable
    override fun Render(state: DashboardState, actions: DashboardActions) {
        var bg by remember { mutableStateOf<GameEntity?>(state.featured) }
        val first = remember { FocusRequester() }
        LaunchedEffect(state.recentlyPlayed.isNotEmpty() || state.recentlyAdded.isNotEmpty()) { runCatching { first.requestFocus() } }
        val jump = state.recentlyPlayed.ifEmpty { state.recentlyAdded }
        val total = state.systems.sumOf { it.gameCount }
        Box(Modifier.fillMaxSize().background(Color(0xFF0E1012))) {
            GameBackdrop(bg, Modifier.fillMaxSize(), Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.25f), 0.45f to Color.Black.copy(alpha = 0.35f), 1f to Color(0xF20E1012)))
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(start = 40.dp, end = 32.dp, top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(34.dp).background(Color.White.copy(alpha = 0.15f), RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                        Text("E", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    }
                    Column(Modifier.padding(start = 12.dp)) {
                        Text("ECLIPSE", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text("$total games", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.7f))
                    }
                    Spacer(Modifier.weight(1f))
                    Tile(actions::openSearch, Modifier.size(width = 150.dp, height = 36.dp), radius = 6.dp, gap = 3.dp, lift = 1f, ring = Green) {
                        Row(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(androidx.compose.material.icons.Icons.Rounded.Search, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            Text("  Search", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        }
                    }
                    RoundIcon(androidx.compose.material.icons.Icons.Rounded.Settings, actions::openSettings, size = 38.dp)
                    Spacer(Modifier.width(12.dp))
                    StatusCluster()
                }
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(top = 96.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Section("Jump back in")
                        LazyRow(Modifier.keepFocus(), contentPadding = PaddingValues(horizontal = 46.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            itemsIndexed(jump, key = { _, g -> "j" + g.uri }) { i, g ->
                                GameSquare(g, 136.dp, { actions.launchGame(g.uri) }, { bg = g }, if (i == 0) Modifier.focusRequester(first) else Modifier)
                            }
                            if (jump.isEmpty()) item { Text(if (state.hasSources) "Play something and it shows up here." else "Add a game folder in Settings to start.", color = Color.White.copy(alpha = 0.8f), modifier = Modifier.padding(4.dp)) }
                        }
                    }
                    item {
                        val blocks = shortcuts(actions, com.eclipse.launcher.core.design.Eclipse.colors)
                        LazyRow(Modifier.keepFocus(), contentPadding = PaddingValues(horizontal = 46.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(blocks.take(2), key = { it.key }) { b -> Block(b.label, b.icon, b.color, 112.dp) { b.run() } }
                            items(state.recentlyAdded.filter { it.heroPath != null || it.coverPath != null }.take(3), key = { "w" + it.uri }) { g ->
                                WideBlock("New: ${g.title}", g) { actions.launchGame(g.uri) }
                            }
                            items(blocks.drop(2), key = { it.key }) { b -> Block(b.label, b.icon, b.color, 112.dp) { b.run() } }
                            items(state.systems, key = { "s" + it.system.id }) { t ->
                                Block("${t.system.name}\n${t.gameCount} games", null, t.system.tint, 112.dp) { actions.openSystem(t.system.id) }
                            }
                        }
                    }
                    if (state.favorites.isNotEmpty()) item { GameRow("Favorites", state.favorites, actions) { bg = it } }
                    if (state.recentlyAdded.isNotEmpty()) item { GameRow("Recently added", state.recentlyAdded, actions) { bg = it } }
                }
                HintBar(left = listOf("A" to "Open"), right = listOf("Y" to "Search", "START" to "Settings"))
            }
        }
    }

    @Composable
    private fun Section(t: String) = Text(t, style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = Color.White, modifier = Modifier.padding(start = 52.dp, bottom = 8.dp))

    @Composable
    private fun GameRow(title: String, games: List<GameEntity>, actions: DashboardActions, onFocus: (GameEntity) -> Unit) {
        Section(title)
        LazyRow(Modifier.keepFocus(), contentPadding = PaddingValues(horizontal = 46.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            items(games, key = { title + it.uri }) { g -> GameSquare(g, 136.dp, { actions.launchGame(g.uri) }, { onFocus(g) }) }
        }
    }

    @Composable
    private fun GameSquare(g: GameEntity, size: androidx.compose.ui.unit.Dp, onClick: () -> Unit, onFocus: () -> Unit, modifier: Modifier = Modifier) {
        Tile(onClick, modifier.size(size), radius = 4.dp, gap = 3.dp, lift = 1.04f, onFocused = onFocus, ring = Green, ringWidth = 3.dp) { f ->
            GameCover(g, SystemCatalog.byId(g.systemId), Modifier.fillMaxSize(), titleSize = 15.sp)
            if (f && g.coverPath != null) Text(g.title, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 10.dp, vertical = 6.dp))
        }
    }

    @Composable
    private fun Block(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, color: Color, size: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
        Tile(onClick, Modifier.size(size), radius = 4.dp, gap = 3.dp, lift = 1.04f, ring = Green, ringWidth = 3.dp) {
            Column(Modifier.fillMaxSize().background(color).padding(12.dp)) {
                if (icon != null) Icon(icon, null, tint = Color.White, modifier = Modifier.size(24.dp))
                Spacer(Modifier.weight(1f))
                Text(label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }

    @Composable
    private fun WideBlock(label: String, g: GameEntity, onClick: () -> Unit) {
        Tile(onClick, Modifier.size(width = 200.dp, height = 112.dp), radius = 4.dp, gap = 3.dp, lift = 1.04f, ring = Green, ringWidth = 3.dp) {
            Box(Modifier.fillMaxSize().background(Color(0xFF1E2A24))) {
                (g.heroPath ?: g.coverPath)?.let { coil.compose.AsyncImage(java.io.File(it), null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.75f))))
                Text(label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = Color.White, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.BottomStart).padding(10.dp))
            }
        }
    }
}
