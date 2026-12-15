package com.eclipse.launcher.feature.system

import com.eclipse.launcher.core.design.grab
import com.eclipse.launcher.core.design.keepFocus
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.input.pointer.pointerInput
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

private enum class Sort(val label: String) { AZ("A–Z"), RECENT("Last played"), MOST("Most played"), ADDED("Recently added") }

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
    introSound: Boolean = false,
    onHide: (GameEntity) -> Unit = {},
    emulators: List<com.eclipse.launcher.core.launch.InstalledEmulator> = emptyList(),
    onLaunchWith: (GameEntity, String) -> Unit = { _, _ -> },
    onSetEmulator: (GameEntity, String?) -> Unit = { _, _ -> },
    onRefreshArt: (GameEntity) -> Unit = {},
    onChangeArt: (GameEntity) -> Unit = {},
    consolePages: Boolean = true,
    onFocusedGame: (GameEntity?) -> Unit = {},
    twoScreens: Boolean = false,
    /** Two screens: where to put the bottom half of a console page (null clears it). */
    onConsoleBottom: ((@Composable () -> Unit)?) -> Unit = {},
) {
    val env = Environments.forSystem(system)
    val skin = if (consolePages) ConsoleSkin.forSystem(system.id) else null
    var introShowing by rememberSaveable { mutableStateOf(intro) }
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }
    var grid by rememberSaveable { mutableStateOf(env == Environment.BRIGHT) }
    /** Grid tile width: L3 and pinching change it. */
    var tileDp by rememberSaveable { mutableStateOf(150) }
    var focusedUri by rememberSaveable { mutableStateOf<String?>(null) }
    var sort by rememberSaveable { mutableStateOf(Sort.AZ) }
    var menuFor by remember { mutableStateOf<GameEntity?>(null) }
    val shown = remember(games, filter, sort) {
        val list = when (filter) {
            Filter.ALL -> games
            Filter.FAVORITES -> games.filter { it.favorite }
            Filter.RECENT -> games.filter { it.lastPlayedAt != null }
        }
        when (sort) {
            Sort.AZ -> if (filter == Filter.RECENT) list.sortedByDescending { it.lastPlayedAt } else list
            Sort.RECENT -> list.sortedWith(compareByDescending<GameEntity> { it.lastPlayedAt ?: 0 }.thenBy { it.titleKey })
            Sort.MOST -> list.sortedWith(compareByDescending<GameEntity> { it.playSeconds }.thenByDescending { it.launchCount }.thenBy { it.titleKey })
            Sort.ADDED -> list.sortedByDescending { it.addedAt }
        }
    }
    val focused = shown.firstOrNull { it.uri == focusedUri } ?: shown.firstOrNull()
    val current by rememberUpdatedState(focused)
    LaunchedEffect(focused?.uri, focused?.favorite, focused?.coverPath) { onFocusedGame(focused) }
    val ui = LocalUiActions.current
    LaunchedEffect(ui) {
        ui.collect {
            when (it) {
                UiAction.PAGE_LEFT -> filter = Filter.entries[(filter.ordinal + Filter.entries.size - 1) % Filter.entries.size]
                UiAction.PAGE_RIGHT -> filter = Filter.entries[(filter.ordinal + 1) % Filter.entries.size]
                // L3 changes rows: one row → grid → smaller grid → one row
                UiAction.SWAP_LAYOUT -> when {
                    !grid -> { grid = true; tileDp = 150 }
                    tileDp > 115 -> tileDp = 110
                    else -> { grid = false; tileDp = 150 }
                }
                UiAction.SORT -> sort = Sort.entries[(sort.ordinal + 1) % Sort.entries.size]
                UiAction.OPTIONS -> if (menuFor == null) menuFor = current
                UiAction.FAVORITE -> current?.let { g -> if (!g.uri.startsWith("app:")) onFavorite(g, !g.favorite) }
                else -> {}
            }
        }
    }
    // Each environment brings its own palette, so every shared component below restyles itself.
    val palette = if (env == Environment.BRIGHT) eclipseColors(false, lerp(system.tint, Color.Black, 0.15f)) else eclipseColors(true, system.tint)
    CompositionLocalProvider(LocalEclipseColors provides palette) {
        val c = Eclipse.colors
        Box(Modifier.fillMaxSize().background(c.space)) {
            if (skin != null && shown.isNotEmpty()) {
                // Konsoru-style: this console's own kind of menu
                Column(Modifier.fillMaxSize()) {
                    val props = SkinProps(shown, system, focusedUri ?: focused?.uri, { focusedUri = it.uri }, onPlay,
                        Filter.entries.map { it.label }, filter.ordinal, { filter = Filter.entries[it] }, onBack,
                        { sort = Sort.entries[(sort.ordinal + 1) % Sort.entries.size] }, sort.label, active = !introShowing && menuFor == null)
                    // Two screens: this screen draws the top half and the second screen the bottom, like the real handheld
                    val split = twoScreens && skin.split
                    SideEffect { onConsoleBottom(if (split) ({ CompositionLocalProvider(LocalConsolePart provides ConsolePart.BOTTOM) { ConsolePage(skin, props) } }) else null) }
                    DisposableEffect(Unit) { onDispose { onConsoleBottom(null) } }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        CompositionLocalProvider(LocalConsolePart provides if (split) ConsolePart.TOP else ConsolePart.WHOLE) { ConsolePage(skin, props) }
                    }
                    // Button prompts on a dark strip, so they read on every console's colours (menus copied to a T have none, like the real thing)
                    if (!skin.fullScreen) CompositionLocalProvider(LocalEclipseColors provides eclipseColors(true, system.tint)) {
                        HintBar(
                            left = listOf("A" to "Play", "B" to "Back", "Y" to "Options", "RB" to "Favorite"),
                            right = listOf("LB" to "Filter", "SELECT" to "Sort", "L2 R2" to "Console"),
                            modifier = Modifier.background(Color(0xFF0B0B10)),
                        )
                    }
                }
            } else Box(Modifier.fillMaxSize()) {
                if (!grid && focused != null) Backdrop(focused, system)
            }
            if (skin == null || shown.isEmpty()) Column(Modifier.fillMaxSize()) {
                TopBar(
                    Filter.entries.map { it.label }, filter.ordinal, { filter = Filter.entries[it] },
                    leading = { Text(system.name.uppercase(), style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp), color = c.text) },
                )
                if (shown.isEmpty()) {
                    EmptyFilter(filter, Modifier.weight(1f))
                } else if (grid) {
                    GameGrid(shown, system, Triple(filter, sort, introShowing to menuFor), focusedUri, { focusedUri = it.uri }, onPlay,
                        Modifier.weight(1f).pointerInput(Unit) {
                            // Pinch to zoom the grid
                            awaitEachGesture {
                                var zoom = 1f
                                do {
                                    val ev = awaitPointerEvent()
                                    if (ev.changes.size >= 2) zoom *= ev.calculateZoom()
                                } while (ev.changes.any { it.pressed })
                                if (zoom > 1.15f) tileDp = (tileDp + 40).coerceAtMost(230) else if (zoom < 0.87f) tileDp = (tileDp - 40).coerceAtLeast(100)
                            }
                        }, tileDp)
                } else {
                    Info(focused!!, system, onPlay, onDetails, onFavorite, Modifier.weight(1f).padding(start = 40.dp, top = 34.dp, end = 40.dp))
                    CoverRow(shown, system, Triple(filter, sort, introShowing to menuFor), focusedUri, { focusedUri = it.uri }, onPlay)
                }
                HintBar(
                    left = listOf("A" to "Play", "B" to "Back", "Y" to "Options", "RB" to "Favorite"),
                    right = listOf("LB" to "Filter", "SELECT" to "Sort: ${sort.label}", "L3" to "Rows"),
                )
            }
            menuFor?.let { g ->
                val live = games.firstOrNull { it.uri == g.uri } ?: g
                GameMenu(live, emulators, onClose = { menuFor = null },
                    onPlay = { menuFor = null; onPlay(live) }, onDetails = { menuFor = null; onDetails(live) },
                    onFavorite = { onFavorite(live, !live.favorite) }, onHide = { menuFor = null; onHide(live) },
                    onLaunchWith = { id -> menuFor = null; onLaunchWith(live, id) }, onSetEmulator = { id -> onSetEmulator(live, id) },
                    onRefreshArt = { menuFor = null; onRefreshArt(live) }, onChangeArt = { menuFor = null; onChangeArt(live) })
            }
            if (introShowing) SystemIntro(system, env, sound = introSound) { introShowing = false }
        }
    }
}

/** Behind the cinematic page: the focused game's art (or its colour), faded into the page so text stays readable. */
@Composable
private fun Backdrop(game: GameEntity, system: GameSystem) {
    val c = Eclipse.colors
    Box(Modifier.fillMaxSize()) {
        if (game.heroPath != null) coil.compose.AsyncImage(java.io.File(game.heroPath), null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else if (game.coverPath != null) GameCover(game, system, Modifier.fillMaxSize().blur(24.dp))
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
            listOfNotNull(com.eclipse.launcher.core.design.playTimeText(game.playSeconds)?.let { "$it played" }, game.region, game.fileName.substringAfterLast('.', "").uppercase().ifEmpty { null }, "${game.sizeBytes / 1_000_000} MB").joinToString("   ·   "),
            style = MaterialTheme.typography.bodyMedium, color = c.textDim,
        )
        game.description?.let {
            Text(listOfNotNull(game.releaseYear?.toString(), game.genre).joinToString(" · ").let { m -> if (m.isEmpty()) it else "$m — $it" },
                style = MaterialTheme.typography.bodyMedium, color = c.text.copy(alpha = 0.8f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ActionPill("Play", { onPlay(game) }, button = "A", primary = true)
            ActionPill("Details", { onDetails(game) })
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
        modifier = Modifier.keepFocus(),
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
private fun GameGrid(games: List<GameEntity>, system: GameSystem, filter: Any, focusedUri: String?, onFocus: (GameEntity) -> Unit, onPlay: (GameEntity) -> Unit, modifier: Modifier, tileDp: Int = 150) {
    val c = Eclipse.colors
    val first = remember(filter) { FocusRequester() }
    val start = games.indexOfFirst { it.uri == focusedUri }.coerceAtLeast(0)
    LaunchedEffect(filter, games.isNotEmpty()) { runCatching { first.requestFocus() } }
    LazyVerticalGrid(
        GridCells.Adaptive(tileDp.dp), modifier.fillMaxWidth().keepFocus(),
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

/**
 * The game menu (Y), like Cocoon's: play, favourite, launch with a different emulator once or make it this game's
 * default, look for art again, details, hide. Back closes it (or goes back from the emulator list).
 */
@Composable
private fun GameMenu(
    game: GameEntity, emulators: List<com.eclipse.launcher.core.launch.InstalledEmulator>, onClose: () -> Unit, onPlay: () -> Unit, onDetails: () -> Unit,
    onFavorite: () -> Unit, onHide: () -> Unit, onLaunchWith: (String) -> Unit, onSetEmulator: (String?) -> Unit, onRefreshArt: () -> Unit, onChangeArt: () -> Unit = {},
) {
    val c = Eclipse.colors
    val app = game.uri.startsWith("app:")
    var page by remember { mutableStateOf(0) } // 0 = main, 1 = launch with, 2 = default emulator
    val first = remember(page) { FocusRequester() }
    androidx.activity.compose.BackHandler { if (page != 0) page = 0 else onClose() }
    LaunchedEffect(page) { first.grab() }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.CenterEnd) {
        Column(Modifier.padding(28.dp).widthIn(min = 320.dp, max = 360.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp)).background(c.surface).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(when (page) { 1 -> "Launch with…"; 2 -> "Always open with…"; else -> game.title }, style = MaterialTheme.typography.titleLarge, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            when (page) {
                0 -> {
                    MenuItem("Play", onPlay, Modifier.focusRequester(first))
                    if (!app) {
                        MenuItem(if (game.favorite) "Remove from favorites" else "Add to favorites", onFavorite)
                        if (emulators.size > 1) MenuItem("Launch with…", { page = 1 })
                        if (emulators.isNotEmpty()) MenuItem("Always open with…", { page = 2 })
                        MenuItem("Change artwork", onChangeArt)
                        MenuItem("Look for art again", onRefreshArt)
                        MenuItem("Details", onDetails)
                        MenuItem("Hide this game", onHide)
                    }
                    if (app) MenuItem("Not a game (take out of Android)", onHide)
                    MenuItem("Close", onClose)
                }
                1 -> emulators.forEachIndexed { i, e -> MenuItem(e.name, { onLaunchWith(e.id) }, if (i == 0) Modifier.focusRequester(first) else Modifier) }
                else -> {
                    MenuItem((if (game.emulatorPackage == null) "• " else "") + "System default", { onSetEmulator(null); page = 0 }, Modifier.focusRequester(first))
                    emulators.forEach { e -> MenuItem((if (game.emulatorPackage == e.id) "• " else "") + e.name, { onSetEmulator(e.id); page = 0 }) }
                }
            }
        }
    }
}

@Composable
private fun MenuItem(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Eclipse.colors
    Tile(onClick, modifier.fillMaxWidth().height(46.dp), radius = 12.dp, gap = 2.dp, lift = 1f) { f ->
        Box(Modifier.fillMaxSize().background(if (f) c.accentSoft else c.surfaceHigh), contentAlignment = Alignment.CenterStart) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.padding(horizontal = 16.dp))
        }
    }
}
