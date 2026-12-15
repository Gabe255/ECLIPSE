package com.eclipse.launcher.feature.system

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.eclipse.launcher.core.design.LocalUiSounds
import com.eclipse.launcher.core.design.UiSounds
import com.eclipse.launcher.core.input.RightStick

// =====================================================================================================
// Classic mini consoles: one row of box art, the selected box lifted with its name and year above it,
// the settings icons along the top. Colours change per console.
// =====================================================================================================

internal enum class MiniStyle(val bg: List<Color>, val fg: Color, val dim: Color, val accent: Color, val onAccent: Color, val frame: Color) {
    NES(listOf(Color(0xFF2B2B33), Color(0xFF15151A)), Color.White, Color(0xFFB9B9C4), Color(0xFFE60012), Color.White, Color(0xFFE60012)),
    SNES(listOf(Color(0xFFF2F2F4), Color(0xFFD5D6DC)), Color(0xFF2C2C3A), Color(0xFF6E6E80), Color(0xFF5B4BA0), Color.White, Color(0xFF5B4BA0)),
    GENESIS(listOf(Color(0xFF0B0B10), Color(0xFF000000)), Color.White, Color(0xFF9FA3B5), Color(0xFF1F5FD6), Color.White, Color(0xFF1F5FD6)),
    N64(listOf(Color(0xFF3B3E47), Color(0xFF1C1D22)), Color.White, Color(0xFFBFC2CC), Color(0xFF2E9E4C), Color.White, Color(0xFFF2C230)),
    VBOY(listOf(Color(0xFF1A0000), Color(0xFF000000)), Color(0xFFFF2A2A), Color(0xFFB01818), Color(0xFFFF2A2A), Color.Black, Color(0xFFFF2A2A)),
    RETRO(listOf(Color(0xFF4A3424), Color(0xFF22170F)), Color(0xFFF3E6D0), Color(0xFFC9B79A), Color(0xFFE07B39), Color.White, Color(0xFFE0B341)),
    PCE(listOf(Color(0xFFF4F1EA), Color(0xFFDCD6C8)), Color(0xFF2A2A30), Color(0xFF6E6A60), Color(0xFFE8711C), Color.White, Color(0xFFE8711C)),
    HANDHELD(listOf(Color(0xFF3A2F78), Color(0xFF1B1640)), Color.White, Color(0xFFC3BEEA), Color(0xFF8B7BF0), Color.White, Color(0xFFB5ABFF));

    companion object {
        fun forSystem(id: String) = when (id) {
            "nes" -> NES
            "snes" -> SNES
            "genesis", "sms", "gg", "32x", "segacd", "saturn" -> GENESIS
            "n64" -> N64
            "pce" -> PCE
            "virtualboy" -> VBOY
            "atari2600", "atari5200", "atari7800", "jaguar", "colecovision", "intellivision", "vectrex", "amiga", "c64", "atarist", "msx", "zxspectrum", "scummvm" -> RETRO
            "neogeo", "neogeocd", "3do" -> GENESIS
            else -> HANDHELD
        }
    }
}

@Composable
internal fun ClassicMiniPage(p: SkinProps) {
    val st = MiniStyle.forSystem(p.system.id)
    val bg = Brush.verticalGradient(st.bg)
    if (LocalConsolePart.current == ConsolePart.BOTTOM) { DetailsBottom(p, bg, st.fg, st.dim, st.accent, st.onAccent, "Start", st.fg.copy(alpha = 0.08f), 6.dp); return }
    val cur = rememberMenuCursor(p)
    val buttons = menuButtons(p)
    var onTop by remember { mutableStateOf(-1) } // -1 = games row, else index of a top icon
    // Where the real minis keep suspend points, ours keeps the last games you played: real, launchable shortcuts.
    val recent = remember(p.games) { p.games.filter { it.lastPlayedAt != null }.sortedByDescending { it.lastPlayedAt }.take(4) }
    var onRecent by remember { mutableStateOf(-1) }
    val pulse by rememberInfiniteTransition(label = "mini").animateFloat(0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "mp")
    val list = rememberLazyListState()
    LaunchedEffect(cur.index) { list.animateScrollToItem((cur.index - 2).coerceAtLeast(0)) }
    BoxWithConstraints(Modifier.fillMaxSize().background(bg).menuKeys(p, cur, confirm = {
        if (onTop >= 0) { buttons[onTop].action(); true } else if (onRecent >= 0) { recent.getOrNull(onRecent)?.let(p.onPlay); true } else false
    }) { k ->
        if (onRecent >= 0) {
            when (k) {
                Key.DirectionUp -> { onRecent = -1; cur.index }
                Key.DirectionLeft -> { onRecent = (onRecent - 1).coerceAtLeast(0); cur.index }
                Key.DirectionRight -> { onRecent = (onRecent + 1).coerceAtMost(recent.size - 1); cur.index }
                else -> null
            }
        } else if (onTop >= 0) {
            when (k) {
                Key.DirectionDown -> { onTop = -1; cur.index }
                Key.DirectionLeft -> { onTop = (onTop - 1).coerceAtLeast(0); cur.index }
                Key.DirectionRight -> { onTop = (onTop + 1).coerceAtMost(buttons.size - 1); cur.index }
                else -> null
            }
        } else when (k) {
            Key.DirectionRight -> cur.index + 1
            Key.DirectionLeft -> cur.index - 1
            Key.DirectionUp -> { onTop = 0; cur.index }
            Key.DirectionDown -> if (recent.isNotEmpty()) { onRecent = 0; cur.index } else null
            else -> null
        }
    }) {
        val w = maxWidth; val h = maxHeight
        // Background texture: fine diagonal lines on the dark minis, a dot grid on the light ones
        Canvas(Modifier.fillMaxSize()) {
            val light = st.bg.first().luminanceApprox() > 0.5f
            if (light) {
                val step = size.height * 0.035f; var y = step / 2
                while (y < size.height) { var x = step / 2; while (x < size.width) { drawCircle(st.fg.copy(alpha = 0.06f), step * 0.08f, Offset(x, y)); x += step }; y += step }
            } else {
                var x = -size.height; while (x < size.width) { drawLine(st.fg.copy(alpha = 0.035f), Offset(x, size.height), Offset(x + size.height * 0.6f, 0f), 2f); x += size.height * 0.03f }
            }
        }
        // Top icons: real filter, sort, favorites and exit buttons
        Row(Modifier.align(Alignment.TopCenter).padding(top = h * 0.05f), horizontalArrangement = Arrangement.spacedBy(h * 0.035f)) {
            buttons.forEachIndexed { i, b ->
                val sel = onTop == i
                Box(Modifier.size(h * 0.1f).clip(CircleShape).background(if (sel) st.accent else st.fg.copy(alpha = 0.1f)).clickable { b.action() }, contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize(0.5f)) { menuGlyph(b.kind, if (sel) st.onAccent else st.fg) }
                }
            }
        }
        if (onTop >= 0) Text(buttons[onTop].label, color = st.dim, fontSize = hs(h, 0.03f), modifier = Modifier.align(Alignment.TopCenter).padding(top = h * 0.17f))
        val g = p.games.getOrNull(cur.index)
        // Name and year of the selected game
        Column(Modifier.align(Alignment.TopCenter).padding(top = h * 0.19f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(g?.title ?: "", color = st.fg, fontSize = hs(h, 0.055f), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(g?.players?.let { if (it == "1") "1 player" else "$it players" }, g?.releaseYear?.toString()).joinToString("   "), color = st.dim, fontSize = hs(h, 0.032f))
        }
        // The row of boxes
        LazyRow(state = list, modifier = Modifier.fillMaxWidth().height(h * (if (recent.isEmpty()) 0.46f else 0.38f)).align(Alignment.TopStart).offset(y = h * 0.315f),
            contentPadding = PaddingValues(horizontal = w * 0.06f), horizontalArrangement = Arrangement.spacedBy(w * 0.018f), verticalAlignment = Alignment.CenterVertically) {
            itemsIndexed(p.games, key = { _, it -> it.uri }) { i, game ->
                val sel = i == cur.index && onTop < 0 && onRecent < 0
                val s by animateFloatAsState(if (sel) 1f else 0.82f, tween(160), label = "box")
                Box(Modifier.fillMaxHeight().aspectRatio(0.72f).graphicsLayer { scaleX = s; scaleY = s }
                    .shadow(if (sel) 14.dp else 2.dp, RoundedCornerShape(4.dp))
                    .clip(RoundedCornerShape(4.dp)).background(st.fg.copy(alpha = 0.08f))
                    .menuTap(p, cur, i)) {
                    GameImage(game, p, Modifier.fillMaxSize(), prefer = "cover")
                    if (sel) Box(Modifier.fillMaxSize().border(4.dp, lerp(st.frame, Color.White, pulse * 0.45f), RoundedCornerShape(4.dp)))
                }
            }
        }
        // Recently played, four wide slots under the boxes
        if (recent.isNotEmpty()) Column(Modifier.align(Alignment.TopStart).offset(x = w * 0.06f, y = h * 0.71f)) {
            Text("Recently played", color = st.dim, fontSize = hs(h, 0.028f))
            Spacer(Modifier.height(h * 0.012f))
            Row(horizontalArrangement = Arrangement.spacedBy(w * 0.015f)) {
                for (slot in 0 until 4) {
                    val rg = recent.getOrNull(slot)
                    val sel = slot == onRecent
                    Box(Modifier.height(h * 0.13f).aspectRatio(16f / 9f).clip(RoundedCornerShape(3.dp)).background(st.fg.copy(alpha = 0.07f))
                        .then(if (sel) Modifier.border(3.dp, lerp(st.frame, Color.White, pulse * 0.45f), RoundedCornerShape(3.dp)) else Modifier)
                        .then(if (rg != null) Modifier.clickable { p.onPlay(rg) } else Modifier)) {
                        if (rg != null) GameImage(rg, p, Modifier.fillMaxSize(), prefer = "hero")
                    }
                }
            }
        }
        // Bottom line: the count, and the button prompts
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = w * 0.05f, vertical = h * (if (recent.isEmpty()) 0.045f else 0.025f)), verticalAlignment = Alignment.CenterVertically) {
            Text("${p.filterLabels.getOrElse(p.filter) { "" }}  ·  ${if (p.games.isEmpty()) 0 else cur.index + 1} / ${p.games.size}", color = st.dim, fontSize = hs(h, 0.03f))
            Spacer(Modifier.weight(1f))
            Prompt("A", "Start", st, h); Spacer(Modifier.width(18.dp)); Prompt("B", "Back", st, h, p.onBack)
        }
    }
}

@Composable
private fun Prompt(btn: String, label: String, st: MiniStyle, h: androidx.compose.ui.unit.Dp, onClick: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = if (onClick != null) Modifier.clickable { onClick() } else Modifier) {
        Box(Modifier.size(h * 0.05f).clip(CircleShape).background(st.fg.copy(alpha = 0.85f)), contentAlignment = Alignment.Center) {
            Text(btn, color = st.bg.last(), fontSize = hs(h, 0.028f), fontWeight = FontWeight.Black)
        }
        Text(label, color = st.fg, fontSize = hs(h, 0.03f), modifier = Modifier.padding(start = 8.dp))
    }
}

// =====================================================================================================
// SteamOS game mode: the selected game's art fills the back, a row of tall covers, a green Play button.
// =====================================================================================================

private val SteamBlue = Color(0xFF1A9FFF)
private val SteamGreen = Color(0xFF59BF40)
private val SteamNavy = Color(0xFF0E141B)

@Composable
internal fun SteamOsPage(p: SkinProps) {
    val bg = Brush.verticalGradient(listOf(Color(0xFF1B2838), SteamNavy))
    if (LocalConsolePart.current == ConsolePart.BOTTOM) { DetailsBottom(p, bg, Color.White, Color(0xFF8F98A0), SteamGreen, Color.White, "▶  Play", Color(0xFF23262E), 4.dp); return }
    val cur = rememberMenuCursor(p)
    val list = rememberLazyListState()
    var onPlay by remember { mutableStateOf(false) }
    LaunchedEffect(cur.index) { list.animateScrollToItem((cur.index - 1).coerceAtLeast(0)) }
    BoxWithConstraints(Modifier.fillMaxSize().background(SteamNavy).menuKeys(p, cur) { k ->
        when (k) {
            Key.DirectionRight -> { onPlay = false; cur.index + 1 }
            Key.DirectionLeft -> { onPlay = false; cur.index - 1 }
            Key.DirectionDown -> { onPlay = true; cur.index }
            Key.DirectionUp -> { onPlay = false; cur.index }
            else -> null
        }
    }) {
        val w = maxWidth; val h = maxHeight
        val g = p.games.getOrNull(cur.index)
        Crossfade(g?.uri, animationSpec = tween(300), label = "steamHero") { uri ->
            val game = p.games.firstOrNull { it.uri == uri }
            Box(Modifier.fillMaxSize()) { if (game != null) GameImage(game, p, Modifier.fillMaxSize(), prefer = "hero") }
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to SteamNavy.copy(alpha = 0.55f), 0.45f to SteamNavy.copy(alpha = 0.35f), 1f to SteamNavy)))
        // Top bar: tabs from the filters, then search-free status
        Row(Modifier.fillMaxWidth().padding(horizontal = w * 0.04f, vertical = h * 0.035f), verticalAlignment = Alignment.CenterVertically) {
            Text("Home", color = Color.White, fontSize = hs(h, 0.04f), fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(28.dp))
            p.filterLabels.forEachIndexed { i, l ->
                Text(l, color = if (i == p.filter) Color.White else Color(0xFF8F98A0), fontSize = hs(h, 0.032f), fontWeight = if (i == p.filter) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.padding(end = 22.dp).clickable { p.onFilter(i) })
            }
            Spacer(Modifier.weight(1f))
            Text("Sort: ${p.sortLabel}", color = Color(0xFF8F98A0), fontSize = hs(h, 0.03f), modifier = Modifier.clickable { p.onSort() }.padding(end = 20.dp))
            BatteryIcon(Color.White, Color.White, 40.dp); Spacer(Modifier.width(14.dp))
            LiveClock(Color.White, hs(h, 0.034f).value, FontWeight.SemiBold)
        }
        Text("Recent games", color = Color.White, fontSize = hs(h, 0.034f), fontWeight = FontWeight.SemiBold, modifier = Modifier.offset(x = w * 0.04f, y = h * 0.13f))
        // Row of tall covers; the selected one is bigger with a blue glow
        LazyRow(state = list, modifier = Modifier.fillMaxWidth().height(h * 0.44f).offset(y = h * 0.19f),
            contentPadding = PaddingValues(horizontal = w * 0.04f), horizontalArrangement = Arrangement.spacedBy(w * 0.014f), verticalAlignment = Alignment.Bottom) {
            itemsIndexed(p.games, key = { _, it -> it.uri }) { i, game ->
                val sel = i == cur.index
                val hh by animateFloatAsState(if (sel) 1f else 0.78f, tween(160), label = "cov")
                Box(Modifier.fillMaxHeight(hh).aspectRatio(0.667f).shadow(if (sel) 16.dp else 0.dp, RoundedCornerShape(3.dp), ambientColor = SteamBlue, spotColor = SteamBlue)
                    .clip(RoundedCornerShape(3.dp)).background(Color(0xFF23262E))
                    .then(if (sel && !onPlay) Modifier.border(3.dp, Color.White, RoundedCornerShape(3.dp)) else Modifier).menuTap(p, cur, i)) {
                    GameImage(game, p, Modifier.fillMaxSize(), prefer = "cover")
                }
            }
        }
        // Selected game: name, play time and the green Play button
        Column(Modifier.align(Alignment.BottomStart).padding(start = w * 0.04f, bottom = h * 0.12f)) {
            Text(g?.title ?: "", color = Color.White, fontSize = hs(h, 0.05f), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
                Box(Modifier.height(h * 0.08f).widthIn(min = w * 0.14f).clip(RoundedCornerShape(3.dp)).background(SteamGreen)
                    .then(if (onPlay) Modifier.border(3.dp, Color.White, RoundedCornerShape(3.dp)) else Modifier)
                    .clickable { g?.let(p.onPlay) }.padding(horizontal = 22.dp), contentAlignment = Alignment.Center) {
                    Text("▶  PLAY", color = Color.White, fontSize = hs(h, 0.034f), fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(22.dp))
                Column {
                    Text("PLAY TIME", color = Color(0xFF8F98A0), fontSize = hs(h, 0.022f), fontWeight = FontWeight.Bold)
                    Text(g?.let { playLine(it) } ?: "", color = Color.White, fontSize = hs(h, 0.03f))
                }
            }
        }
        // Bottom hint bar
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = w * 0.04f, vertical = h * 0.022f),
            horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            listOf("A" to "Select", "B" to "Back").forEach { (b, l) ->
                Box(Modifier.size(h * 0.045f).clip(CircleShape).background(Color(0xFF3D4450)), contentAlignment = Alignment.Center) { Text(b, color = Color.White, fontSize = hs(h, 0.025f), fontWeight = FontWeight.Bold) }
                Text(l, color = Color.White, fontSize = hs(h, 0.027f), modifier = Modifier.padding(start = 8.dp, end = 22.dp).then(if (b == "B") Modifier.clickable { p.onBack() } else Modifier))
            }
        }
    }
}

// =====================================================================================================
// Windows: a desktop with game shortcuts, a taskbar with a Start menu, and a mouse pointer on the right stick.
// =====================================================================================================

private val WinBlue = Color(0xFF0067C0)

@Composable
internal fun WindowsPage(p: SkinProps) {
    val wall = Brush.radialGradient(listOf(Color(0xFF7FB2FF), Color(0xFF2F6BDB), Color(0xFF0B2A6B)), center = Offset(1400f, 900f), radius = 1500f)
    if (LocalConsolePart.current == ConsolePart.BOTTOM) { DetailsBottom(p, wall, Color.White, Color.White.copy(alpha = 0.8f), Color.White, WinBlue, "Open", Color.White.copy(alpha = 0.15f), 8.dp); return }
    val cur = rememberMenuCursor(p)
    val sounds = LocalUiSounds.current
    var start by remember { mutableStateOf(false) }   // Start menu open
    var onBar by remember { mutableStateOf(false) }   // focus on the Start button
    val perCol = 5
    val desk = p.games.take(40)
    // Pointer: snaps to the selected shortcut, moves freely with the right stick
    var origin by remember { mutableStateOf(Offset.Zero) }
    var box by remember { mutableStateOf(Size.Zero) }
    val rects = remember { mutableStateMapOf<Int, Rect>() }
    var startRect by remember { mutableStateOf(Rect.Zero) }
    var free by remember { mutableStateOf<Offset?>(null) }
    var byPointer by remember { mutableIntStateOf(-1) }
    LaunchedEffect(cur.index) { if (cur.index != byPointer) free = null }
    DisposableEffect(Unit) { RightStick.captured++; onDispose { RightStick.captured-- } }
    val target = if (onBar) startRect.center else rects[cur.index]?.let { Offset(it.center.x, it.top + it.height * 0.35f) } ?: Offset.Zero
    val snapped by animateOffsetAsState(target, tween(120), label = "ptr")
    LaunchedEffect(Unit) {
        RightStick.vec.collect { v0 ->
            if (v0 == Offset.Zero) return@collect
            var last = 0L
            while (RightStick.vec.value != Offset.Zero) {
                withFrameNanos { now ->
                    val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f); last = now
                    val v = RightStick.vec.value
                    if (box.width > 0) {
                        val s = (free ?: snapped)
                        val n = Offset((s.x + v.x * box.width * 0.7f * dt).coerceIn(0f, box.width), (s.y + v.y * box.width * 0.7f * dt).coerceIn(0f, box.height))
                        free = n
                        if (startRect.contains(n)) { if (!onBar) { onBar = true; sounds?.play(UiSounds.Kind.MOVE) } }
                        else {
                            val hit = rects.entries.firstOrNull { it.value.contains(n) }?.key
                            if (hit != null && (hit != cur.index || onBar) && hit < p.games.size) { onBar = false; byPointer = hit; cur.index = hit; sounds?.play(UiSounds.Kind.MOVE) }
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(start) { if (!start) rects.keys.filter { it >= desk.size }.forEach { rects.remove(it) } }

    BoxWithConstraints(Modifier.fillMaxSize().background(wall)
        .onPreviewKeyEvent { e ->
            if (start && (e.key == Key.ButtonB || e.key == Key.Escape || e.key == Key.Back)) { if (e.type == KeyEventType.KeyUp) { start = false; onBar = false }; true } else false
        }
        .onGloballyPositioned { val o = it.positionInRoot(); if (o != origin) origin = o; val z = Size(it.size.width.toFloat(), it.size.height.toFloat()); if (z != box) box = z }
        .menuKeys(p, cur, confirm = { if (onBar) { start = !start; onBar = !start; true } else false }) { k ->
            if (onBar) return@menuKeys when (k) { Key.DirectionUp -> { onBar = false; cur.index }; else -> null }
            if (start) {
                val cols = 6
                when (k) {
                    Key.DirectionRight -> cur.index + 1
                    Key.DirectionLeft -> cur.index - 1
                    Key.DirectionDown -> if (cur.index + cols < p.games.size) cur.index + cols else { onBar = true; cur.index }
                    Key.DirectionUp -> if (cur.index >= cols) cur.index - cols else null
                    else -> null
                }
            } else {
                val col = cur.index / perCol; val row = cur.index % perCol
                when (k) {
                    Key.DirectionDown -> if (row < perCol - 1 && cur.index + 1 < desk.size) cur.index + 1 else { onBar = true; cur.index }
                    Key.DirectionUp -> if (row > 0) cur.index - 1 else null
                    Key.DirectionRight -> (cur.index + perCol).takeIf { it < desk.size }
                    Key.DirectionLeft -> if (col > 0) cur.index - perCol else null
                    else -> null
                }
            }
        }) {
        val w = maxWidth; val h = maxHeight
        val bar = h * 0.09f
        // Soft bloom shapes in the wallpaper
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.62f, size.height * 0.62f)
            for (k in 0 until 6) rotate(k * 30f, c) {
                drawOval(Color.White.copy(alpha = 0.07f), topLeft = Offset(c.x - size.height * 0.08f, c.y - size.height * 0.42f), size = Size(size.height * 0.16f, size.height * 0.84f))
            }
        }
        // Desktop shortcuts, top to bottom then left to right
        Box(Modifier.fillMaxSize().padding(bottom = bar).padding(start = w * 0.012f, top = h * 0.02f)) {
            desk.forEachIndexed { i, g ->
                val col = i / perCol; val row = i % perCol
                val sel = i == cur.index && !onBar && !start
                Column(Modifier.offset(x = w * 0.085f * col, y = (h - bar) * 0.19f * row).width(w * 0.08f).height((h - bar) * 0.18f)
                    .clip(RoundedCornerShape(4.dp)).background(if (sel) Color.White.copy(alpha = 0.22f) else Color.Transparent)
                    .then(if (sel) Modifier.border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(4.dp)) else Modifier)
                    .onGloballyPositioned { lc -> val b = lc.boundsInRoot().translate(-origin); if (rects[i] != b) rects[i] = b }
                    .menuTap(p, cur, i).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(6.dp)).background(Color.White.copy(alpha = 0.15f))) { GameImage(g, p, Modifier.fillMaxSize(), prefer = "cover") }
                    Text(g.title, color = Color.White, fontSize = hs(h, 0.022f), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, lineHeight = hs(h, 0.026f),
                        modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
        // Start menu
        if (start) Column(Modifier.align(Alignment.BottomCenter).padding(bottom = bar + 10.dp).width(w * 0.5f).height(h * 0.72f)
            .clip(RoundedCornerShape(10.dp)).background(Color(0xFF202020).copy(alpha = 0.96f)).padding(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Pinned", color = Color.White, fontSize = hs(h, 0.032f), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text("Sort: ${p.sortLabel}", color = Color(0xFFBDBDBD), fontSize = hs(h, 0.026f), modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.08f)).clickable { p.onSort() }.padding(horizontal = 10.dp, vertical = 4.dp))
            }
            val cols = 6
            val first = (cur.index / (cols * 3)) * cols * 3
            Column(Modifier.weight(1f).padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (r in 0 until 3) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (c in 0 until cols) {
                        val i = first + r * cols + c
                        val g = p.games.getOrNull(i)
                        val sel = i == cur.index && !onBar
                        Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(if (sel) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                            .then(if (g != null) Modifier.menuTap(p, cur, i) else Modifier).padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (g != null) {
                                Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(6.dp))) { GameImage(g, p, Modifier.fillMaxSize(), prefer = "cover") }
                                Text(g.title, color = Color.White, fontSize = hs(h, 0.02f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(h * 0.05f).clip(CircleShape).background(WinBlue))
                Text("Player", color = Color.White, fontSize = hs(h, 0.026f), modifier = Modifier.padding(start = 10.dp))
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(h * 0.06f).clip(RoundedCornerShape(6.dp)).clickable { p.onBack() }, contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize(0.55f)) { menuGlyph("power", Color.White) }
                }
            }
        }
        // Taskbar
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(bar).background(Color(0xFF1C1C1C).copy(alpha = 0.88f)).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            // Start button (four panes), selectable and clickable
            Box(Modifier.size(bar * 0.8f).clip(RoundedCornerShape(6.dp)).background(if (onBar || start) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                .onGloballyPositioned { lc -> val b = lc.boundsInRoot().translate(-origin); if (b != startRect) startRect = b }
                .clickable { start = !start }, contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize(0.48f)) {
                    val gap = size.width * 0.08f; val s = (size.width - gap) / 2
                    for (x in 0..1) for (y in 0..1) drawRect(Color(0xFF4CC2FF), Offset(x * (s + gap), y * (s + gap)), Size(s, s))
                }
            }
            Spacer(Modifier.width(8.dp))
            // Filter and favorites as taskbar buttons
            menuButtons(p).filter { it.kind != "power" }.forEach { b ->
                Box(Modifier.size(bar * 0.8f).clip(RoundedCornerShape(6.dp)).clickable { b.action() }, contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize(0.45f)) { menuGlyph(b.kind, Color.White) }
                }
            }
            Spacer(Modifier.weight(1f))
            BatteryIcon(Color.White, Color.White, 34.dp)
            Column(Modifier.padding(start = 14.dp), horizontalAlignment = Alignment.End) {
                LiveClock(Color.White, hs(h, 0.026f).value, FontWeight.Normal)
                Text(today("M/d/yyyy"), color = Color.White, fontSize = hs(h, 0.022f))
            }
        }
        // Mouse pointer
        val ptr = free ?: snapped
        if (ptr != Offset.Zero) Canvas(Modifier.fillMaxSize()) { drawArrow(ptr, size.height * 0.05f) }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawArrow(tip: Offset, s: Float) {
    val path = Path().apply {
        moveTo(tip.x, tip.y); lineTo(tip.x, tip.y + s); lineTo(tip.x + s * 0.27f, tip.y + s * 0.76f)
        lineTo(tip.x + s * 0.45f, tip.y + s * 1.12f); lineTo(tip.x + s * 0.58f, tip.y + s * 1.05f)
        lineTo(tip.x + s * 0.4f, tip.y + s * 0.7f); lineTo(tip.x + s * 0.72f, tip.y + s * 0.7f); close()
    }
    drawPath(path, Color.White)
    drawPath(path, Color.Black, style = Stroke(width = s * 0.06f))
}

private fun Color.luminanceApprox() = 0.2126f * red + 0.7152f * green + 0.0722f * blue
