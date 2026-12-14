package com.eclipse.launcher.feature.dashboard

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
        var rows by rememberSaveable { mutableStateOf(2) }
        var focusedIndex by rememberSaveable { mutableStateOf(0) }
        val ui = LocalUiActions.current
        LaunchedEffect(ui) { ui.collect { if (it == UiAction.SWAP_LAYOUT) rows = when (rows) { 2 -> 3; 3 -> 1; else -> 2 } } }
        val focusedTile = state.systems.getOrNull(focusedIndex)

        Box(Modifier.fillMaxSize().background(c.space)) {
            // Wallpaper: the selected system's art, dimmed, cross-fading as you move
            AnimatedContent(focusedTile?.system?.id, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) }, label = "wall") { id ->
                val t = state.systems.firstOrNull { it.system.id == id }
                Box(Modifier.fillMaxSize()) {
                    if (t != null) SystemArtImage(t, Modifier.fillMaxSize().graphicsLayer { alpha = if (rows == 1) 0.75f else 0.28f }, showName = false)
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                        if (rows == 1) listOf(Color.Transparent, c.space.copy(alpha = 0.55f), c.space.copy(alpha = 0.96f))
                        else listOf(c.space.copy(alpha = 0.55f), c.space.copy(alpha = 0.9f)))))
                }
            }
            Column(Modifier.fillMaxSize()) {
                // Floating status pills (time left, battery and network right)
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill { Clock() }
                    androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                    Pill { StatusCluster() }
                }
                if (state.systems.isEmpty()) {
                    Column(Modifier.weight(1f).fillMaxWidth().padding(40.dp), verticalArrangement = Arrangement.Center) {
                        Text(if (state.hasSources) "No games found yet." else "Add the folder where your games live.", style = MaterialTheme.typography.headlineMedium, color = c.text)
                        if (!state.hasSources) com.eclipse.launcher.core.design.ActionPill("Add game folder", actions::addGameFolder, Modifier.padding(top = 14.dp), button = "A", primary = true)
                    }
                } else {
                    // One-row mode keeps a big banner of the selected system above the icons (Cocoon's split hero)
                    if (rows == 1 && focusedTile != null) {
                        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 40.dp), verticalArrangement = Arrangement.Bottom) {
                            Text(focusedTile.system.name, style = MaterialTheme.typography.displaySmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${focusedTile.system.maker}  ·  ${focusedTile.gameCount} games", style = MaterialTheme.typography.titleMedium, color = c.textDim)
                        }
                    } else {
                        // Selected system's name, 3DS-style, above the grid
                        Text(focusedTile?.let { "${it.system.name}  ·  ${it.gameCount} games" } ?: "", style = MaterialTheme.typography.titleLarge, color = c.text,
                            textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp))
                    }
                    BoxWithConstraints(Modifier.then(if (rows == 1) Modifier.height(170.dp) else Modifier.weight(1f)).fillMaxWidth()) {
                        val gap = 18.dp
                        val cell = ((maxHeight - gap * (rows + 1)) / rows).coerceAtMost(220.dp)
                        val first = remember { FocusRequester() }
                        LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
                        LazyHorizontalGrid(
                            GridCells.Fixed(rows), Modifier.fillMaxSize().keepFocus(),
                            contentPadding = PaddingValues(horizontal = 40.dp, vertical = gap),
                            horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            itemsIndexed(state.systems, key = { _, t -> t.system.id }) { i, t ->
                                Icon(t, cell, if (i == focusedIndex.coerceAtMost(state.systems.lastIndex)) first else null,
                                    onFocus = { focusedIndex = i }, onClick = { actions.openSystem(t.system.id) })
                            }
                        }
                    }
                }
                AutoDock(state, actions)
                // Prompt bar
                Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 8.dp, top = 2.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    for ((k, v) in listOf("A" to "Open", "L3" to "Rows", "R3" to "Search", "START" to "Settings", "▼" to "Dock")) {
                        com.eclipse.launcher.core.design.HintChip(k, v)
                    }
                }
            }
        }
    }
}

@Composable
private fun Pill(content: @Composable () -> Unit) {
    val c = Eclipse.colors
    Box(Modifier.clip(RoundedCornerShape(50)).background(c.space.copy(alpha = 0.55f)).border(1.dp, c.text.copy(alpha = 0.12f), RoundedCornerShape(50))
        .padding(horizontal = 12.dp, vertical = 4.dp)) { content() }
}

@Composable
private fun Clock() {
    var now by remember { mutableStateOf(java.time.LocalTime.now()) }
    LaunchedEffect(Unit) { while (true) { now = java.time.LocalTime.now(); kotlinx.coroutines.delay(15_000) } }
    Text(now.format(java.time.format.DateTimeFormatter.ofPattern("h:mm")), style = MaterialTheme.typography.titleSmall, color = Eclipse.colors.text)
}

@Composable
private fun Icon(t: SystemTile, size: androidx.compose.ui.unit.Dp, requester: FocusRequester?, onFocus: () -> Unit, onClick: () -> Unit) {
    val c = Eclipse.colors
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, spring(0.7f, 1100f), label = "ic")
    val shape = RoundedCornerShape(size * 0.16f)
    Box(Modifier.size(size)
        .then(if (requester != null) Modifier.focusRequester(requester) else Modifier)
        .onFocusChanged { if (it.isFocused) onFocus() }
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .then(if (focused) Modifier.shadow(16.dp, shape, ambientColor = c.accent, spotColor = c.accent) else Modifier)
        .clip(shape)
        .border(if (focused) 3.dp else 1.dp, if (focused) c.accent else c.text.copy(alpha = 0.10f), shape)
        .clickable(src, null, onClick = onClick)
        .focusable(interactionSource = src)) {
        SystemArtImage(t, Modifier.fillMaxSize(), showName = false)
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
        Triple("Pods", "★", actions::openPods),
        Triple("Settings", "⚙", actions::openSettings),
    )
    Box(Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
        Row(Modifier.height(h).onFocusChanged { open = it.hasFocus }.clip(RoundedCornerShape(50))
            .background(c.space.copy(alpha = 0.6f)).border(1.dp, c.text.copy(alpha = 0.12f), RoundedCornerShape(50))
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
