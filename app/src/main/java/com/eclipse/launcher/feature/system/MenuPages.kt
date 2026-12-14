package com.eclipse.launcher.feature.system

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.eclipse.launcher.core.design.LocalUiSounds
import com.eclipse.launcher.core.design.UiSounds

/*
 * More console menus, each laid out like that console's own home screen. Original drawings only:
 * no console logos, fonts or sounds. Text is sized from the screen height so it looks the same on every display.
 */

/** Text size as a share of the page height. */
@Composable
internal fun hs(h: Dp, f: Float): TextUnit = with(LocalDensity.current) { (h * f).toSp() }

/** Menu buttons at the edges of a page (filter, sort, favorites, exit), so no page has decorative controls. */
internal class MenuButton(val label: String, val kind: String, val action: () -> Unit)

internal fun menuButtons(p: SkinProps): List<MenuButton> {
    val fav = p.filterLabels.indexOfFirst { it.contains("Fav", ignoreCase = true) }
    return listOfNotNull(
        MenuButton("Show: ${p.filterLabels.getOrElse(p.filter) { "" }}", "filter") { p.onFilter((p.filter + 1) % p.filterLabels.size.coerceAtLeast(1)) },
        MenuButton("Sort: ${p.sortLabel}", "sort") { p.onSort() },
        if (fav >= 0) MenuButton("Favorites", "star") { p.onFilter(if (p.filter == fav) 0 else fav) } else null,
        MenuButton("Exit", "power") { p.onBack() },
    )
}

/** Small line icons shared by the menus. */
internal fun DrawScope.menuGlyph(kind: String, c: Color) {
    val w = size.width; val ctr = Offset(w / 2, size.height / 2); val sw = w * 0.09f
    when (kind) {
        "filter" -> for (k in 0..2) drawLine(c, Offset(w * 0.2f, w * (0.3f + k * 0.2f)), Offset(w * 0.8f, w * (0.3f + k * 0.2f)), sw, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        "sort" -> {
            drawLine(c, Offset(w * 0.32f, w * 0.2f), Offset(w * 0.32f, w * 0.8f), sw); drawLine(c, Offset(w * 0.68f, w * 0.2f), Offset(w * 0.68f, w * 0.8f), sw)
            drawPath(Path().apply { moveTo(w * 0.18f, w * 0.36f); lineTo(w * 0.32f, w * 0.18f); lineTo(w * 0.46f, w * 0.36f) }, c, style = Stroke(sw))
            drawPath(Path().apply { moveTo(w * 0.54f, w * 0.64f); lineTo(w * 0.68f, w * 0.82f); lineTo(w * 0.82f, w * 0.64f) }, c, style = Stroke(sw))
        }
        "star" -> {
            val path = Path(); for (k in 0 until 10) { val r = if (k % 2 == 0) w * 0.4f else w * 0.17f; val a = -Math.PI / 2 + k * Math.PI / 5
                val pt = ctr + Offset((kotlin.math.cos(a) * r).toFloat(), (kotlin.math.sin(a) * r).toFloat()); if (k == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y) }
            path.close(); drawPath(path, c)
        }
        else -> {
            drawArc(c, -60f, 300f, false, Offset(w * 0.2f, w * 0.2f), Size(w * 0.6f, w * 0.6f), style = Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            drawLine(c, Offset(w / 2, w * 0.12f), Offset(w / 2, w * 0.48f), sw, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        }
    }
}

/** Second screen: the selected game's details in the page's own colours. */
@Composable
internal fun DetailsBottom(p: SkinProps, bg: Brush, fg: Color, dim: Color, accent: Color, onAccent: Color, playLabel: String, panel: Color, round: Dp = 14.dp) {
    val cur = rememberMenuCursor(p)
    val g = p.games.getOrNull(cur.index)
    BoxWithConstraints(Modifier.fillMaxSize().background(bg).padding(horizontal = 26.dp, vertical = 20.dp)) {
        val h = maxHeight
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            Box(Modifier.weight(1.15f).fillMaxHeight().clip(RoundedCornerShape(round)).background(panel)) {
                if (g != null) GameImage(g, p, Modifier.fillMaxSize(), prefer = "hero")
                if (g?.logoPath != null) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(0.55f).fillMaxHeight(0.3f).padding(14.dp)) {
                    GameImage(g, p, Modifier.fillMaxSize(), prefer = "logo", fit = true)
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Text(g?.title ?: "", color = fg, fontSize = hs(h, 0.065f), fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = hs(h, 0.075f))
                Text(listOfNotNull(g?.releaseYear?.toString(), g?.developer, g?.genre, g?.players?.let { "$it players" }).joinToString("  ·  "),
                    color = dim, fontSize = hs(h, 0.036f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                Text(g?.description ?: "No description yet. Scrape this game to fill it in.", color = fg.copy(alpha = 0.85f), fontSize = hs(h, 0.036f),
                    lineHeight = hs(h, 0.05f), overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(top = 14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.height(h * 0.13f).widthIn(min = h * 0.4f).clip(RoundedCornerShape(50)).background(accent).clickable { g?.let(p.onPlay) }.padding(horizontal = 28.dp),
                        contentAlignment = Alignment.Center) { Text(playLabel, color = onAccent, fontSize = hs(h, 0.05f), fontWeight = FontWeight.SemiBold) }
                    Spacer(Modifier.weight(1f))
                    Text("Back", color = dim, fontSize = hs(h, 0.04f), modifier = Modifier.clickable(onClick = p.onBack).padding(8.dp))
                }
            }
        }
    }
}

// =====================================================================================================
// Switch: one row of big square tiles, the name above the selected one, round buttons, then the bottom bar.
// =====================================================================================================

private val SwitchCyan = Color(0xFF00C3E3)

@Composable
internal fun SwitchPage(p: SkinProps) {
    if (LocalConsolePart.current == ConsolePart.BOTTOM) {
        DetailsBottom(p, Brush.verticalGradient(listOf(Color(0xFFEBEBEB), Color(0xFFE0E0E0))), Color(0xFF2D2D2D), Color(0xFF6E6E6E), SwitchCyan, Color.White, "Start", Color(0xFFD0D0D0), 4.dp)
        return
    }
    val cur = rememberMenuCursor(p)
    val buttons = menuButtons(p)
    var btn by remember { mutableIntStateOf(-1) }
    val sounds = LocalUiSounds.current
    val row = rememberLazyListState()
    LaunchedEffect(cur.index) { row.animateScrollToItem((cur.index - 1).coerceAtLeast(0)) }
    val pulse by rememberInfiniteTransition(label = "sw").animateFloat(0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "swp")
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFFEBEBEB)).menuKeys(p, cur, confirm = { if (btn >= 0) { buttons[btn].action(); true } else false }) { k ->
        when (k) {
            Key.DirectionRight -> if (btn >= 0) { if (btn < buttons.size - 1) { btn++; sounds?.play(UiSounds.Kind.MOVE) }; cur.index } else (cur.index + 1).coerceAtMost(p.games.size - 1)
            Key.DirectionLeft -> if (btn >= 0) { if (btn > 0) { btn--; sounds?.play(UiSounds.Kind.MOVE) }; cur.index } else (cur.index - 1).coerceAtLeast(0)
            Key.DirectionDown -> { if (btn < 0) { btn = 0; sounds?.play(UiSounds.Kind.MOVE) }; cur.index }
            Key.DirectionUp -> { if (btn >= 0) { btn = -1; sounds?.play(UiSounds.Kind.MOVE) }; cur.index }
            else -> null
        }
    }) {
        val w = maxWidth; val h = maxHeight
        val ink = Color(0xFF2D2D2D)
        // Top: the user icon on the left; the time, Wi-Fi and battery on the right
        Box(Modifier.offset(x = w * 0.045f, y = h * 0.045f).size(h * 0.085f).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF7BD3EA), Color(0xFF3A8FD6)))).border(3.dp, Color.White, CircleShape)) {
            Canvas(Modifier.fillMaxSize()) { drawCircle(Color.White, size.width * 0.18f, Offset(size.width / 2, size.height * 0.4f)); drawArc(Color.White, 180f, 180f, true, Offset(size.width * 0.22f, size.height * 0.62f), Size(size.width * 0.56f, size.height * 0.6f)) }
        }
        Row(Modifier.align(Alignment.TopEnd).padding(top = h * 0.06f, end = w * 0.045f), verticalAlignment = Alignment.CenterVertically) {
            LiveClock(ink, hs(h, 0.042f).value, FontWeight.Normal)
            Spacer(Modifier.width(18.dp))
            Canvas(Modifier.size(h * 0.045f)) { for (k in 0..2) drawArc(ink, 225f, 90f, false, Offset(size.width * (0.5f - 0.17f * (k + 1)), size.height * (0.75f - 0.17f * (k + 1))), Size(size.width * 0.34f * (k + 1), size.height * 0.34f * (k + 1)), style = Stroke(size.width * 0.09f)); drawCircle(ink, size.width * 0.07f, Offset(size.width / 2, size.height * 0.75f)) }
            Spacer(Modifier.width(14.dp))
            BatteryIcon(ink, ink, h * 0.06f)
        }
        // The selected game's name, in the accent colour, above its tile
        val tile = h * 0.37f; val gap = h * 0.014f
        val g = p.games.getOrNull(cur.index)
        if (btn < 0 && g != null) Text(g.title, color = SwitchCyan, fontSize = hs(h, 0.04f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.offset(x = w * 0.075f + (tile + gap) * (cur.index - row.firstVisibleItemIndex).coerceIn(0, 6), y = h * 0.19f).widthIn(max = w * 0.6f))
        LazyRow(state = row, modifier = Modifier.fillMaxWidth().offset(y = h * 0.255f).height(tile + 12.dp),
            contentPadding = PaddingValues(start = w * 0.075f, end = w * 0.4f), horizontalArrangement = Arrangement.spacedBy(gap)) {
            items(p.games.size) { i ->
                val sel = i == cur.index && btn < 0
                Box(Modifier.size(tile).then(if (sel) Modifier.border(h * 0.009f, lerp(SwitchCyan, Color(0xFF7EEBFF), pulse), RoundedCornerShape(3.dp)).padding(h * 0.016f) else Modifier.padding(h * 0.016f))
                    .shadow(if (sel) 6.dp else 2.dp, RoundedCornerShape(2.dp)).menuTap(p, cur, i)) {
                    GameImage(p.games[i], p, Modifier.fillMaxSize(), prefer = "cover")
                }
            }
        }
        // Round buttons: filter, sort, favorites, exit
        Row(Modifier.align(Alignment.TopCenter).offset(y = h * 0.7f), horizontalArrangement = Arrangement.spacedBy(h * 0.04f)) {
            val colors = listOf(Color(0xFFE60012), Color(0xFFF26B1D), Color(0xFF1E88E5), Color(0xFF6E6E6E))
            buttons.forEachIndexed { i, b ->
                val sel = btn == i
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(h * 0.105f).then(if (sel) Modifier.border(h * 0.007f, SwitchCyan, CircleShape).padding(h * 0.01f) else Modifier).shadow(3.dp, CircleShape).clip(CircleShape)
                        .background(Color.White).clickable { b.action() }, contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize(0.5f)) { menuGlyph(b.kind, colors[i % colors.size]) }
                    }
                    Text(if (sel) b.label else "", color = SwitchCyan, fontSize = hs(h, 0.03f), maxLines = 1, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        // Bottom bar
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = h * 0.1f).padding(horizontal = w * 0.03f).height(1.dp).background(Color(0xFFBFBFBF)))
        Row(Modifier.align(Alignment.BottomStart).padding(start = w * 0.05f, bottom = h * 0.035f), verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(h * 0.05f, h * 0.045f)) {
                drawRoundRect(Color(0xFF00B6E8), Offset.Zero, Size(size.width * 0.42f, size.height), CornerRadius(size.width * 0.2f))
                drawRoundRect(Color(0xFFFF4554), Offset(size.width * 0.58f, 0f), Size(size.width * 0.42f, size.height), CornerRadius(size.width * 0.2f))
            }
        }
        Row(Modifier.align(Alignment.BottomEnd).padding(end = w * 0.05f, bottom = h * 0.03f), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(h * 0.045f).clip(CircleShape).background(ink), contentAlignment = Alignment.Center) { Text("A", color = Color.White, fontSize = hs(h, 0.028f), fontWeight = FontWeight.Bold) }
            Text("  " + if (btn >= 0) "OK" else "Start", color = ink, fontSize = hs(h, 0.032f))
        }
    }
}

// =====================================================================================================
// PS4: blue waves, function icons on top, a row of squares where the selected one is big, its name and Start below.
// =====================================================================================================

@Composable
internal fun Ps4Page(p: SkinProps) {
    val blue = Brush.verticalGradient(listOf(Color(0xFF0A2B66), Color(0xFF1D5FB0), Color(0xFF2C7CD0)))
    if (LocalConsolePart.current == ConsolePart.BOTTOM) { DetailsBottom(p, blue, Color.White, Color.White.copy(alpha = 0.7f), Color.White, Color(0xFF0A2B66), "Start", Color.Black.copy(alpha = 0.25f), 4.dp); return }
    val cur = rememberMenuCursor(p)
    val buttons = menuButtons(p)
    var btn by remember { mutableIntStateOf(-1) }
    val sounds = LocalUiSounds.current
    val row = rememberLazyListState()
    LaunchedEffect(cur.index) { row.animateScrollToItem(cur.index) }
    BoxWithConstraints(Modifier.fillMaxSize().background(blue).menuKeys(p, cur, confirm = { if (btn >= 0) { buttons[btn].action(); true } else false }) { k ->
        when (k) {
            Key.DirectionRight -> if (btn >= 0) { if (btn < buttons.size - 1) { btn++; sounds?.play(UiSounds.Kind.MOVE) }; cur.index } else (cur.index + 1).coerceAtMost(p.games.size - 1)
            Key.DirectionLeft -> if (btn >= 0) { if (btn > 0) { btn--; sounds?.play(UiSounds.Kind.MOVE) }; cur.index } else (cur.index - 1).coerceAtLeast(0)
            Key.DirectionUp -> { if (btn < 0) { btn = 0; sounds?.play(UiSounds.Kind.MOVE) }; cur.index }
            Key.DirectionDown -> { if (btn >= 0) { btn = -1; sounds?.play(UiSounds.Kind.MOVE) }; cur.index }
            else -> null
        }
    }) {
        val w = maxWidth; val h = maxHeight
        // Soft light bands across the middle, like the PS4 theme
        Canvas(Modifier.fillMaxSize()) {
            for (k in 0..3) {
                val y0 = size.height * (0.55f + k * 0.07f)
                val path = Path().apply { moveTo(0f, y0); cubicTo(size.width * 0.3f, y0 - size.height * 0.12f, size.width * 0.6f, y0 + size.height * 0.1f, size.width, y0 - size.height * 0.04f) }
                drawPath(path, Color.White.copy(alpha = 0.06f + k * 0.02f), style = Stroke(size.height * (0.004f + k * 0.002f)))
            }
        }
        // Function icons along the top, the time on the right
        Row(Modifier.offset(x = w * 0.07f, y = h * 0.06f), horizontalArrangement = Arrangement.spacedBy(h * 0.045f), verticalAlignment = Alignment.CenterVertically) {
            buttons.forEachIndexed { i, b ->
                val sel = btn == i
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(h * 0.075f).clip(RoundedCornerShape(6.dp)).background(if (sel) Color.White.copy(alpha = 0.25f) else Color.Transparent)
                        .then(if (sel) Modifier.border(2.dp, Color.White, RoundedCornerShape(6.dp)) else Modifier).clickable { b.action() }, contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize(0.6f)) { menuGlyph(b.kind, Color.White.copy(alpha = if (sel) 1f else 0.7f)) }
                    }
                }
            }
            if (btn >= 0) Text(buttons[btn].label, color = Color.White, fontSize = hs(h, 0.032f))
        }
        Row(Modifier.align(Alignment.TopEnd).padding(top = h * 0.07f, end = w * 0.05f), verticalAlignment = Alignment.CenterVertically) {
            LiveClock(Color.White, hs(h, 0.036f).value, FontWeight.Light)
        }
        // The row: selected tile big on the left, the rest smaller, top-aligned
        val big = h * 0.3f; val small = h * 0.2f
        LazyRow(state = row, modifier = Modifier.fillMaxWidth().offset(y = h * 0.24f).height(big + 8.dp),
            contentPadding = PaddingValues(start = w * 0.07f, end = w * 0.6f), horizontalArrangement = Arrangement.spacedBy(h * 0.018f), verticalAlignment = Alignment.Top) {
            items(p.games.size) { i ->
                val sel = i == cur.index
                val s by animateDpAsState(if (sel) big else small, spring(0.85f, 600f), label = "ps4t")
                Box(Modifier.size(s).shadow(if (sel) 14.dp else 3.dp, RoundedCornerShape(2.dp))
                    .then(if (sel && btn < 0) Modifier.border(3.dp, Color.White, RoundedCornerShape(2.dp)) else Modifier).menuTap(p, cur, i)) {
                    GameImage(p.games[i], p, Modifier.fillMaxSize(), prefer = "cover")
                }
            }
        }
        // Name, Start, and the info line below the row
        val g = p.games.getOrNull(cur.index)
        Column(Modifier.offset(x = w * 0.07f, y = h * 0.6f)) {
            Text(g?.title ?: "", color = Color.White, fontSize = hs(h, 0.052f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = w * 0.8f))
            Spacer(Modifier.height(h * 0.025f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.height(h * 0.075f).width(h * 0.3f).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = if (btn < 0) 0.95f else 0.5f)).clickable { g?.let(p.onPlay) },
                    contentAlignment = Alignment.Center) { Text("Start", color = Color(0xFF0A2B66), fontSize = hs(h, 0.034f), fontWeight = FontWeight.Medium) }
                Spacer(Modifier.width(20.dp))
                Text(listOfNotNull(g?.releaseYear?.toString(), g?.developer, g?.takeIf { it.playSeconds >= 60 }?.let { playLine(it) }).joinToString("   "), color = Color.White.copy(alpha = 0.75f), fontSize = hs(h, 0.03f), maxLines = 1)
            }
        }
    }
}

// =====================================================================================================
// PS5-style (Remote Play): the selected game's art fills the screen, small tiles across the top, Play below.
// =====================================================================================================

@Composable
internal fun Ps5Page(p: SkinProps) {
    if (LocalConsolePart.current == ConsolePart.BOTTOM) { DetailsBottom(p, Brush.verticalGradient(listOf(Color(0xFF0E0F14), Color(0xFF1A1C25))), Color.White, Color.White.copy(alpha = 0.65f), Color.White, Color.Black, "Play", Color(0xFF22252F), 18.dp); return }
    val cur = rememberMenuCursor(p)
    val buttons = menuButtons(p)
    var btn by remember { mutableIntStateOf(-1) }
    val sounds = LocalUiSounds.current
    val row = rememberLazyListState()
    LaunchedEffect(cur.index) { row.animateScrollToItem(cur.index) }
    val g = p.games.getOrNull(cur.index)
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF0E0F14)).menuKeys(p, cur, confirm = { if (btn >= 0) { buttons[btn].action(); true } else false }) { k ->
        when (k) {
            Key.DirectionRight -> if (btn >= 0) { if (btn < buttons.size - 1) { btn++; sounds?.play(UiSounds.Kind.MOVE) }; cur.index } else (cur.index + 1).coerceAtMost(p.games.size - 1)
            Key.DirectionLeft -> if (btn >= 0) { if (btn > 0) { btn--; sounds?.play(UiSounds.Kind.MOVE) }; cur.index } else (cur.index - 1).coerceAtLeast(0)
            Key.DirectionUp -> { if (btn < 0) { btn = 0; sounds?.play(UiSounds.Kind.MOVE) }; cur.index }
            Key.DirectionDown -> { if (btn >= 0) { btn = -1; sounds?.play(UiSounds.Kind.MOVE) }; cur.index }
            else -> null
        }
    }) {
        val w = maxWidth; val h = maxHeight
        androidx.compose.animation.Crossfade(g?.uri, animationSpec = tween(350), label = "ps5bg") { uri ->
            val gg = p.games.firstOrNull { it.uri == uri }
            if (gg != null) GameImage(gg, p, Modifier.fillMaxSize(), prefer = "hero", plain = true)
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.55f), 0.35f to Color.Transparent, 0.6f to Color.Black.copy(alpha = 0.25f), 1f to Color.Black.copy(alpha = 0.85f))))
        // Top: Games | Media, then the icons and the time
        Row(Modifier.offset(x = w * 0.045f, y = h * 0.04f), verticalAlignment = Alignment.CenterVertically) {
            Text("Games", color = Color.White, fontSize = hs(h, 0.034f), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(28.dp))
            Text(p.system.name, color = Color.White.copy(alpha = 0.55f), fontSize = hs(h, 0.034f))
        }
        Row(Modifier.align(Alignment.TopEnd).padding(top = h * 0.035f, end = w * 0.04f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(h * 0.03f)) {
            buttons.forEachIndexed { i, b ->
                val sel = btn == i
                Box(Modifier.size(h * 0.06f).clip(CircleShape).background(if (sel) Color.White else Color.Transparent).clickable { b.action() }, contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize(0.6f)) { menuGlyph(b.kind, if (sel) Color.Black else Color.White) }
                }
            }
            LiveClock(Color.White, hs(h, 0.034f).value, FontWeight.Normal)
        }
        // Tiles: small squares, the selected one bigger with its name beside it
        val small = h * 0.115f; val big = h * 0.15f
        LazyRow(state = row, modifier = Modifier.fillMaxWidth().offset(y = h * 0.14f).height(big + 4.dp),
            contentPadding = PaddingValues(start = w * 0.045f, end = w * 0.5f), horizontalArrangement = Arrangement.spacedBy(h * 0.016f), verticalAlignment = Alignment.CenterVertically) {
            items(p.games.size) { i ->
                val sel = i == cur.index
                val s by animateDpAsState(if (sel) big else small, spring(0.85f, 700f), label = "ps5t")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(s).clip(RoundedCornerShape(10.dp)).then(if (sel && btn < 0) Modifier.border(3.dp, Color.White, RoundedCornerShape(10.dp)) else Modifier).menuTap(p, cur, i)) {
                        GameImage(p.games[i], p, Modifier.fillMaxSize(), prefer = "cover")
                    }
                    if (sel) Text(p.games[i].title, color = Color.White, fontSize = hs(h, 0.03f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 14.dp).widthIn(max = w * 0.25f))
                }
            }
        }
        // Logo or name, then Play and the more button
        Column(Modifier.align(Alignment.BottomStart).padding(start = w * 0.045f, bottom = h * 0.12f)) {
            if (g?.logoPath != null) GameImage(g, p, Modifier.height(h * 0.18f).width(w * 0.35f), prefer = "logo", fit = true)
            else Text(g?.title ?: "", color = Color.White, fontSize = hs(h, 0.07f), fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = w * 0.6f))
            Spacer(Modifier.height(h * 0.035f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.height(h * 0.085f).width(h * 0.42f).clip(RoundedCornerShape(50)).background(Color.White).clickable { g?.let(p.onPlay) }, contentAlignment = Alignment.Center) {
                    Text("Play", color = Color.Black, fontSize = hs(h, 0.036f), fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.width(16.dp))
                g?.takeIf { it.playSeconds >= 60 }?.let { Text(playLine(it), color = Color.White.copy(alpha = 0.75f), fontSize = hs(h, 0.03f)) }
            }
        }
    }
}

// =====================================================================================================
// Xbox 360 (2011 dashboard): light grey, lower-case tabs across the top, wide tiles in two rows, green focus.
// =====================================================================================================

private val XGreen = Color(0xFF7CB82F)

@Composable
internal fun Xbox360Page(p: SkinProps) {
    val light = Brush.verticalGradient(listOf(Color(0xFFF2F2F2), Color(0xFFDCDCDC)))
    if (LocalConsolePart.current == ConsolePart.BOTTOM) { DetailsBottom(p, light, Color(0xFF2A2A2A), Color(0xFF777777), XGreen, Color.White, "play", Color(0xFFCFCFCF), 0.dp); return }
    val cur = rememberMenuCursor(p)
    val rows = 2
    val grid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    LaunchedEffect(cur.index) { grid.animateScrollToItem((cur.index / rows * rows - rows).coerceAtLeast(0)) }
    BoxWithConstraints(Modifier.fillMaxSize().background(light).menuKeys(p, cur) { k ->
        when (k) {
            Key.DirectionRight -> (cur.index + rows).coerceAtMost(p.games.size - 1)
            Key.DirectionLeft -> (cur.index - rows).coerceAtLeast(0)
            Key.DirectionDown -> if (cur.index % rows < rows - 1) (cur.index + 1).coerceAtMost(p.games.size - 1) else cur.index
            Key.DirectionUp -> if (cur.index % rows > 0) cur.index - 1 else { p.onFilter((p.filter + 1) % p.filterLabels.size); cur.index }
            else -> null
        }
    }) {
        val w = maxWidth; val h = maxHeight
        // Pale shapes in the background
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Color.White.copy(alpha = 0.5f), size.height * 0.7f, Offset(size.width * 0.85f, size.height * 0.1f))
            drawCircle(Color.White.copy(alpha = 0.35f), size.height * 0.5f, Offset(size.width * 0.1f, size.height * 1.05f))
        }
        // Tabs: the filters, lower-case, the current one dark; tap or press up to switch
        Row(Modifier.offset(x = w * 0.06f, y = h * 0.09f), horizontalArrangement = Arrangement.spacedBy(w * 0.03f), verticalAlignment = Alignment.Bottom) {
            p.filterLabels.forEachIndexed { i, l ->
                Text(l.lowercase(), color = if (i == p.filter) Color(0xFF2A2A2A) else Color(0xFF9A9A9A), fontSize = hs(h, if (i == p.filter) 0.07f else 0.045f),
                    fontWeight = FontWeight.Light, modifier = Modifier.clickable { p.onFilter(i) })
            }
            Text("sort: ${p.sortLabel.lowercase()}", color = Color(0xFF9A9A9A), fontSize = hs(h, 0.045f), fontWeight = FontWeight.Light, modifier = Modifier.clickable(onClick = p.onSort))
            Text("back", color = Color(0xFF9A9A9A), fontSize = hs(h, 0.045f), fontWeight = FontWeight.Light, modifier = Modifier.clickable(onClick = p.onBack))
        }
        Row(Modifier.align(Alignment.TopEnd).padding(top = h * 0.05f, end = w * 0.05f)) { LiveClock(Color(0xFF555555), hs(h, 0.034f).value, FontWeight.Light) }
        // Tiles
        val tileH = h * 0.27f; val tileW = tileH * 1.6f
        androidx.compose.foundation.lazy.grid.LazyHorizontalGrid(androidx.compose.foundation.lazy.grid.GridCells.Fixed(rows), state = grid,
            modifier = Modifier.fillMaxWidth().offset(y = h * 0.25f).height(tileH * 2 + h * 0.1f),
            contentPadding = PaddingValues(start = w * 0.06f, end = w * 0.3f), horizontalArrangement = Arrangement.spacedBy(h * 0.02f), verticalArrangement = Arrangement.spacedBy(h * 0.02f)) {
            items(p.games.size) { i ->
                val sel = i == cur.index
                val s by animateFloatAsState(if (sel) 1.04f else 1f, spring(0.7f, 800f), label = "xt")
                Column(Modifier.width(tileW).menuTap(p, cur, i)) {
                    Box(Modifier.width(tileW).height(tileH * 0.82f).scale(s).then(if (sel) Modifier.border(4.dp, XGreen) else Modifier).shadow(if (sel) 8.dp else 1.dp)) {
                        GameImage(p.games[i], p, Modifier.fillMaxSize(), prefer = "hero")
                    }
                    Text(p.games[i].title, color = if (sel) Color(0xFF2A2A2A) else Color(0xFF6A6A6A), fontSize = hs(h, 0.028f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        // Button prompts in the controller's colours
        Row(Modifier.align(Alignment.BottomStart).padding(start = w * 0.06f, bottom = h * 0.04f), verticalAlignment = Alignment.CenterVertically) {
            listOf("A" to Color(0xFF5DB82F) to "select", "B" to Color(0xFFE0302C) to "back").forEach { (k, label) ->
                Box(Modifier.size(h * 0.045f).clip(CircleShape).background(k.second), contentAlignment = Alignment.Center) { Text(k.first, color = Color.White, fontSize = hs(h, 0.026f), fontWeight = FontWeight.Bold) }
                Text("  $label     ", color = Color(0xFF555555), fontSize = hs(h, 0.028f))
            }
        }
    }
}

// =====================================================================================================
// GameCube: deep indigo, a turning see-through cube, the games in purple bars, the green A / red B prompts.
// =====================================================================================================

private val GcIndigo = Color(0xFF3A2C8E)

@Composable
internal fun GameCubePage(p: SkinProps) {
    val bg = Brush.radialGradient(listOf(Color(0xFF4A3AA8), Color(0xFF231763), Color(0xFF0E0930)))
    if (LocalConsolePart.current == ConsolePart.BOTTOM) { DetailsBottom(p, bg, Color.White, Color(0xFFB9B0F0), Color(0xFF4CC24C), Color.White, "Start", Color(0xFF1A1250), 10.dp); return }
    val cur = rememberMenuCursor(p)
    val list = rememberLazyListState()
    LaunchedEffect(cur.index) { list.animateScrollToItem((cur.index - 2).coerceAtLeast(0)) }
    val spin by rememberInfiniteTransition(label = "gc").animateFloat(0f, 360f, infiniteRepeatable(tween(16_000, easing = LinearEasing)), label = "gcs")
    BoxWithConstraints(Modifier.fillMaxSize().background(bg).menuKeys(p, cur) { k ->
        when (k) {
            Key.DirectionDown -> (cur.index + 1).coerceAtMost(p.games.size - 1)
            Key.DirectionUp -> (cur.index - 1).coerceAtLeast(0)
            Key.DirectionLeft -> { p.onFilter((p.filter + p.filterLabels.size - 1) % p.filterLabels.size); cur.index }
            Key.DirectionRight -> { p.onFilter((p.filter + 1) % p.filterLabels.size); cur.index }
            else -> null
        }
    }) {
        val w = maxWidth; val h = maxHeight
        // Faint grid floor
        Canvas(Modifier.fillMaxSize()) {
            val step = size.height / 14f
            var x = 0f; while (x < size.width) { drawLine(Color.White.copy(alpha = 0.04f), Offset(x, 0f), Offset(x, size.height), 1.5f); x += step }
            var y = 0f; while (y < size.height) { drawLine(Color.White.copy(alpha = 0.04f), Offset(0f, y), Offset(size.width, y), 1.5f); y += step }
        }
        // The cube, turning slowly, with the selected game's cover on its front
        val g = p.games.getOrNull(cur.index)
        Box(Modifier.offset(x = w * 0.06f, y = h * 0.2f).size(h * 0.56f)) {
            Canvas(Modifier.fillMaxSize()) { drawGcCube(spin) }
            if (g != null) Box(Modifier.align(Alignment.Center).size(h * 0.24f).shadow(10.dp, RoundedCornerShape(6.dp)).clip(RoundedCornerShape(6.dp))) {
                GameImage(g, p, Modifier.fillMaxSize(), prefer = "cover")
            }
        }
        // Header
        Text(p.system.name, color = Color.White, fontSize = hs(h, 0.05f), fontWeight = FontWeight.Bold, modifier = Modifier.offset(x = w * 0.06f, y = h * 0.06f))
        Row(Modifier.align(Alignment.TopEnd).padding(top = h * 0.07f, end = w * 0.05f), verticalAlignment = Alignment.CenterVertically) {
            Text(p.filterLabels.getOrElse(p.filter) { "" } + "   ", color = Color(0xFFB9B0F0), fontSize = hs(h, 0.03f), modifier = Modifier.clickable { p.onFilter((p.filter + 1) % p.filterLabels.size) })
            LiveClock(Color.White, hs(h, 0.036f).value, FontWeight.Normal)
        }
        // Game bars
        androidx.compose.foundation.lazy.LazyColumn(state = list, modifier = Modifier.offset(x = w * 0.46f, y = h * 0.17f).width(w * 0.48f).height(h * 0.64f),
            verticalArrangement = Arrangement.spacedBy(h * 0.018f)) {
            items(p.games.size) { i ->
                val sel = i == cur.index
                val gi = p.games[i]
                Row(Modifier.fillMaxWidth().height(h * 0.1f).clip(RoundedCornerShape(50))
                    .background(if (sel) Brush.horizontalGradient(listOf(Color(0xFF8D7CF0), Color(0xFF5B49C9))) else Brush.horizontalGradient(listOf(Color(0xFF2E2378), Color(0xFF241B63))))
                    .then(if (sel) Modifier.border(2.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(50)) else Modifier).menuTap(p, cur, i)
                    .padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(h * 0.03f).clip(RoundedCornerShape(3.dp)).background(if (sel) Color.White else Color(0xFF6A5BD0)))
                    Text(gi.title, color = Color.White.copy(alpha = if (sel) 1f else 0.75f), fontSize = hs(h, 0.034f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 16.dp).weight(1f))
                    gi.releaseYear?.let { Text("$it", color = Color.White.copy(alpha = 0.6f), fontSize = hs(h, 0.026f)) }
                }
            }
        }
        // Prompts: big green A, small red B
        Row(Modifier.align(Alignment.BottomEnd).padding(end = w * 0.05f, bottom = h * 0.05f), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(h * 0.065f).clip(CircleShape).background(Color(0xFF3FB34F)), contentAlignment = Alignment.Center) { Text("A", color = Color.White, fontSize = hs(h, 0.034f), fontWeight = FontWeight.Bold) }
            Text("  Start      ", color = Color.White, fontSize = hs(h, 0.03f))
            Box(Modifier.size(h * 0.045f).clip(CircleShape).background(Color(0xFFE23B3B)).clickable(onClick = p.onBack), contentAlignment = Alignment.Center) { Text("B", color = Color.White, fontSize = hs(h, 0.026f), fontWeight = FontWeight.Bold) }
            Text("  Back", color = Color.White, fontSize = hs(h, 0.03f))
        }
    }
}

/** A see-through cube turning around its vertical axis, drawn with simple projection. */
private fun DrawScope.drawGcCube(deg: Float) {
    val c = Offset(size.width / 2, size.height / 2); val s = size.minDimension * 0.3f
    val a = Math.toRadians(deg.toDouble() + 35.0); val tilt = Math.toRadians(-28.0)
    val pts = listOf(-1f, 1f).flatMap { x -> listOf(-1f, 1f).flatMap { y -> listOf(-1f, 1f).map { z -> Triple(x, y, z) } } }.map { (x, y, z) ->
        val x1 = x * kotlin.math.cos(a) - z * kotlin.math.sin(a); val z1 = x * kotlin.math.sin(a) + z * kotlin.math.cos(a)
        val y2 = y * kotlin.math.cos(tilt) - z1 * kotlin.math.sin(tilt); val z2 = y * kotlin.math.sin(tilt) + z1 * kotlin.math.cos(tilt)
        val persp = 1f / (1f + (z2.toFloat() * 0.08f))
        Offset(c.x + x1.toFloat() * s * persp, c.y + y2.toFloat() * s * persp)
    }
    val faces = listOf(listOf(0, 1, 3, 2), listOf(4, 5, 7, 6), listOf(0, 1, 5, 4), listOf(2, 3, 7, 6), listOf(0, 2, 6, 4), listOf(1, 3, 7, 5))
    faces.forEach { f ->
        val path = Path().apply { moveTo(pts[f[0]].x, pts[f[0]].y); f.drop(1).forEach { lineTo(pts[it].x, pts[it].y) }; close() }
        drawPath(path, GcIndigo.copy(alpha = 0.22f)); drawPath(path, Color(0xFFB9AEFF).copy(alpha = 0.7f), style = Stroke(size.minDimension * 0.008f))
    }
    drawCircle(Brush.radialGradient(listOf(Color(0xFF9C8CFF).copy(alpha = 0.35f), Color.Transparent), c, s * 1.8f), s * 1.8f, c)
}

// =====================================================================================================
// PS2: black space with blue light towers, "Browser" at the top, slabs in a row with the name under the selected one.
// =====================================================================================================

@Composable
internal fun Ps2Page(p: SkinProps) {
    val deep = Brush.verticalGradient(listOf(Color(0xFF000004), Color(0xFF040A24), Color(0xFF0A1B4A)))
    if (LocalConsolePart.current == ConsolePart.BOTTOM) { DetailsBottom(p, deep, Color(0xFFDCE6FF), Color(0xFF7F95C8), Color(0xFF3D6CE0), Color.White, "Start", Color(0xFF0A1433), 4.dp); return }
    val cur = rememberMenuCursor(p)
    val row = rememberLazyListState()
    LaunchedEffect(cur.index) { row.animateScrollToItem((cur.index - 2).coerceAtLeast(0)) }
    val drift by rememberInfiniteTransition(label = "ps2").animateFloat(0f, 1f, infiniteRepeatable(tween(9000), RepeatMode.Reverse), label = "ps2d")
    val bob by rememberInfiniteTransition(label = "ps2b").animateFloat(-1f, 1f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "ps2bb")
    BoxWithConstraints(Modifier.fillMaxSize().background(deep).menuKeys(p, cur) { k ->
        when (k) {
            Key.DirectionRight -> (cur.index + 1).coerceAtMost(p.games.size - 1)
            Key.DirectionLeft -> (cur.index - 1).coerceAtLeast(0)
            Key.DirectionDown -> { p.onFilter((p.filter + 1) % p.filterLabels.size); cur.index }
            Key.DirectionUp -> { p.onSort(); cur.index }
            else -> null
        }
    }) {
        val w = maxWidth; val h = maxHeight
        // Light towers in perspective
        Canvas(Modifier.fillMaxSize()) {
            val horizon = size.height * 0.62f
            val rnd = java.util.Random(7)
            for (k in 0 until 26) {
                val depth = rnd.nextFloat()
                val x = size.width * (rnd.nextFloat() * 1.2f - 0.1f) + drift * size.width * 0.02f * (1 - depth)
                val tw = size.width * (0.01f + 0.03f * (1 - depth)); val th = size.height * (0.12f + 0.5f * rnd.nextFloat()) * (1 - depth * 0.6f)
                val top = horizon - th
                drawRect(Brush.verticalGradient(listOf(Color(0xFF6E9BFF).copy(alpha = 0.55f * (1 - depth) + 0.1f), Color(0xFF1B3D9A).copy(alpha = 0.05f)), top, horizon), Offset(x, top), Size(tw, th))
                drawRect(Color(0xFFBFD3FF).copy(alpha = 0.5f * (1 - depth)), Offset(x, top), Size(tw, size.height * 0.004f))
            }
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF0A1B4A).copy(alpha = 0.9f)), horizon - size.height * 0.1f, size.height), Offset(0f, horizon - size.height * 0.1f), Size(size.width, size.height))
        }
        Text("Browser", color = Color(0xFFDCE6FF), fontSize = hs(h, 0.055f), fontWeight = FontWeight.Light, modifier = Modifier.offset(x = w * 0.06f, y = h * 0.06f))
        Text(p.filterLabels.getOrElse(p.filter) { "" } + "  ·  " + p.sortLabel, color = Color(0xFF7F95C8), fontSize = hs(h, 0.028f), modifier = Modifier.offset(x = w * 0.06f, y = h * 0.14f).clickable { p.onFilter((p.filter + 1) % p.filterLabels.size) })
        Row(Modifier.align(Alignment.TopEnd).padding(top = h * 0.07f, end = w * 0.05f)) { LiveClock(Color(0xFFDCE6FF), hs(h, 0.034f).value, FontWeight.Light) }
        // Slabs
        val slab = h * 0.22f
        LazyRow(state = row, modifier = Modifier.fillMaxWidth().offset(y = h * 0.33f).height(slab * 1.6f),
            contentPadding = PaddingValues(horizontal = w * 0.08f), horizontalArrangement = Arrangement.spacedBy(w * 0.035f), verticalAlignment = Alignment.CenterVertically) {
            items(p.games.size) { i ->
                val sel = i == cur.index
                val s by animateFloatAsState(if (sel) 1.25f else 0.9f, spring(0.75f, 400f), label = "ps2s")
                Box(Modifier.size(slab).offset(y = if (sel) (bob * 6).dp else 0.dp).scale(s).menuTap(p, cur, i)) {
                    // A thick slab: an edge underneath, the face on top
                    Box(Modifier.fillMaxSize().offset(x = 6.dp, y = 8.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF15265E)))
                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)).border(2.dp, if (sel) Color(0xFFBFD3FF) else Color(0xFF3A5AA8), RoundedCornerShape(8.dp))) {
                        GameImage(p.games[i], p, Modifier.fillMaxSize(), prefer = "cover")
                        if (!sel) Box(Modifier.fillMaxSize().background(Color(0xFF0A1B4A).copy(alpha = 0.45f)))
                    }
                }
            }
        }
        val g = p.games.getOrNull(cur.index)
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = h * 0.09f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(g?.title ?: "", color = Color.White, fontSize = hs(h, 0.045f), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = w * 0.8f))
            Text(listOfNotNull(g?.releaseYear?.toString(), g?.developer).joinToString("  ·  "), color = Color(0xFF7F95C8), fontSize = hs(h, 0.028f), modifier = Modifier.padding(top = 6.dp))
        }
        Row(Modifier.align(Alignment.BottomEnd).padding(end = w * 0.05f, bottom = h * 0.04f), verticalAlignment = Alignment.CenterVertically) {
            Text("✕ Enter    △ Sort    ○ Back", color = Color(0xFFB7C6EC), fontSize = hs(h, 0.028f), modifier = Modifier.clickable(onClick = p.onBack))
        }
    }
}
