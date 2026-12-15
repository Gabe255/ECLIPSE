package com.eclipse.launcher.feature.dashboard

import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.zIndex
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.StatusCluster
import com.eclipse.launcher.core.design.keepFocus
import com.eclipse.launcher.core.input.LocalUiActions
import com.eclipse.launcher.core.input.UiAction

/**
 * "Grid": a Cocoon-style single-screen home. The icon grid fills the screen (2 rows to start), the clock and battery
 * float in small pills, and the dock stays tucked away as a thin bar until you move down to it.
 * L3 cycles 2 rows → 3 rows → 1 row with a big banner of the selected system on top.
 */
object GridDashboard : DashboardPreset {
    override val id = "grid"
    override val name = "Grid"
    override val description = "Icon grid that fills the screen, floating clock, a dock that hides until you need it. Best on one screen."

    @Composable
    override fun Render(state: DashboardState, actions: DashboardActions) {
        val c = Eclipse.colors
        val st = state.settings
        val rows = st.homeRows.coerceIn(1, 5)
        var focusedIndex by rememberSaveable { mutableStateOf(0) }
        // Edit mode (hold A or Y on a system): the system is picked up, the D-pad moves it, A drops it, Y hides it, B stops.
        var editing by remember { mutableStateOf(false) }
        val ui = LocalUiActions.current
        val latest = androidx.compose.runtime.rememberUpdatedState(state.systems)
        LaunchedEffect(ui) {
            ui.collect {
                when (it) {
                    UiAction.OPTIONS -> if (!editing) editing = true else {
                        latest.value.getOrNull(focusedIndex)?.let { t -> actions.hideSystem(t.system.id) }; editing = false
                    }
                    UiAction.SWAP_LAYOUT -> actions.updateSettings { s -> s.copy(homeRows = if (s.homeRows >= 5) 1 else s.homeRows + 1) }
                    else -> {}
                }
            }
        }
        val focusedTile = state.systems.getOrNull(focusedIndex.coerceAtMost((state.systems.size - 1).coerceAtLeast(0)))
        val glass = LocalGlass.current

        fun move(by: Int) {
            val ids = state.systems.map { it.system.id }.toMutableList()
            val to = (focusedIndex + by).coerceIn(0, ids.lastIndex)
            if (to == focusedIndex) return
            val id = ids.removeAt(focusedIndex); ids.add(to, id)
            actions.reorderSystems(ids); focusedIndex = to
        }
        Box(Modifier.fillMaxSize().background(c.space).onPreviewKeyEvent { e ->
            if (!editing || e.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (e.key) {
                androidx.compose.ui.input.key.Key.DirectionLeft -> { move(-rows); true }
                androidx.compose.ui.input.key.Key.DirectionRight -> { move(rows); true }
                androidx.compose.ui.input.key.Key.DirectionUp -> { if (rows > 1) move(-1); true }
                androidx.compose.ui.input.key.Key.DirectionDown -> { if (rows > 1) move(1); true }
                androidx.compose.ui.input.key.Key.DirectionCenter, androidx.compose.ui.input.key.Key.Enter,
                androidx.compose.ui.input.key.Key.Back, androidx.compose.ui.input.key.Key.Escape -> { editing = false; true }
                else -> false
            }
        }) {
            // Wallpaper: the user's own (Theme Studio) or the selected system's art, dimmed, cross-fading as you move
            val drift = if (st.wallMotion && !Eclipse.motion.reduced) {
                val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "drift")
                t.animateFloat(1f, 1.06f, androidx.compose.animation.core.infiniteRepeatable(tween(18000), androidx.compose.animation.core.RepeatMode.Reverse), label = "z").value
            } else 1f
            Box(Modifier.fillMaxSize().graphicsLayer { scaleX = drift; scaleY = drift }) {
                val own = st.wallpaper != "art" && WallpaperLayer(st.wallpaper)
                if (!own) AnimatedContent(focusedTile?.system?.id, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) }, label = "wall") { id ->
                    val t = state.systems.firstOrNull { it.system.id == id }
                    if (t != null) SystemArtImage(t, Modifier.fillMaxSize().graphicsLayer { alpha = if (rows == 1) 0.75f else 0.28f }, showName = false)
                }
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                if (rows == 1) listOf(Color.Transparent, c.space.copy(alpha = 0.55f), c.space.copy(alpha = 0.96f))
                else listOf(c.space.copy(alpha = 0.45f), c.space.copy(alpha = 0.88f)))))
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill { Clock() }
                    androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                    val paused by actions.suspendedGame().collectAsState()
                    paused?.let { g -> ResumePill(g, actions) }
                    androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                    Pill { StatusCluster() }
                }
                if (state.systems.isEmpty()) {
                    Column(Modifier.weight(1f).fillMaxWidth().padding(40.dp), verticalArrangement = Arrangement.Center) {
                        Text(if (state.hasSources) "No games found yet." else "Add the folder where your games live.", style = MaterialTheme.typography.headlineMedium, color = c.text)
                        if (!state.hasSources) com.eclipse.launcher.core.design.ActionPill("Add game folder", actions::addGameFolder, Modifier.padding(top = 14.dp), button = "A", primary = true)
                    }
                } else if (rows == 1) {
                    OneRow(state, actions, st.oneRowStyle, focusedIndex, { focusedIndex = it }, Modifier.weight(1f))
                } else {
                    Text(if (editing) "Moving ${focusedTile?.system?.name ?: ""}  ·  D-pad move  ·  A drop  ·  Y hide" else focusedTile?.let { "${it.system.name}  ·  ${it.gameCount} games" } ?: "", style = MaterialTheme.typography.titleLarge, color = c.text,
                        textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp))
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                        val gap = if (rows >= 4) 12.dp else 18.dp
                        val cellH = ((maxHeight - gap * (rows + 1)) / rows).coerceAtMost(230.dp)
                        val cellW = when (st.tileShape) { "wide" -> cellH * 1.6f; "tall" -> cellH * 0.72f; else -> cellH }
                        val first = remember { FocusRequester() }
                        LaunchedEffect(rows) { runCatching { first.requestFocus() } }
                        LazyHorizontalGrid(
                            GridCells.Fixed(rows), Modifier.fillMaxSize().keepFocus(),
                            contentPadding = PaddingValues(horizontal = 40.dp, vertical = gap),
                            horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            itemsIndexed(state.systems, key = { _, t -> t.system.id }) { i, t ->
                                val picked = editing && i == focusedIndex
                                val wob = if (picked) {
                                    val tr = androidx.compose.animation.core.rememberInfiniteTransition(label = "wob")
                                    tr.animateFloat(-2.5f, 2.5f, androidx.compose.animation.core.infiniteRepeatable(tween(140), androidx.compose.animation.core.RepeatMode.Reverse), label = "r").value
                                } else 0f
                                Box(Modifier.graphicsLayer { rotationZ = wob; translationY = if (picked) -10f else 0f }) {
                                    Icon(t, cellW, cellH, st.tileNames, st.tileShape == "wide", if (i == focusedIndex.coerceAtMost(state.systems.lastIndex)) first else null,
                                        onFocus = { if (!editing) focusedIndex = i }, onClick = { if (editing) editing = false else actions.openSystem(t.system.id) })
                                }
                            }
                        }
                    }
                }
                if (st.showDock) Box(Modifier.fillMaxWidth().height(18.dp).wrapContentHeight(Alignment.Bottom, unbounded = true)) { AutoDock(state, actions) }
                if (st.showHints) Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 6.dp, top = 2.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    for ((k, v) in listOfNotNull("A" to "Open", "L3" to "Rows ($rows)", "R3" to "Search", "START" to "Start menu", ("▼" to "Dock").takeIf { st.showDock })) {
                        com.eclipse.launcher.core.design.HintChip(k, v)
                    }
                }
            }
        }
    }
}

/** A game left running in its emulator: A resumes it where you left off, Y forgets it. */
@Composable
private fun ResumePill(g: com.eclipse.launcher.core.data.GameEntity, actions: DashboardActions) {
    val c = Eclipse.colors
    val src = remember { MutableInteractionSource() }
    val f by src.collectIsFocusedAsState()
    Row(Modifier.clip(RoundedCornerShape(50)).background(if (f) c.accent.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.12f))
        .border(if (f) 2.dp else 1.dp, if (f) c.accent else Color.White.copy(alpha = 0.2f), RoundedCornerShape(50))
        .onPreviewKeyEvent { e -> if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && e.key == androidx.compose.ui.input.key.Key.ButtonY) { actions.dismissSuspended(); true } else false }
        .clickable(src, null) { actions.resumeSuspended() }.focusable(interactionSource = src)
        .padding(start = 4.dp, end = 14.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(28.dp).clip(CircleShape)) { com.eclipse.launcher.core.design.GameCover(g, null, Modifier.fillMaxSize()) }
        Text("  ❚❚  ${g.title}", style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 260.dp))
        Text(if (f) "   A resume · Y close" else "   paused", style = MaterialTheme.typography.labelMedium, color = c.textDim)
    }
}

/** See-through panels (Cocoon's Glass surface). Provided from the user's setting. */
val LocalGlass = androidx.compose.runtime.staticCompositionLocalOf { true }

/**
 * One row of systems in the chosen style:
 * standard (big banner above a row), carousel (selected tile grows in the centre), cover flow (tiles turn
 * in 3D around the selected one), docket (PSP-style: a row of systems, the selected one's games listed below with info).
 */
@Composable
private fun OneRow(state: DashboardState, actions: DashboardActions, style: String, focused: Int, onFocused: (Int) -> Unit, modifier: Modifier) {
    val c = Eclipse.colors
    val tile = state.systems.getOrNull(focused.coerceAtMost(state.systems.lastIndex))
    val list = androidx.compose.foundation.lazy.rememberLazyListState(focused)
    val first = remember { FocusRequester() }
    LaunchedEffect(style) { runCatching { first.requestFocus() } }
    LaunchedEffect(focused, style) { if (style == "carousel" || style == "coverflow") list.animateScrollToItem(focused.coerceAtLeast(0)) }
    Column(modifier.fillMaxWidth()) {
        if (style == "docket") {
            Docket(state, actions, focused, onFocused, first, list)
            return@Column
        }
        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 40.dp), verticalArrangement = Arrangement.Bottom) {
            if (tile != null) {
                Text(tile.system.name, style = MaterialTheme.typography.displaySmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${tile.system.maker}  ·  ${tile.system.year}  ·  ${tile.gameCount} games", style = MaterialTheme.typography.titleMedium, color = c.textDim)
            }
        }
        BoxWithConstraints(Modifier.height(190.dp).fillMaxWidth()) {
            val side = (maxWidth - 150.dp) / 2
            androidx.compose.foundation.lazy.LazyRow(Modifier.fillMaxSize().keepFocus(), state = list,
                contentPadding = PaddingValues(horizontal = if (style == "standard") 40.dp else side.coerceAtLeast(0.dp)),
                horizontalArrangement = Arrangement.spacedBy(if (style == "coverflow") (-24).dp else 18.dp), verticalAlignment = Alignment.CenterVertically) {
                itemsIndexed(state.systems, key = { _, t -> t.system.id }) { i, t ->
                    val d = (i - focused).toFloat()
                    val mod = when (style) {
                        "carousel" -> Modifier.graphicsLayer { val k = if (i == focused) 1f else 0.78f; scaleX = k; scaleY = k; alpha = if (i == focused) 1f else 0.7f }
                        "coverflow" -> Modifier.zIndex(-kotlin.math.abs(d)).graphicsLayer {
                            rotationY = (-d * 38f).coerceIn(-55f, 55f); cameraDistance = 12f * density
                            val k = if (i == focused) 1f else 0.86f; scaleX = k; scaleY = k
                        }
                        else -> Modifier
                    }
                    Box(mod) {
                        Icon(t, 150.dp, 150.dp, false, false, if (i == focused.coerceAtMost(state.systems.lastIndex)) first else null,
                            onFocus = { onFocused(i) }, onClick = { actions.openSystem(t.system.id) })
                    }
                }
            }
        }
    }
}

/** PSP-style Docket: systems along the top, the selected system's games in a list, and the focused game's info beside it. */
@Composable
private fun Docket(state: DashboardState, actions: DashboardActions, focused: Int, onFocused: (Int) -> Unit, first: FocusRequester,
                   list: androidx.compose.foundation.lazy.LazyListState) {
    val c = Eclipse.colors
    val tile = state.systems.getOrNull(focused.coerceAtMost(state.systems.lastIndex)) ?: return
    val games by remember(tile.system.id) { actions.gamesFor(tile.system.id) }.collectAsState(initial = emptyList())
    var game by remember(tile.system.id) { mutableStateOf<com.eclipse.launcher.core.data.GameEntity?>(null) }
    Column(Modifier.fillMaxSize()) {
        androidx.compose.foundation.lazy.LazyRow(Modifier.fillMaxWidth().height(118.dp).keepFocus(), state = list, contentPadding = PaddingValues(horizontal = 40.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            itemsIndexed(state.systems, key = { _, t -> t.system.id }) { i, t ->
                Icon(t, 96.dp, 96.dp, false, false, if (i == focused.coerceAtMost(state.systems.lastIndex)) first else null,
                    onFocus = { onFocused(i) }, onClick = { actions.openSystem(t.system.id) })
            }
        }
        Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 40.dp, vertical = 8.dp)) {
            androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(0.45f).fillMaxSize().keepFocus(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                item { Text(tile.system.name.uppercase(), style = MaterialTheme.typography.labelMedium, color = c.accent, modifier = Modifier.padding(bottom = 6.dp)) }
                if (games.isEmpty()) item { Text("No games yet.", color = c.textDim) }
                items(games.size) { i ->
                    val g = games[i]
                    val src = remember { MutableInteractionSource() }
                    val f by src.collectIsFocusedAsState()
                    LaunchedEffect(f) { if (f) game = g }
                    Text(g.title, style = MaterialTheme.typography.titleMedium, color = if (f) c.text else c.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (f) c.accent.copy(alpha = 0.25f) else Color.Transparent)
                            .clickable(src, null) { actions.launchGame(g.uri) }.focusable(interactionSource = src).padding(horizontal = 12.dp, vertical = 8.dp))
                }
            }
            androidx.compose.foundation.layout.Spacer(Modifier.width(24.dp))
            Column(Modifier.weight(0.55f).fillMaxSize()) {
                val g = game ?: games.firstOrNull()
                if (g != null) {
                    Row {
                        com.eclipse.launcher.core.design.GameCover(g, tile.system, Modifier.size(width = 120.dp, height = 160.dp).clip(RoundedCornerShape(10.dp)))
                        androidx.compose.foundation.layout.Spacer(Modifier.width(16.dp))
                        Column {
                            Text(g.title, style = MaterialTheme.typography.headlineSmall, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            listOfNotNull(g.releaseYear?.toString(), g.genre).joinToString("  ·  ").ifEmpty { null }?.let { Text(it, color = c.textDim) }
                            com.eclipse.launcher.core.design.playTimeText(g.playSeconds)?.let { Text("Played $it", color = c.textDim) }
                        }
                    }
                    g.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.text.copy(alpha = 0.8f), maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp)) }
                    Text("A  Play    Y  Options", style = MaterialTheme.typography.labelLarge, color = c.textFaint, modifier = Modifier.padding(top = 10.dp))
                }
            }
        }
    }
}

@Composable
private fun Pill(content: @Composable () -> Unit) {
    val c = Eclipse.colors
    val glass = LocalGlass.current
    Box(Modifier.clip(RoundedCornerShape(50)).background(if (glass) Color.White.copy(alpha = 0.10f) else c.space.copy(alpha = 0.75f))
        .border(1.dp, Color.White.copy(alpha = if (glass) 0.22f else 0.12f), RoundedCornerShape(50))
        .padding(horizontal = 12.dp, vertical = 4.dp)) { content() }
}

@Composable
private fun Clock() {
    var now by remember { mutableStateOf(java.time.LocalTime.now()) }
    LaunchedEffect(Unit) { while (true) { now = java.time.LocalTime.now(); kotlinx.coroutines.delay(15_000) } }
    Text(now.format(java.time.format.DateTimeFormatter.ofPattern("h:mm")), style = MaterialTheme.typography.titleSmall, color = Eclipse.colors.text)
}

@Composable
private fun Icon(t: SystemTile, w: androidx.compose.ui.unit.Dp, h: androidx.compose.ui.unit.Dp, names: Boolean, wide: Boolean, requester: FocusRequester?, onFocus: () -> Unit, onClick: () -> Unit) {
    val size = if (w < h) w else h
    val c = Eclipse.colors
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, spring(0.7f, 1100f), label = "ic")
    val shape = RoundedCornerShape(size * 0.16f)
    Box(Modifier.size(width = w, height = h)
        .then(if (requester != null) Modifier.focusRequester(requester) else Modifier)
        .onFocusChanged { if (it.isFocused) onFocus() }
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .then(if (focused) Modifier.shadow(16.dp, shape, ambientColor = c.accent, spotColor = c.accent) else Modifier)
        .clip(shape)
        .border(if (focused) 3.dp else 1.dp, if (focused) c.accent else c.text.copy(alpha = 0.10f), shape)
        .clickable(src, null, onClick = onClick)
        .focusable(interactionSource = src)) {
        if (wide && t.art == null && com.eclipse.launcher.core.design.BundledSystemArt.has(t.system.id))
            coil.compose.AsyncImage(com.eclipse.launcher.core.design.BundledSystemArt.uri(t.system.id, wide = true), t.system.name, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else SystemArtImage(t, Modifier.fillMaxSize(), showName = false)
        if (names) Text(t.system.name, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f)))).padding(8.dp))
    }
}

/** Cocoon-style auto-hiding dock: a thin bar until something in it has focus (or you tap it), then full size. */
@Composable
private fun AutoDock(state: DashboardState, actions: DashboardActions) {
    val c = Eclipse.colors
    var open by remember { mutableStateOf(false) }
    val h by animateDpAsState(if (open) 62.dp else 12.dp, spring(0.85f, 900f), label = "dock")
    val allApps = (state.apps + state.streamApps + state.media.map { it.app }).associateBy { it.packageName }
    val items: List<Triple<String, String, () -> Unit>> = state.settings.dockApps.mapNotNull { pkg ->
        allApps[pkg]?.let { a -> Triple(a.label, a.label.take(1).uppercase(), { actions.launchApp(pkg) }) }
    } + listOf(
        Triple("Pin app", "+", actions::openPinApps),
        Triple("Search", "⌕", actions::openSearch),
        Triple("Watch", "▶", actions::openEntertainment),
        Triple("Stream", "≋", actions::openStream),
        Triple("Apps", "▦", actions::openLibrary),
        Triple("Orbit", "★", actions::openPods),
        Triple("Settings", "⚙", actions::openSettings),
    )
    Box(Modifier.fillMaxWidth().padding(vertical = 3.dp), contentAlignment = Alignment.Center) {
        Row(Modifier.height(h).onFocusChanged { open = it.hasFocus }.clip(RoundedCornerShape(50))
            .background(if (LocalGlass.current) Color.White.copy(alpha = 0.10f) else c.space.copy(alpha = 0.7f)).border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(50))
            .clickable(remember { MutableInteractionSource() }, null) { open = !open }
            .padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            items.forEach { (label, glyph, onClick) ->
                val src = remember { MutableInteractionSource() }
                val f by src.collectIsFocusedAsState()
                Box(Modifier.size(if (open) 46.dp else 6.dp).clip(CircleShape)
                    .background(if (f) c.accent.copy(alpha = 0.45f) else c.text.copy(alpha = if (open) 0.12f else 0.35f))
                    .border(if (f) 2.dp else 0.dp, if (f) c.accent else Color.Transparent, CircleShape)
                    .clickable(src, null, onClick = onClick).focusable(interactionSource = src), contentAlignment = Alignment.Center) {
                    if (open) Text(glyph, color = c.text, fontSize = 18.sp)
                }
            }
        }
    }
}
