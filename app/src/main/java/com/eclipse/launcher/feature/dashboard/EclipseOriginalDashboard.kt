package com.eclipse.launcher.feature.dashboard

import com.eclipse.launcher.core.design.keepFocus
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.Key
import com.eclipse.launcher.core.design.playTimeText
import com.eclipse.launcher.core.design.GameCover
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.eclipse.launcher.core.apps.AppEntry
import com.eclipse.launcher.core.apps.StreamCatalog
import com.eclipse.launcher.core.design.ActionPill
import com.eclipse.launcher.core.design.AppIcon
import com.eclipse.launcher.core.design.CardTitle
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.EclipseSky
import com.eclipse.launcher.core.design.HintBar
import com.eclipse.launcher.core.design.Tile
import com.eclipse.launcher.core.design.TopBar
import com.eclipse.launcher.core.design.relativeTime
import com.eclipse.launcher.core.input.LocalUiActions
import com.eclipse.launcher.core.input.UiAction
import com.eclipse.launcher.core.library.SystemCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * ECLIPSE Original home: your last game as the hero, the systems in one row underneath. Selecting a system opens
 * its own page with all of its games; backing out returns here with the same system selected.
 * Stream and Apps tabs (L1/R1) open installed streaming apps and other apps.
 */
object EclipseOriginalDashboard : DashboardPreset {
    override val id = "eclipse"
    override val name = "ECLIPSE Original"
    override val description = "Your last game up top, systems underneath. Pick a system to open all of its games."

    private val tabs = listOf("Home", "Stream", "Apps")

    @Composable
    override fun Render(state: DashboardState, actions: DashboardActions) {
        val c = Eclipse.colors
        var tab by rememberSaveable { mutableIntStateOf(0) }
        var focusedSystem by rememberSaveable { mutableStateOf(state.systems.firstOrNull()?.system?.id) }
        val homeMenu = remember { HomeMenu() }
        androidx.activity.compose.BackHandler(enabled = tab != 0) { tab = 0 }
        val ui = LocalUiActions.current
        LaunchedEffect(ui) {
            ui.collect {
                when (it) {
                    UiAction.PAGE_LEFT -> tab = (tab + tabs.size - 1) % tabs.size
                    UiAction.PAGE_RIGHT -> tab = (tab + 1) % tabs.size
                    else -> {}
                }
            }
        }
        val tint = SystemCatalog.byId(focusedSystem ?: "")?.tint
        Box(Modifier.fillMaxSize().background(c.space)) {
            val focusedTile = state.systems.firstOrNull { it.system.id == focusedSystem }
            val featured = focusedTile?.face ?: state.featured
            val wall = state.settings.wallpaper
            if (tab == 0 && SystemBackdrop(focusedTile, Modifier.fillMaxSize())) {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to c.space.copy(alpha = 0.92f))))
            } else if (wall != "art" && WallpaperLayer(wall)) Unit
            else if (tab == 0 && featured != null && (featured.heroPath != null || featured.coverPath != null)) HeroBackdrop(featured, c.space)
            else EclipseSky(Modifier.fillMaxWidth().fillMaxHeight(0.66f), tint = if (tab == 0) tint else null)
            Column(Modifier.fillMaxSize()) {
                TopBar(tabs, tab, { tab = it }, trailing = {})
                when (tab) {
                    0 -> androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f)) {
                        // Home fills the screen; press down from the systems to scroll to the widgets.
                        val h = maxHeight
                        Column(Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                            HomeTab(state.copy(featured = featured), actions, focusedSystem, { focusedSystem = it }, Modifier.height(h), focusedTile, homeMenu)
                            WidgetStrip(state, actions, Modifier.padding(bottom = 14.dp))
                        }
                    }
                    1 -> AppsTab(
                        state.streamApps, actions, Modifier.weight(1f), stream = true, pinned = state.settings.dockApps,
                        empty = "No streaming apps found. Install one and it shows up here:\n" +
                            StreamCatalog.known.joinToString("  ·  ") { it.label },
                    )
                    else -> AppsTab(state.apps, actions, Modifier.weight(1f), stream = false, empty = "No other apps found.", pinned = state.settings.dockApps)
                }
                if (state.settings.showDock) {
                    val allApps = (state.apps + state.streamApps).associateBy { it.packageName }
                    Dock(listOf(
                        DockItem("Search", "⌕", actions::openSearch),
                        DockItem("Games", "◆", { tab = 0 }, tab == 0),
                        DockItem("Watch", "▶", actions::openEntertainment),
                        DockItem("Stream", "⇆", { tab = 1 }, tab == 1),
                        DockItem("Apps", "▦", { tab = 2 }, tab == 2),
                    ) + state.settings.dockApps.mapNotNull { pkg ->
                        allApps[pkg]?.let { a -> DockItem(a.label, "", { actions.launchApp(pkg) }, pkg = pkg, onX = { actions.toggleDockApp(pkg) }) }
                    } + DockItem("Settings", "⚙", actions::openSettings))
                }
                HintBar(
                    left = if (tab == 0) listOf("A" to "Open", "Y" to "Options", "L3" to "Rows") else listOf("A" to "Open", "Y" to "Pin to dock"),
                    right = listOf("LB" to "Tabs", "RB" to "Status", "START" to "Settings"),
                )
            }
            run menu@{
                val id = homeMenu.open ?: return@menu
                val t = state.systems.firstOrNull { it.system.id == id } ?: return@menu
                com.eclipse.launcher.core.design.OptionsMenu(t.system.name, listOf(
                    com.eclipse.launcher.core.design.MenuOption("Open") { homeMenu.open = null; actions.openSystem(id) },
                    com.eclipse.launcher.core.design.MenuOption("Move") { homeMenu.open = null; homeMenu.move = id },
                    com.eclipse.launcher.core.design.MenuOption("Change system art") { homeMenu.open = null; actions.openSystemArt() },
                    com.eclipse.launcher.core.design.MenuOption("Scrape art for these games") { homeMenu.open = null; actions.scrapeSystem(id) },
                    com.eclipse.launcher.core.design.MenuOption("Hide from Home") { homeMenu.open = null; actions.hideSystem(id) },
                    com.eclipse.launcher.core.design.MenuOption("Close") { homeMenu.open = null },
                )) { homeMenu.open = null }
            }
        }
    }
}

/** Home's options menu and "Move" request, shared by the systems row and the menu overlay. */
class HomeMenu {
    var open by mutableStateOf<String?>(null)
    var move by mutableStateOf<String?>(null)
}

private class DockItem(val label: String, val glyph: String, val onClick: () -> Unit, val active: Boolean = false, val pkg: String? = null, val onX: (() -> Unit)? = null)

/**
 * A slim row of round shortcuts and pinned apps along the bottom. It stays low and see-through so it doesn't
 * cover the art; the focused button shows its name. X on a pinned app unpins it.
 */
@Composable
private fun Dock(items: List<DockItem>) {
    val c = Eclipse.colors
    Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.keepFocus().clip(RoundedCornerShape(50)).background(c.space.copy(alpha = 0.45f)).padding(horizontal = 6.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            for (d in items) {
                Tile(d.onClick, Modifier.height(40.dp).onPreviewKeyEvent { e ->
                    val x = d.onX
                    if (x != null && (e.key == Key.ButtonY || e.key == Key.Y)) { if (e.type == KeyEventType.KeyUp) x(); true } else false
                }, radius = 20.dp, gap = 2.dp, lift = 1.04f) { f ->
                    Row(Modifier.fillMaxHeight().background(if (d.active) c.accent.copy(alpha = 0.30f) else if (f) c.text.copy(alpha = 0.18f) else Color.Transparent)
                        .padding(horizontal = if (f) 12.dp else 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (d.pkg != null) AppIcon(d.pkg, Modifier.size(24.dp))
                        else Text(d.glyph, style = MaterialTheme.typography.titleMedium, color = if (f || d.active) c.text else c.textDim)
                        if (f) Text("  " + d.label + if (d.onX != null) "  ·  X unpin" else "", style = MaterialTheme.typography.labelLarge, color = c.text, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun TopIcon(label: String, onClick: () -> Unit) {
    val c = Eclipse.colors
    Tile(onClick, Modifier.padding(end = 10.dp).height(40.dp), radius = 14.dp, gap = 3.dp, lift = 1f) { f ->
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (f) c.text else c.textDim,
            modifier = Modifier.background(c.text.copy(alpha = if (f) 0.16f else 0.06f)).padding(horizontal = 12.dp, vertical = 8.dp))
    }
}

@Composable
private fun HomeTab(state: DashboardState, actions: DashboardActions, focusedId: String?, onFocus: (String) -> Unit, modifier: Modifier, tile: SystemTile? = null, menu: HomeMenu = HomeMenu()) {
    val c = Eclipse.colors
    Column(modifier.fillMaxWidth()) {
        Hero(state, actions, Modifier.padding(start = 40.dp, top = 30.dp, end = 40.dp), tile)
        Spacer(Modifier.weight(1f))
        if (state.systems.isEmpty()) {
            Text(
                if (state.scanning) "Looking for games…" else if (state.hasSources) "No games found yet. Check your folders in Settings → Library." else "",
                style = MaterialTheme.typography.bodyLarge, color = c.textDim, modifier = Modifier.padding(horizontal = 40.dp, vertical = 24.dp),
            )
        } else {
            Text("Systems", style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.padding(start = 40.dp, bottom = 6.dp))
            SystemsRow(state.systems, focusedId, onFocus, actions::openSystem, actions::reorderSystems, menu)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Hero(state: DashboardState, actions: DashboardActions, modifier: Modifier, tile: SystemTile? = null) {
    val c = Eclipse.colors
    val g = state.featured
    val total = state.systems.sumOf { it.gameCount }
    val motion = Eclipse.motion
    AnimatedContent(g?.uri, transitionSpec = { fadeIn(tween(motion.ms(220))) togetherWith fadeOut(tween(motion.ms(120))) }, label = "hero", modifier = modifier) { _ ->
        Row(verticalAlignment = Alignment.Bottom) {
        if (g?.coverPath != null && tile?.art == null) {
            GameCover(g, SystemCatalog.byId(g.systemId), Modifier.padding(end = 20.dp).size(width = 104.dp, height = 136.dp).clip(RoundedCornerShape(10.dp)))
        }
        Column(Modifier.widthIn(max = 620.dp)) {
            val eyebrow: String; val title: String; val meta: String
            when {
                tile != null -> {
                    eyebrow = tile.system.maker.uppercase() + "  ·  " + tile.system.year
                    title = tile.system.name
                    meta = "${tile.gameCount} ${if (tile.gameCount == 1) "game" else "games"}"
                }
                g != null -> {
                    val sys = (SystemCatalog.byId(g.systemId)?.name ?: "").uppercase()
                    eyebrow = when {
                        tile != null -> "$sys  ·  ${tile.gameCount} ${if (tile.gameCount == 1) "GAME" else "GAMES"}"
                        g.lastPlayedAt != null -> "JUMP BACK IN  ·  $sys"
                        else -> "NEW IN YOUR LIBRARY  ·  $sys"
                    }
                    title = g.title
                    meta = if (g.lastPlayedAt == null) "Added ${relativeTime(g.addedAt) ?: "recently"}"
                        else listOfNotNull(relativeTime(g.lastPlayedAt)?.let { "Last played $it" }, playTimeText(g.playSeconds)?.let { "$it played" }).joinToString("  ·  ")
                }
                !state.hasSources -> {
                    eyebrow = "WELCOME"; title = "Welcome to ECLIPSE"
                    meta = "Add the folder where your games live. ECLIPSE sorts them by system for you."
                }
                state.scanning -> { eyebrow = "YOUR LIBRARY"; title = "Finding your games"; meta = "This only takes a moment." }
                else -> { eyebrow = "YOUR LIBRARY"; title = "$total games ready"; meta = "Pick a system below to start playing." }
            }
            // System art already shows the system's name and look: leave the picture clear
            if (tile?.art != null) return@Column
            Text(eyebrow, style = MaterialTheme.typography.labelMedium, color = c.textDim)
            Spacer(Modifier.height(6.dp))
            GameTitle(g, title, MaterialTheme.typography.displayLarge, c.text, maxLines = 1, logoHeight = 84.dp)
            Spacer(Modifier.height(4.dp))
            Text(meta, style = MaterialTheme.typography.bodyLarge, color = c.textDim, maxLines = 2)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                when {
                    tile != null -> ActionPill("Open", { actions.openSystem(tile.system.id) }, button = "A", primary = true)
                    g != null -> { ActionPill(if (g.lastPlayedAt != null) "Continue" else "Play", { actions.launchGame(g.uri) }, button = "A", primary = true); ActionPill("Details", { actions.openGame(g.uri) }) }
                    !state.hasSources -> ActionPill("Add game folder", actions::addGameFolder, button = "A", primary = true)
                    else -> {}
                }
            }
        }
        }
    }
}

/**
 * The big picture behind the hero, Cocoon-style: the featured game's in-game screenshot (or its cover, blurred) across the
 * top of Home, fading into the page on the left and at the bottom so the title and the systems row stay readable.
 */
@Composable
private fun HeroBackdrop(game: com.eclipse.launcher.core.data.GameEntity, space: Color) {
    val motion = Eclipse.motion
    AnimatedContent(game.uri, transitionSpec = { fadeIn(tween(motion.ms(400))) togetherWith fadeOut(tween(motion.ms(300))) }, label = "backdrop",
        modifier = Modifier.fillMaxWidth().fillMaxHeight(0.72f)) { _ ->
        Box(Modifier.fillMaxSize()) {
            val hero = game.heroPath
            if (hero != null) coil.compose.AsyncImage(java.io.File(hero), null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else coil.compose.AsyncImage(java.io.File(game.coverPath!!), null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(28.dp))
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to space.copy(alpha = 0.92f), 0.45f to space.copy(alpha = 0.55f), 1f to space.copy(alpha = 0.05f))))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to space.copy(alpha = 0.35f), 0.25f to Color.Transparent, 0.7f to space.copy(alpha = 0.6f), 1f to space)))
        }
    }
}

@Composable
private fun SystemsRow(systems: List<SystemTile>, focusedId: String?, onFocus: (String) -> Unit, open: (String) -> Unit, reorder: (List<String>) -> Unit, menu: HomeMenu) {
    val list = rememberLazyListState()
    // Cocoon-style rearranging: X (or long-press) picks a system up, left/right moves it, A or B drops it.
    var moving by remember { mutableStateOf<String?>(null) }
    var order by remember(systems.map { it.system.id }) { mutableStateOf(systems) }
    val shown = order
    val requesters = remember(systems.map { it.system.id }) { systems.associate { it.system.id to FocusRequester() } }
    val ui = LocalUiActions.current
    fun drop() { moving = null; reorder(order.map { it.system.id }) }
    LaunchedEffect(ui, focusedId) {
        ui.collect { if (it == UiAction.OPTIONS) { if (moving != null) drop() else if (focusedId != null && menu.open == null) menu.open = focusedId } }
    }
    // "Move" chosen in the menu picks the system up
    LaunchedEffect(menu.move) { menu.move?.let { moving = it; menu.move = null } }
    fun shift(delta: Int) {
        val id = moving ?: return
        val i = order.indexOfFirst { it.system.id == id }
        val j = (i + delta).coerceIn(0, order.lastIndex)
        if (i == j) return
        order = order.toMutableList().apply { add(j, removeAt(i)) }
    }
    // Put focus back on the system you came from (or the first one) whenever Home is shown.
    LaunchedEffect(systems.isNotEmpty()) {
        if (systems.isEmpty()) return@LaunchedEffect
        val idx = systems.indexOfFirst { it.system.id == focusedId }.coerceAtLeast(0)
        list.scrollToItem((idx - 1).coerceAtLeast(0))
        snapshotFlow { list.layoutInfo.visibleItemsInfo.any { it.index == idx } }.first { it }
        runCatching { requesters[systems[idx].system.id]?.requestFocus() }
    }
    // Keep the system being moved on screen and focused.
    LaunchedEffect(order, moving) {
        val id = moving ?: return@LaunchedEffect
        val i = order.indexOfFirst { it.system.id == id }
        if (list.layoutInfo.visibleItemsInfo.none { it.index == i }) list.animateScrollToItem((i - 1).coerceAtLeast(0))
        runCatching { requesters[id]?.requestFocus() }
    }
    LazyRow(
        state = list,
        contentPadding = PaddingValues(start = 34.dp, end = 40.dp, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.keepFocus().onPreviewKeyEvent { e ->
            if (moving == null || e.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) return@onPreviewKeyEvent moving != null && e.type == androidx.compose.ui.input.key.KeyEventType.KeyUp
            when (e.key) {
                Key.DirectionLeft -> { shift(-1); true }
                Key.DirectionRight -> { shift(1); true }
                Key.DirectionCenter, Key.Enter, Key.Back, Key.ButtonA, Key.ButtonB, Key.ButtonX -> { drop(); true }
                else -> true // up/down do nothing while moving, so the system can't be dropped by accident
            }
        },
    ) {
        items(shown, key = { it.system.id }) { t ->
            val isMoving = t.system.id == moving
            Box(Modifier.animateItem()) {
                Tile(
                    onClick = { if (moving != null) drop() else open(t.system.id) },
                    modifier = Modifier.size(width = 190.dp, height = 126.dp).focusRequester(requesters.getValue(t.system.id))
                        .graphicsLayer { if (isMoving) { translationY = -14f; scaleX = 1.06f; scaleY = 1.06f } }
                        .pointerInput(t.system.id) { detectTapGestures(onLongPress = { moving = t.system.id }) },
                    onFocused = { onFocus(t.system.id) },
                ) { SystemFace(t) }
                if (isMoving) Text("◀  move  ▶", style = MaterialTheme.typography.labelMedium, color = Color.White,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp).background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 3.dp))
            }
        }
    }
}

/** A system card: flat system colour, short name big, full name and count small. No logos: original art only. */
@Composable
private fun SystemFace(t: SystemTile) {
    SystemArtImage(t, Modifier.fillMaxSize(), nameSize = 17.sp)
}

@Composable
private fun AppsTab(apps: List<AppEntry>, actions: DashboardActions, modifier: Modifier, stream: Boolean, empty: String, pinned: List<String> = emptyList()) {
    val c = Eclipse.colors
    if (apps.isEmpty()) {
        Box(modifier.fillMaxWidth().padding(horizontal = 40.dp), contentAlignment = Alignment.CenterStart) {
            Text(empty, style = MaterialTheme.typography.bodyLarge, color = c.textDim)
        }
        return
    }
    val first = remember { FocusRequester() }
    LaunchedEffect(stream) { runCatching { first.requestFocus() } }
    LazyVerticalGrid(
        GridCells.Adaptive(if (stream) 220.dp else 150.dp),
        modifier.fillMaxWidth().keepFocus(),
        contentPadding = PaddingValues(start = 34.dp, end = 34.dp, top = if (stream) 120.dp else 24.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        itemsIndexed(apps, key = { _, a -> a.packageName }) { i, a ->
            Tile(
                { actions.launchApp(a.packageName) },
                Modifier.height(if (stream) 128.dp else 112.dp).let { if (i == 0) it.focusRequester(first) else it }.onPreviewKeyEvent { e ->
                    if (e.key == Key.ButtonY || e.key == Key.Y) { if (e.type == KeyEventType.KeyUp) actions.toggleDockApp(a.packageName); true } else false
                },
                radius = 14.dp,
            ) {
                Column(Modifier.fillMaxSize().background(c.surface.copy(alpha = 0.92f)).padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    AppIcon(a.packageName, Modifier.size(if (stream) 40.dp else 36.dp))
                    Column {
                        Text((if (a.packageName in pinned) "• " else "") + a.label, style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        a.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }
        }
    }
}

