package com.eclipse.launcher.feature.library

import com.eclipse.launcher.core.design.grab
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import com.eclipse.launcher.core.apps.AppEntry
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.AppIcon
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.GameCover
import com.eclipse.launcher.core.design.HintBar
import com.eclipse.launcher.core.design.Tile
import com.eclipse.launcher.core.library.SystemCatalog
import com.eclipse.launcher.feature.dashboard.SystemTile

/** Sections of the library page. Used by every home style's "My games & apps" button and the Stream shortcut. */
enum class LibrarySection(val label: String, val icon: ImageVector) {
    GAMES("Games", Icons.Rounded.List), SYSTEMS("Systems", Icons.Rounded.Home), FAVORITES("Favorites", Icons.Rounded.Favorite),
    HISTORY("Play history", Icons.Rounded.Refresh), ADDED("Recently added", Icons.Rounded.DateRange),
    STREAM("Stream", Icons.Rounded.PlayArrow), APPS("Apps", Icons.Rounded.Star)
}

/** "My games & apps": a side menu of sections with counts and a grid on the right. */
@Composable
fun LibraryScreen(
    start: LibrarySection,
    games: List<GameEntity>,
    systems: List<SystemTile>,
    streamApps: List<AppEntry>,
    apps: List<AppEntry>,
    onGame: (GameEntity) -> Unit,
    onSystem: (String) -> Unit,
    onApp: (String) -> Unit,
    onSearch: () -> Unit,
) {
    val c = Eclipse.colors
    var section by rememberSaveable { mutableStateOf(start) }
    val list: List<GameEntity> = remember(games, section) {
        when (section) {
            LibrarySection.GAMES -> games
            LibrarySection.FAVORITES -> games.filter { it.favorite }
            LibrarySection.HISTORY -> games.filter { it.lastPlayedAt != null }.sortedByDescending { it.lastPlayedAt }
            LibrarySection.ADDED -> games.sortedByDescending { it.addedAt }.take(60)
            else -> emptyList()
        }
    }
    fun count(s: LibrarySection) = when (s) {
        LibrarySection.GAMES -> games.size; LibrarySection.SYSTEMS -> systems.size; LibrarySection.FAVORITES -> games.count { it.favorite }
        LibrarySection.HISTORY -> games.count { it.lastPlayedAt != null }; LibrarySection.ADDED -> minOf(60, games.size)
        LibrarySection.STREAM -> streamApps.size; LibrarySection.APPS -> apps.size
    }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.grab() }
    Row(Modifier.fillMaxSize().background(c.void)) {
        Column(Modifier.width(300.dp).fillMaxHeight().background(c.space).padding(horizontal = 18.dp, vertical = 26.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("My games & apps", style = MaterialTheme.typography.titleLarge, color = c.text, modifier = Modifier.padding(start = 10.dp, bottom = 12.dp))
            NavItem("Search", Icons.Rounded.Search, null, false, onSearch)
            Spacer(Modifier.height(8.dp))
            for (s in LibrarySection.entries) {
                NavItem(s.label, s.icon, count(s), s == section, { section = s }, if (s == start) Modifier.focusRequester(first) else Modifier)
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Text(section.label, style = MaterialTheme.typography.headlineMedium, color = c.text, modifier = Modifier.padding(start = 36.dp, top = 28.dp, bottom = 8.dp))
            val empty = when (section) {
                LibrarySection.SYSTEMS -> systems.isEmpty(); LibrarySection.STREAM -> streamApps.isEmpty(); LibrarySection.APPS -> apps.isEmpty(); else -> list.isEmpty()
            }
            if (empty) Text(when (section) {
                LibrarySection.FAVORITES -> "No favorites yet. Press Y on a game and choose Add to favorites."
                LibrarySection.HISTORY -> "Games you play from ECLIPSE show up here."
                LibrarySection.STREAM -> "No streaming apps installed (PS Remote Play, Chiaki, PXPlay, Xbox, Moonlight, Steam Link…)."
                else -> "Nothing here yet."
            }, style = MaterialTheme.typography.bodyLarge, color = c.textDim, modifier = Modifier.padding(start = 36.dp))
            LazyVerticalGrid(GridCells.Adaptive(150.dp), Modifier.weight(1f), contentPadding = PaddingValues(start = 30.dp, end = 30.dp, top = 8.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when (section) {
                    LibrarySection.SYSTEMS -> items(systems, key = { it.system.id }) { t ->
                        Tile({ onSystem(t.system.id) }, Modifier.fillMaxWidth().aspectRatio(1.3f), radius = 8.dp, gap = 3.dp) {
                            Column(Modifier.fillMaxSize().background(t.system.tint).padding(12.dp)) {
                                Text(t.system.short, style = com.eclipse.launcher.core.design.CardTitle.copy(fontSize = 22.sp), color = Color.White)
                                Spacer(Modifier.weight(1f))
                                Text("${t.system.name}\n${t.gameCount} games", style = MaterialTheme.typography.bodyMedium, color = Color.White, maxLines = 2)
                            }
                        }
                    }
                    LibrarySection.STREAM, LibrarySection.APPS -> items(if (section == LibrarySection.STREAM) streamApps else apps, key = { it.packageName }) { a ->
                        Tile({ onApp(a.packageName) }, Modifier.fillMaxWidth().aspectRatio(1f), radius = 8.dp, gap = 3.dp) {
                            Column(Modifier.fillMaxSize().background(c.surface).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                AppIcon(a.packageName, Modifier.size(64.dp))
                                Spacer(Modifier.weight(1f))
                                Text(a.label, style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    else -> items(list, key = { it.uri }) { g ->
                        Tile({ onGame(g) }, Modifier.fillMaxWidth().aspectRatio(0.78f), radius = 8.dp, gap = 3.dp) {
                            GameCover(g, SystemCatalog.byId(g.systemId), Modifier.fillMaxSize(), titleSize = 15.sp)
                        }
                    }
                }
            }
            HintBar(left = listOf("A" to "Open", "B" to "Back"))
        }
    }
}

@Composable
private fun NavItem(label: String, icon: ImageVector, count: Int?, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Eclipse.colors
    Tile(onClick, modifier.fillMaxWidth().height(50.dp), radius = 8.dp, gap = 2.dp, lift = 1f) { f ->
        Row(Modifier.fillMaxSize().background(if (selected || f) c.surfaceHigh else Color.Transparent).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = c.textDim, modifier = Modifier.size(22.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.padding(start = 14.dp).weight(1f))
            count?.let { Text("$it", style = MaterialTheme.typography.titleMedium, color = c.textDim) }
            if (selected) Box(Modifier.padding(start = 10.dp).size(width = 4.dp, height = 26.dp).background(c.accent))
        }
    }
}
