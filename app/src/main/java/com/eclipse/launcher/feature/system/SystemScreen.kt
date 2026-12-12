package com.eclipse.launcher.feature.system

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.ActionPill
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.GameCover
import com.eclipse.launcher.core.design.HintBar
import com.eclipse.launcher.core.design.LocalEclipseColors
import com.eclipse.launcher.core.design.Tile
import com.eclipse.launcher.core.design.TopBar
import com.eclipse.launcher.core.design.eclipseColors
import com.eclipse.launcher.core.design.placeholderColor
import com.eclipse.launcher.core.design.relativeTime
import com.eclipse.launcher.core.input.LocalUiActions
import com.eclipse.launcher.core.input.UiAction
import com.eclipse.launcher.core.library.GameSystem

/** Which look a system's page uses. Like walking into that console's own menu, but drawn in ECLIPSE's style. */
enum class Environment { CINEMATIC, BRIGHT }

object Environments {
    /** Nintendo handhelds and hybrids get the bright, rounded grid; disc and home consoles get the dark cinematic page. */
    private val bright = setOf("gb", "gbc", "gba", "nds", "3ds", "switch", "wii")
    fun forSystem(system: GameSystem) = if (system.id in bright) Environment.BRIGHT else Environment.CINEMATIC
}

private enum class Filter(val label: String) { ALL("All games"), FAVORITES("Favorites"), RECENT("Recently played") }

/**
 * A system's own page with every game for that system. L1/R1 switch the filter, R3 switches between the cover row and
 * a grid, X opens details. Back returns to Home.
 */
@Composable
fun SystemScreen(
    system: GameSystem,
    games: List<GameEntity>,
    onPlay: (GameEntity) -> Unit,
    onDetails: (GameEntity) -> Unit,
    onFavorite: (GameEntity, Boolean) -> Unit,
    onBack: () -> Unit,
    intro: Boolean = false,
) {
    val env = Environments.forSystem(system)
    var introShowing by rememberSaveable { mutableStateOf(intro) }
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }
    var grid by rememberSaveable { mutableStateOf(env == Environment.BRIGHT) }
    var focusedUri by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = remember(games, filter) {
        when (filter) {
            Filter.ALL -> games
            Filter.FAVORITES -> games.filter { it.favorite }
            Filter.RECENT -> games.filter { it.lastPlayedAt != null }.sortedByDescending { it.lastPlayedAt }
        }
    }
    val focused = shown.firstOrNull { it.uri == focusedUri } ?: shown.firstOrNull()
    val current by rememberUpdatedState(focused)
    val ui = LocalUiActions.current
    LaunchedEffect(ui) {
        ui.collect {
            when (it) {
                UiAction.PAGE_LEFT -> filter = Filter.entries[(filter.ordinal + Filter.entries.size - 1) % Filter.entries.size]
                UiAction.PAGE_RIGHT -> filter = Filter.entries[(filter.ordinal + 1) % Filter.entries.size]
                UiAction.SWAP_LAYOUT -> grid = !grid
                UiAction.OPTIONS -> current?.let(onDetails)
                else -> {}
            }
        }
    }
    // Each environment brings its own palette, so every shared component below restyles itself.
    val palette = if (env == Environment.BRIGHT) eclipseColors(false, lerp(system.tint, Color.Black, 0.15f)) else eclipseColors(true, system.tint)
    CompositionLocalProvider(LocalEclipseColors provides palette) {
        val c = Eclipse.colors
        Box(Modifier.fillMaxSize().background(c.space)) {
            if (!grid && focused != null) Backdrop(focused, system)
            Column(Modifier.fillMaxSize()) {
                TopBar(
                    Filter.entries.map { it.label }, filter.ordinal, { filter = Filter.entries[it] },
                    leading = { Text(system.name.uppercase(), style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp), color = c.text) },
                )
                if (shown.isEmpty()) {
                    EmptyFilter(filter, Modifier.weight(1f))
                } else if (grid) {
                    GameGrid(shown, system, filter to introShowing, focusedUri, { focusedUri = it.uri }, onPlay, Modifier.weight(1f))
                } else {
                    Info(focused!!, system, onPlay, onDetails, onFavorite, Modifier.weight(1f).padding(start = 40.dp, top = 34.dp, end = 40.dp))
                    CoverRow(shown, system, filter to introShowing, focusedUri, { focusedUri = it.uri }, onPlay)
                }
                HintBar(
                    left = listOf("A" to "Play", "B" to "Back", "X" to "Details"),
                    right = listOf("L1 R1" to "Filter", "R3" to if (grid) "Row" else "Grid"),
                )
            }
            if (introShowing) SystemIntro(system, env) { introShowing = false }
        }
    }
}

/** Behind the cinematic page: the focused game's art (or its colour), faded into the page so text stays readable. */
@Composable
private fun Backdrop(game: GameEntity, system: GameSystem) {
    val c = Eclipse.colors
    Box(Modifier.fillMaxSize()) {
        if (game.coverPath != null) GameCover(game, system, Modifier.fillMaxSize().blur(24.dp))
        else {
            val col = remember(game.titleKey) { placeholderColor(system.tint, game.titleKey) }
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(lerp(col, Color.Black, 0.6f), col, lerp(col, Color.White, 0.35f)))))
        }
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to c.space.copy(alpha = 0.97f), 0.4f to c.space.copy(alpha = 0.8f), 0.78f to c.space.copy(alpha = 0.15f))))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to c.space.copy(alpha = 0.96f))))
    }
}

@Composable
private fun Info(game: GameEntity, system: GameSystem, onPlay: (GameEntity) -> Unit, onDetails: (GameEntity) -> Unit, onFavorite: (GameEntity, Boolean) -> Unit, modifier: Modifier) {
    val c = Eclipse.colors
    Column(modifier.widthIn(max = 560.dp)) {
        val played = relativeTime(game.lastPlayedAt)
        Text(if (played != null) "LAST PLAYED ${played.uppercase()}" else "NOT PLAYED FROM ECLIPSE YET", style = MaterialTheme.typography.labelMedium, color = c.textDim)
        Spacer(Modifier.height(6.dp))
        Text(game.title.uppercase(), style = MaterialTheme.typography.displayLarge.copy(fontSize = 54.sp, lineHeight = 54.sp), color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(8.dp))
        Text(
            listOfNotNull(game.region, game.fileName.substringAfterLast('.', "").uppercase().ifEmpty { null }, "${game.sizeBytes / 1_000_000} MB").joinToString("   ·   "),
            style = MaterialTheme.typography.bodyMedium, color = c.textDim,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ActionPill("Play", { onPlay(game) }, button = "A", primary = true)
            ActionPill("Details", { onDetails(game) }, button = "X")
            ActionPill(if (game.favorite) "★ Favorite" else "☆ Favorite", { onFavorite(game, !game.favorite) })
        }
    }
}

@Composable
private fun CoverRow(games: List<GameEntity>, system: GameSystem, filter: Any, focusedUri: String?, onFocus: (GameEntity) -> Unit, onPlay: (GameEntity) -> Unit) {
    val first = remember(filter) { FocusRequester() }
    val start = games.indexOfFirst { it.uri == focusedUri }.coerceAtLeast(0)
    LaunchedEffect(filter, games.isNotEmpty()) { runCatching { first.requestFocus() } }
    LazyRow(
        contentPadding = PaddingValues(start = 34.dp, end = 40.dp, top = 8.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
        state = androidx.compose.foundation.lazy.rememberLazyListState((start - 1).coerceAtLeast(0)),
    ) {
        itemsIndexed(games, key = { _, g -> g.uri }) { i, g ->
            val isFocused = g.uri == (focusedUri ?: games.first().uri)
            val w by animateDpAsState(if (isFocused) 150.dp else 122.dp, tween(Eclipse.motion.ms(160)), label = "w")
            Tile(
                { onPlay(g) },
                Modifier.size(width = w, height = w * 1.3f).let { if (i == start) it.focusRequester(first) else it },
                radius = 12.dp, lift = 1f, onFocused = { onFocus(g) },
            ) { GameCover(g, system, Modifier.fillMaxSize(), titleSize = if (isFocused) 19.sp else 16.sp) }
        }
    }
}

@Composable
private fun GameGrid(games: List<GameEntity>, system: GameSystem, filter: Any, focusedUri: String?, onFocus: (GameEntity) -> Unit, onPlay: (GameEntity) -> Unit, modifier: Modifier) {
    val c = Eclipse.colors
    val first = remember(filter) { FocusRequester() }
    val start = games.indexOfFirst { it.uri == focusedUri }.coerceAtLeast(0)
    LaunchedEffect(filter, games.isNotEmpty()) { runCatching { first.requestFocus() } }
    LazyVerticalGrid(
        GridCells.Adaptive(150.dp), modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 34.dp, end = 34.dp, top = 20.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        state = androidx.compose.foundation.lazy.grid.rememberLazyGridState(start),
    ) {
        itemsIndexed(games, key = { _, g -> g.uri }) { i, g ->
            Tile({ onPlay(g) }, Modifier.fillMaxWidth().let { if (i == start) it.focusRequester(first) else it }, radius = 16.dp, lift = 1.02f, onFocused = { onFocus(g) }) {
                Column(Modifier.background(c.surface).padding(8.dp)) {
                    GameCover(g, system, Modifier.fillMaxWidth().aspectRatio(1.25f).clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp)), titleSize = 16.sp)
                    Row(Modifier.padding(start = 4.dp, top = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(g.title, style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (g.favorite) Text("★", color = c.warning)
                    }
                    Text(relativeTime(g.lastPlayedAt)?.let { "Played $it" } ?: "Not played yet",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp), color = c.textDim, modifier = Modifier.padding(start = 4.dp, bottom = 2.dp))
                }
            }
        }
    }
}

@Composable
private fun EmptyFilter(filter: Filter, modifier: Modifier) {
    val c = Eclipse.colors
    Box(modifier.fillMaxWidth().padding(horizontal = 40.dp), contentAlignment = Alignment.CenterStart) {
        Text(
            when (filter) {
                Filter.ALL -> "No games for this system yet."
                Filter.FAVORITES -> "No favorites yet. Open a game and mark it as a favorite."
                Filter.RECENT -> "Nothing played from ECLIPSE yet."
            },
            style = MaterialTheme.typography.bodyLarge, color = c.textDim,
        )
    }
}
