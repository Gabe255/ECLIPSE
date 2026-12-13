package com.eclipse.launcher.feature.dashboard

import com.eclipse.launcher.core.design.keepFocus
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.unit.sp
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.GameCover
import com.eclipse.launcher.core.design.HintBar
import com.eclipse.launcher.core.design.StatusCluster
import com.eclipse.launcher.core.design.Tile
import com.eclipse.launcher.core.design.playTimeText
import com.eclipse.launcher.core.design.relativeTime
import com.eclipse.launcher.core.input.LocalUiActions
import com.eclipse.launcher.core.input.UiAction
import com.eclipse.launcher.core.library.SystemCatalog

/**
 * "Cinema": a cinematic home in the spirit of modern PlayStation consoles. A compact row of square tiles at the top
 * (the focused one grows and shows its name), the focused game's art filling the screen, its title large at the lower
 * left, and a row of cards for that game along the bottom. Games / Apps tabs on L1/R1.
 */
object CinemaDashboard : DashboardPreset {
    override val id = "cinema"
    override val name = "Cinema"
    override val description = "Big art, a row of game tiles on top and cards below, like a modern PlayStation home."

    @Composable
    override fun Render(state: DashboardState, actions: DashboardActions) {
        val c = Eclipse.colors
        var tab by rememberSaveable { mutableStateOf(0) }
        val ui = LocalUiActions.current
        LaunchedEffect(ui) { ui.collect { if (it == UiAction.PAGE_LEFT || it == UiAction.PAGE_RIGHT) tab = 1 - tab } }
        // One row, grouped: the game you were playing, then one tile per system. A system's own games show
        // in the card row below when it has focus, so games never pile up from every system into one strip.
        val items: List<HomeItem> = if (tab == 0)
            listOfNotNull(state.continuePlaying?.let { HomeItem.Game(it) }) + state.systems.map { HomeItem.System(it) } + shortcuts(actions, c).take(1)
        else state.streamApps.map { a -> HomeItem.Shortcut("a:" + a.packageName, a.label, androidx.compose.material.icons.Icons.Rounded.PlayArrow, Color(0xFF3A3F55)) { actions.launchApp(a.packageName) } } +
            shortcuts(actions, c).drop(1)
        var focusedKey by rememberSaveable(tab) { mutableStateOf(items.firstOrNull()?.key) }
        val focused = items.firstOrNull { it.key == focusedKey } ?: items.firstOrNull()
        val game = (focused as? HomeItem.Game)?.game ?: (focused as? HomeItem.System)?.tile?.face
        Box(Modifier.fillMaxSize().background(Color(0xFF05060C))) {
            GameBackdrop(game, Modifier.fillMaxSize(), Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.55f), 0.3f to Color.Transparent, 0.62f to Color.Black.copy(alpha = 0.35f), 1f to Color.Black.copy(alpha = 0.9f)))
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.55f), 0.55f to Color.Transparent)))
            Column(Modifier.fillMaxSize()) {
                // Top: tabs, search, settings, clock
                Row(Modifier.fillMaxWidth().padding(start = 44.dp, end = 36.dp, top = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                    for ((i, t) in listOf("Games", "Apps").withIndex()) {
                        Text(t, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 19.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = if (i == tab) Color.White else Color.White.copy(alpha = 0.5f),
                            modifier = Modifier.padding(end = 28.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    RoundIcon(androidx.compose.material.icons.Icons.Rounded.Search, actions::openSearch, size = 36.dp)
                    RoundIcon(androidx.compose.material.icons.Icons.Rounded.Settings, actions::openSettings, size = 36.dp)
                    Spacer(Modifier.width(14.dp))
                    StatusCluster()
                }
                TileRow(items, focusedKey, { focusedKey = it.key }, actions, tab)
                Spacer(Modifier.weight(1f))
                // Focused item's title and info, large, lower left
                Column(Modifier.padding(start = 48.dp, end = 48.dp).widthIn(max = 720.dp)) {
                    when (focused) {
                        is HomeItem.Game -> {
                            val g = focused.game
                            Text(listOfNotNull(SystemCatalog.byId(g.systemId)?.name, relativeTime(g.lastPlayedAt)?.let { "played $it" }, playTimeText(g.playSeconds)).joinToString("  |  "),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = Color.White.copy(alpha = 0.85f))
                            GameTitle(g, g.title, MaterialTheme.typography.displayLarge.copy(fontSize = 42.sp, lineHeight = 44.sp), Color.White)
                            g.description?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.8f), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp)) }
                        }
                        is HomeItem.System -> {
                            Text("${focused.tile.gameCount} games  |  ${focused.tile.system.maker}, ${focused.tile.system.year}", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.85f))
                            Text(focused.tile.system.name, style = MaterialTheme.typography.displayLarge.copy(fontSize = 50.sp), color = Color.White)
                        }
                        is HomeItem.Shortcut -> Text(focused.label, style = MaterialTheme.typography.displayLarge.copy(fontSize = 50.sp), color = Color.White)
                        null -> Text(if (state.hasSources) "No games yet" else "Add a game folder in Settings", style = MaterialTheme.typography.displayMedium, color = Color.White)
                    }
                }
                Spacer(Modifier.height(16.dp))
                // Bottom cards: actions for the focused game, or the focused system's games
                val sys = (focused as? HomeItem.System)?.tile?.system
                if (sys != null) {
                    val list by remember(sys.id) { actions.gamesFor(sys.id) }.collectAsState(initial = emptyList())
                    Text("${sys.name} games", style = MaterialTheme.typography.titleSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.padding(start = 86.dp, bottom = 8.dp))
                    LazyRow(Modifier.keepFocus(), contentPadding = PaddingValues(start = 82.dp, end = 40.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(list.take(12), key = { it.uri }) { g -> Card(g.title, g, false) { actions.openGame(g.uri) } }
                        item(key = "all") { Card("All ${list.size} games", null, false, sys.tint) { actions.openSystem(sys.id) } }
                    }
                } else if (game != null) {
                    Text("For this game", style = MaterialTheme.typography.titleSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.padding(start = 86.dp, bottom = 8.dp))
                    Row(Modifier.padding(start = 82.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Card("Play", game, true) { actions.launchGame(game.uri) }
                        Card("Details", game, false) { actions.openGame(game.uri) }
                        Card(if (game.favorite) "Favorite ★" else "Add to favorites", null, false) { actions.toggleFavorite(game.uri, !game.favorite) }
                        Card("All ${SystemCatalog.byId(game.systemId)?.short ?: ""} games", null, false, SystemCatalog.byId(game.systemId)?.tint) { actions.openSystem(game.systemId) }
                    }
                }
                HintBar(left = listOf("A" to "Open"), right = listOf("L1 R1" to "Games / Apps", "START" to "Settings"), modifier = Modifier.padding(top = 6.dp))
            }
        }
    }

    @Composable
    private fun TileRow(items: List<HomeItem>, focusedKey: String?, onFocus: (HomeItem) -> Unit, actions: DashboardActions, tab: Int) {
        val first = remember(tab) { FocusRequester() }
        val start = items.indexOfFirst { it.key == focusedKey }.coerceAtLeast(0)
        LaunchedEffect(tab, items.isNotEmpty()) { runCatching { first.requestFocus() } }
        LazyRow(contentPadding = PaddingValues(start = 26.dp, end = 40.dp, top = 14.dp), horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.Top, state = androidx.compose.foundation.lazy.rememberLazyListState((start - 1).coerceAtLeast(0)), modifier = Modifier.keepFocus()) {
            itemsIndexed(items, key = { _, it -> it.key }) { i, item ->
                val isF = item.key == (focusedKey ?: items.first().key)
                val s by animateDpAsState(if (isF) 86.dp else 54.dp, tween(Eclipse.motion.ms(150)), label = "s")
                Row(verticalAlignment = Alignment.Top) {
                    Tile({ item.open(actions) }, Modifier.size(s).let { if (i == start) it.focusRequester(first) else it }, radius = 10.dp, gap = 3.dp, lift = 1f,
                        onFocused = { onFocus(item) }, ring = Color.White.copy(alpha = 0.75f), ringWidth = 1.5.dp) {
                        ItemFace(item)
                    }
                    if (isF) Text(item.label, style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        // Takes no width in the row, so the next tiles stay close; it sits below them like on the console.
                        modifier = Modifier.layout { m, c ->
                            val p = m.measure(c.copy(minWidth = 0, maxWidth = 420.dp.roundToPx()))
                            layout(0, p.height) { p.place(10.dp.roundToPx(), (s - 22.dp).roundToPx()) }
                        })
                }
            }
        }
    }

    /** A wide card like the console's bottom row: a picture (screenshot or cover) with its name at the bottom left. */
    @Composable
    private fun Card(title: String, game: com.eclipse.launcher.core.data.GameEntity?, screenshot: Boolean, tint: Color? = null, onClick: () -> Unit) {
        Tile(onClick, Modifier.size(width = 186.dp, height = 104.dp), radius = 6.dp, gap = 3.dp, lift = 1.03f, ring = Color.White.copy(alpha = 0.8f), ringWidth = 1.5.dp) {
            Box(Modifier.fillMaxSize().background(tint ?: Color(0xFF2B2F3A))) {
                val path = if (screenshot) game?.heroPath ?: game?.coverPath else game?.coverPath
                if (path != null) coil.compose.AsyncImage(java.io.File(path), null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.75f))))
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = Color.White,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.BottomStart).padding(10.dp))
            }
        }
    }
}

/** A system, game or shortcut drawn as a square tile. Used by every home style. */
@Composable
fun ItemFace(item: HomeItem, round: Boolean = false) {
    when (item) {
        is HomeItem.Game -> GameCover(item.game, SystemCatalog.byId(item.game.systemId), Modifier.fillMaxSize(), titleSize = 13.sp)
        is HomeItem.System -> SystemArtImage(item.tile, Modifier.fillMaxSize(), nameSize = if (round) 12.sp else 15.sp)
        is HomeItem.Shortcut -> Box(Modifier.fillMaxSize().background(item.color), contentAlignment = Alignment.Center) {
            Icon(item.icon, item.label, tint = Color.White, modifier = Modifier.size(34.dp))
        }
    }
}

@Composable
fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, tint: Color = Color.White, size: androidx.compose.ui.unit.Dp = 46.dp) {
    Tile(onClick, Modifier.padding(horizontal = 4.dp).size(size), radius = size / 2 - 3.dp, gap = 3.dp, lift = 1.05f) {
        Box(Modifier.fillMaxSize().background(tint.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.5f)) }
    }
}
