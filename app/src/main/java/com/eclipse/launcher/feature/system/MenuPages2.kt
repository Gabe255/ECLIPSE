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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.eclipse.launcher.core.design.LocalUiSounds
import com.eclipse.launcher.core.design.UiSounds

// =====================================================================================================
// PS1: the memory card screen. A grid of 15 blocks per card, the selected game's details beside it.
// =====================================================================================================

@Composable
internal fun Ps1Page(p: SkinProps) {
    val bg = Brush.radialGradient(listOf(Color(0xFF3A4152), Color(0xFF1A1E28), Color(0xFF07080C)))
    if (LocalConsolePart.current == ConsolePart.BOTTOM) { DetailsBottom(p, bg, Color.White, Color(0xFFAEB6C8), Color(0xFFD9DCE3), Color(0xFF1A1E28), "START", Color(0xFF111319), 2.dp); return }
    val cur = rememberMenuCursor(p)
    val per = 15; val cols = 3
    val pages = ((p.games.size + per - 1) / per).coerceAtLeast(1)
    BoxWithConstraints(Modifier.fillMaxSize().background(bg).menuKeys(p, cur) { k ->
        val inPage = cur.index % per; val col = inPage % cols; val page = cur.index / per
        when (k) {
            Key.DirectionRight -> if (col < cols - 1) cur.index + 1 else if (page < pages - 1) (page + 1) * per + (inPage / cols) * cols else null
            Key.DirectionLeft -> if (col > 0) cur.index - 1 else if (page > 0) (page - 1) * per + (inPage / cols) * cols + cols - 1 else null
            Key.DirectionDown -> if (inPage + cols < per) cur.index + cols else null
            Key.DirectionUp -> if (inPage >= cols) cur.index - cols else null
            else -> null
        }?.coerceAtMost(p.games.size - 1)
    }) {
        val w = maxWidth; val h = maxHeight
        // Faint diagonal lines
        Canvas(Modifier.fillMaxSize()) {
            var x = -size.height; while (x < size.width) { drawLine(Color.White.copy(alpha = 0.025f), Offset(x, size.height), Offset(x + size.height, 0f), 2f); x += size.height * 0.04f }
        }
        // Title plate
        Box(Modifier.align(Alignment.TopCenter).padding(top = h * 0.05f).height(h * 0.09f).width(w * 0.5f).clip(RoundedCornerShape(4.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFE9EBF0), Color(0xFF9AA0AE)))), contentAlignment = Alignment.Center) {
            Text("MEMORY CARD", color = Color(0xFF1C2030), fontSize = hs(h, 0.05f), fontWeight = FontWeight.Black, letterSpacing = hs(h, 0.006f))
        }
        val page = cur.index / per
        // The card: 3 × 5 blocks
        Column(Modifier.offset(x = w * 0.08f, y = h * 0.2f).width(w * 0.36f).height(h * 0.66f).clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF0B0D12)).border(3.dp, Color(0xFF9AA0AE), RoundedCornerShape(6.dp)).padding(h * 0.02f), verticalArrangement = Arrangement.spacedBy(h * 0.012f)) {
            Text("CARD ${page + 1} / $pages", color = Color(0xFFAEB6C8), fontSize = hs(h, 0.028f), fontWeight = FontWeight.Bold)
            for (r in 0 until per / cols) Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(h * 0.012f)) {
                for (c in 0 until cols) {
                    val i = page * per + r * cols + c
                    val g = p.games.getOrNull(i)
                    val sel = g != null && i == cur.index
                    Box(Modifier.weight(1f).fillMaxHeight().border(if (sel) 3.dp else 1.dp, if (sel) Color.White else Color(0xFF3A4152))
                        .background(Color(0xFF151821)).then(if (g != null) Modifier.menuTap(p, cur, i) else Modifier)) {
                        if (g != null) GameImage(g, p, Modifier.fillMaxSize().padding(3.dp), prefer = "cover")
                        if (g != null && !sel) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)))
                    }
                }
            }
        }
        // Details of the selected save, PS1-style: white text in black boxes
        val g = p.games.getOrNull(cur.index)
        Column(Modifier.offset(x = w * 0.5f, y = h * 0.2f).width(w * 0.42f)) {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(Color.Black).border(2.dp, Color(0xFF9AA0AE), RoundedCornerShape(4.dp)).padding(h * 0.025f)) {
                Text(g?.title?.uppercase() ?: "", color = Color.White, fontSize = hs(h, 0.04f), fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(h * 0.03f))
            Row {
                if (g != null) Box(Modifier.size(h * 0.3f).border(2.dp, Color(0xFF9AA0AE))) { GameImage(g, p, Modifier.fillMaxSize().padding(4.dp), prefer = "cover") }
                Column(Modifier.padding(start = 20.dp)) {
                    listOfNotNull(g?.releaseYear?.let { "YEAR  $it" }, g?.developer?.uppercase(), g?.takeIf { it.playSeconds >= 60 }?.let { playLine(it).uppercase() }).forEach {
                        Text(it, color = Color(0xFFD9DCE3), fontSize = hs(h, 0.03f), fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
                    }
                }
            }
            Spacer(Modifier.height(h * 0.04f))
            // The bottom commands, like COPY / DELETE / EXIT
            Row(horizontalArrangement = Arrangement.spacedBy(h * 0.02f)) {
                listOf("FILTER" to { p.onFilter((p.filter + 1) % p.filterLabels.size) }, "SORT" to p.onSort, "EXIT" to p.onBack).forEach { (l, a) ->
                    Box(Modifier.height(h * 0.07f).width(w * 0.12f).clip(RoundedCornerShape(3.dp)).background(Brush.verticalGradient(listOf(Color(0xFFE9EBF0), Color(0xFF9AA0AE)))).clickable { a() },
                        contentAlignment = Alignment.Center) { Text(l, color = Color(0xFF1C2030), fontSize = hs(h, 0.028f), fontWeight = FontWeight.Black) }
                }
            }
            Text(p.filterLabels.getOrElse(p.filter) { "" }.uppercase() + "  ·  " + p.sortLabel.uppercase(), color = Color(0xFF8C93A5), fontSize = hs(h, 0.024f), modifier = Modifier.padding(top = 10.dp))
        }
    }
}

// =====================================================================================================
// Vita: round bubbles on a soft wallpaper, names under them, pages going down with dots on the right.
// =====================================================================================================

@Composable
internal fun VitaPage(p: SkinProps) {
    val wall = Brush.linearGradient(listOf(Color(0xFF1B6FD1), Color(0xFF5BC0F2), Color(0xFFB9E6FF)))
    if (LocalConsolePart.current == ConsolePart.BOTTOM) { DetailsBottom(p, wall, Color.White, Color.White.copy(alpha = 0.8f), Color.White, Color(0xFF1B6FD1), "Start", Color.White.copy(alpha = 0.2f), 24.dp); return }
    val cur = rememberMenuCursor(p)
    val rowsOf = listOf(4, 3, 3); val per = rowsOf.sum()
    val pages = ((p.games.size + per - 1) / per).coerceAtLeast(1)
    fun rowStart(r: Int) = rowsOf.take(r).sum()
    BoxWithConstraints(Modifier.fillMaxSize().background(wall).menuKeys(p, cur) { k ->
        val page = cur.index / per; val inPage = cur.index % per
        val r = rowsOf.indices.last { rowStart(it) <= inPage }; val c = inPage - rowStart(r)
        when (k) {
            Key.DirectionRight -> cur.index + 1
            Key.DirectionLeft -> cur.index - 1
            Key.DirectionDown -> if (r < rowsOf.size - 1) page * per + rowStart(r + 1) + c.coerceAtMost(rowsOf[r + 1] - 1) else if (page < pages - 1) (page + 1) * per + c.coerceAtMost(rowsOf[0] - 1) else null
            Key.DirectionUp -> if (r > 0) page * per + rowStart(r - 1) + c.coerceAtMost(rowsOf[r - 1] - 1) else if (page > 0) (page - 1) * per + rowStart(rowsOf.size - 1) + c.coerceAtMost(rowsOf.last() - 1) else null
            else -> null
        }?.coerceAtMost(p.games.size - 1)?.coerceAtLeast(0)
    }) {
        val w = maxWidth; val h = maxHeight
        // Soft light shapes in the wallpaper
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Color.White.copy(alpha = 0.12f), size.height * 0.6f, Offset(size.width * 0.15f, size.height * 0.9f))
            drawCircle(Color.White.copy(alpha = 0.08f), size.height * 0.45f, Offset(size.width * 0.8f, size.height * 0.2f))
        }
        // Status bar
        Row(Modifier.fillMaxWidth().height(h * 0.06f).background(Color.Black.copy(alpha = 0.25f)).padding(horizontal = w * 0.02f), verticalAlignment = Alignment.CenterVertically) {
            Text(p.filterLabels.getOrElse(p.filter) { "" }, color = Color.White, fontSize = hs(h, 0.03f), modifier = Modifier.clickable { p.onFilter((p.filter + 1) % p.filterLabels.size) })
            Spacer(Modifier.weight(1f))
            LiveClock(Color.White, hs(h, 0.03f).value, FontWeight.Normal)
            Spacer(Modifier.width(14.dp)); BatteryIcon(Color.White, Color.White, h * 0.045f)
        }
        val page = cur.index / per
        val bubble = h * 0.2f
        // Bubbles
        Column(Modifier.align(Alignment.Center).offset(y = h * 0.02f), verticalArrangement = Arrangement.spacedBy(h * 0.035f), horizontalAlignment = Alignment.CenterHorizontally) {
            rowsOf.forEachIndexed { r, n ->
                Row(horizontalArrangement = Arrangement.spacedBy(w * 0.06f)) {
                    for (c in 0 until n) {
                        val i = page * per + rowStart(r) + c
                        val g = p.games.getOrNull(i)
                        val sel = g != null && i == cur.index
                        val s by animateFloatAsState(if (sel) 1.12f else 1f, spring(0.55f, 700f), label = "vb")
                        Column(Modifier.width(bubble * 1.25f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(bubble).scale(s).shadow(if (sel) 16.dp else 6.dp, CircleShape, spotColor = Color.White).clip(CircleShape)
                                .background(if (g == null) Color.White.copy(alpha = 0.0f) else Color.White).border(if (sel) 4.dp else 2.dp, Color.White, CircleShape)
                                .then(if (g != null) Modifier.menuTap(p, cur, i) else Modifier)) {
                                if (g != null) GameImage(g, p, Modifier.fillMaxSize(), prefer = "cover")
                                // Glassy highlight on top
                                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.35f), 0.45f to Color.Transparent)))
                            }
                            if (g != null) Text(g.title, color = Color.White, fontSize = hs(h, 0.026f), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
        // Page dots down the right side
        Column(Modifier.align(Alignment.CenterEnd).padding(end = w * 0.02f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (k in 0 until pages.coerceAtMost(10)) Box(Modifier.size(if (k == page) 14.dp else 10.dp).clip(CircleShape).background(Color.White.copy(alpha = if (k == page) 1f else 0.5f)))
        }
    }
}

// =====================================================================================================
// Wii U: a 5 × 3 grid of rounded icons on light grey, the name in a bubble at the top, small round buttons below.
// =====================================================================================================

@Composable
internal fun WiiUPage(p: SkinProps) {
    val light = Brush.verticalGradient(listOf(Color(0xFFF7F7F7), Color(0xFFE6E6E6)))
    if (LocalConsolePart.current == ConsolePart.BOTTOM) { DetailsBottom(p, light, Color(0xFF333333), Color(0xFF888888), Color(0xFF16B4D9), Color.White, "Start", Color(0xFFDDDDDD), 16.dp); return }
    val cur = rememberMenuCursor(p)
    val cols = 5; val per = 15
    val pages = ((p.games.size + per - 1) / per).coerceAtLeast(1)
    val buttons = menuButtons(p)
    var btn by remember { mutableIntStateOf(-1) }
    val sounds = LocalUiSounds.current
    BoxWithConstraints(Modifier.fillMaxSize().background(light).menuKeys(p, cur, confirm = { if (btn >= 0) { buttons[btn].action(); true } else false }) { k ->
        val inPage = cur.index % per; val col = inPage % cols; val page = cur.index / per
        if (btn >= 0) {
            when (k) {
                Key.DirectionRight -> { if (btn < buttons.size - 1) { btn++; sounds?.play(UiSounds.Kind.MOVE) }; cur.index }
                Key.DirectionLeft -> { if (btn > 0) { btn--; sounds?.play(UiSounds.Kind.MOVE) }; cur.index }
                Key.DirectionUp -> { btn = -1; sounds?.play(UiSounds.Kind.MOVE); cur.index }
                else -> cur.index
            }
        } else when (k) {
            Key.DirectionRight -> if (col < cols - 1) cur.index + 1 else if (page < pages - 1) (page + 1) * per + (inPage / cols) * cols else null
            Key.DirectionLeft -> if (col > 0) cur.index - 1 else if (page > 0) (page - 1) * per + (inPage / cols) * cols + cols - 1 else null
            Key.DirectionDown -> if (inPage + cols < per && cur.index + cols < p.games.size) cur.index + cols else { btn = 0; sounds?.play(UiSounds.Kind.MOVE); cur.index }
            Key.DirectionUp -> if (inPage >= cols) cur.index - cols else null
            else -> null
        }?.coerceAtMost(p.games.size - 1)
    }) {
        val w = maxWidth; val h = maxHeight
        // Faint dot pattern
        Canvas(Modifier.fillMaxSize()) {
            val s = size.height / 22f
            var y = 0f; while (y < size.height) { var x = 0f; while (x < size.width) { drawCircle(Color.Black.copy(alpha = 0.035f), s * 0.12f, Offset(x, y)); x += s }; y += s }
        }
        // Name bubble at the top
        val g = p.games.getOrNull(cur.index)
        Box(Modifier.align(Alignment.TopCenter).padding(top = h * 0.04f).height(h * 0.1f).widthIn(min = w * 0.4f).shadow(4.dp, RoundedCornerShape(50)).clip(RoundedCornerShape(50))
            .background(Color.White).border(2.dp, Color(0xFFD5D5D5), RoundedCornerShape(50)).padding(horizontal = 40.dp), contentAlignment = Alignment.Center) {
            Text(if (btn >= 0) buttons[btn].label else g?.title ?: "", color = Color(0xFF444444), fontSize = hs(h, 0.04f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(Modifier.align(Alignment.TopEnd).padding(top = h * 0.065f, end = w * 0.03f)) { LiveClock(Color(0xFF777777), hs(h, 0.03f).value, FontWeight.Normal) }
        val page = cur.index / per
        Column(Modifier.align(Alignment.TopCenter).offset(y = h * 0.19f).width(w * 0.82f).height(h * 0.6f), verticalArrangement = Arrangement.spacedBy(h * 0.025f)) {
            for (r in 0 until per / cols) Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(w * 0.02f)) {
                for (c in 0 until cols) {
                    val i = page * per + r * cols + c
                    val gi = p.games.getOrNull(i)
                    val sel = gi != null && i == cur.index && btn < 0
                    val s by animateFloatAsState(if (sel) 1.07f else 1f, spring(0.6f, 800f), label = "wu")
                    Box(Modifier.weight(1f).fillMaxHeight().scale(s).then(if (sel) Modifier.border(5.dp, Color(0xFF16B4D9), RoundedCornerShape(18.dp)).padding(5.dp) else Modifier)
                        .shadow(if (gi != null) 3.dp else 0.dp, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp))
                        .background(if (gi == null) Color.Black.copy(alpha = 0.04f) else Color.White).then(if (gi != null) Modifier.menuTap(p, cur, i) else Modifier)) {
                        if (gi != null) GameImage(gi, p, Modifier.fillMaxSize(), prefer = "cover")
                    }
                }
            }
        }
        // Page dots and the round buttons along the bottom
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = h * 0.17f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (k in 0 until pages.coerceAtMost(12)) Box(Modifier.size(10.dp).clip(CircleShape).background(if (k == page) Color(0xFF16B4D9) else Color(0xFFC8C8C8)))
        }
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = h * 0.035f), horizontalArrangement = Arrangement.spacedBy(h * 0.04f)) {
            val colors = listOf(Color(0xFF16B4D9), Color(0xFFF08A24), Color(0xFFF2C21B), Color(0xFF8C8C8C))
            buttons.forEachIndexed { i, b ->
                val sel = btn == i
                Box(Modifier.size(h * 0.1f).shadow(3.dp, CircleShape).clip(CircleShape).background(Color.White).border(if (sel) 4.dp else 1.dp, if (sel) Color(0xFF16B4D9) else Color(0xFFD5D5D5), CircleShape)
                    .clickable { b.action() }, contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize(0.5f)) { menuGlyph(b.kind, colors[i % colors.size]) }
                }
            }
        }
    }
}

// =====================================================================================================
// DS (DSi menu): the upper screen shows the clock and the selected game; the lower screen a striped row of
// icons with the selected one in the middle, Start under it and the scroll bar at the bottom.
// =====================================================================================================

@Composable
internal fun DsPage(p: SkinProps) {
    val part = LocalConsolePart.current
    val cur = rememberMenuCursor(p)
    val row = rememberLazyListState()
    LaunchedEffect(cur.index) { row.animateScrollToItem(cur.index) }
    val g = p.games.getOrNull(cur.index)
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black).menuKeys(p, cur) { k ->
        when (k) {
            Key.DirectionRight -> (cur.index + 1).coerceAtMost(p.games.size - 1)
            Key.DirectionLeft -> (cur.index - 1).coerceAtLeast(0)
            Key.DirectionUp, Key.DirectionDown -> cur.index
            else -> null
        }
    }) {
        val h = maxHeight
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            // Upper screen (4:3): the clock, the date and the selected game's name
            if (part != ConsolePart.BOTTOM) Box(Modifier.height(if (part == ConsolePart.TOP) h - 12.dp else h * 0.485f).aspectRatioW(4f / 3f).padding(top = 6.dp).clip(RoundedCornerShape(3.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFE8E8E8))))) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val th = maxHeight
                    Canvas(Modifier.fillMaxSize()) { var y = 0f; while (y < size.height) { drawRect(Color(0xFFF1F1F1), Offset(0f, y), Size(size.width, size.height / 24f)); y += size.height / 12f } }
                    Column(Modifier.align(Alignment.TopStart).padding(th * 0.06f)) {
                        LiveClock(Color(0xFF555555), hs(th, 0.16f).value, FontWeight.Light)
                        Text(today("EEEE, MMMM d"), color = Color(0xFF888888), fontSize = hs(th, 0.06f))
                    }
                    Box(Modifier.align(Alignment.TopEnd).padding(th * 0.06f)) { BatteryIcon(Color(0xFF555555), Color(0xFF6CC04A), th * 0.1f) }
                    if (g != null) Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(th * 0.06f).clip(RoundedCornerShape(8.dp)).background(Color.White)
                        .border(2.dp, Color(0xFFDDDDDD), RoundedCornerShape(8.dp)).padding(th * 0.03f), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(th * 0.2f).clip(RoundedCornerShape(4.dp))) { GameImage(g, p, Modifier.fillMaxSize(), prefer = "cover") }
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(g.title, color = Color(0xFF333333), fontSize = hs(th, 0.07f), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(g.developer ?: p.system.maker, color = Color(0xFF888888), fontSize = hs(th, 0.05f), maxLines = 1)
                        }
                    }
                }
            }
            if (part == ConsolePart.WHOLE) Spacer(Modifier.height(h * 0.015f))
            // Lower screen (4:3)
            if (part != ConsolePart.TOP) Box(Modifier.weight(1f).padding(top = if (part == ConsolePart.BOTTOM) 6.dp else 0.dp).aspectRatioW(4f / 3f).padding(bottom = 6.dp).clip(RoundedCornerShape(3.dp))
                .background(Color(0xFFFAFAFA))) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val bh = maxHeight; val bw = maxWidth
                    Canvas(Modifier.fillMaxSize()) { var y = 0f; while (y < size.height) { drawRect(Color(0xFFEFEFEF), Offset(0f, y), Size(size.width, size.height / 30f)); y += size.height / 15f } }
                    // Top bar: name and the filter
                    Row(Modifier.fillMaxWidth().height(bh * 0.12f).background(Color(0xFFDADADA)).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(p.system.name, color = Color(0xFF555555), fontSize = hs(bh, 0.055f), fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text(p.filterLabels.getOrElse(p.filter) { "" }, color = Color(0xFF777777), fontSize = hs(bh, 0.05f), modifier = Modifier.clickable { p.onFilter((p.filter + 1) % p.filterLabels.size) })
                    }
                    // Icons: the selected one in the middle, in a frame
                    val tile = bh * 0.26f
                    LazyRow(state = row, modifier = Modifier.fillMaxWidth().offset(y = bh * 0.25f).height(tile * 1.3f), contentPadding = PaddingValues(horizontal = (bw - tile) / 2),
                        horizontalArrangement = Arrangement.spacedBy(bh * 0.04f), verticalAlignment = Alignment.CenterVertically) {
                        items(p.games.size) { i ->
                            val sel = i == cur.index
                            val s by animateFloatAsState(if (sel) 1.2f else 0.85f, spring(0.7f, 600f), label = "dsi")
                            Box(Modifier.size(tile).scale(s).then(if (sel) Modifier.border(3.dp, Color(0xFF7FB0E0), RoundedCornerShape(6.dp)).padding(4.dp) else Modifier)
                                .shadow(2.dp, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp)).background(Color.White).menuTap(p, cur, i)) {
                                GameImage(p.games[i], p, Modifier.fillMaxSize(), prefer = "cover")
                            }
                        }
                    }
                    // Start under the selected icon
                    Box(Modifier.align(Alignment.TopCenter).offset(y = bh * 0.62f).height(bh * 0.11f).width(bw * 0.3f).clip(RoundedCornerShape(50))
                        .background(Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFDDDDDD)))).border(2.dp, Color(0xFF7FB0E0), RoundedCornerShape(50))
                        .clickable { g?.let(p.onPlay) }, contentAlignment = Alignment.Center) { Text("Start", color = Color(0xFF444444), fontSize = hs(bh, 0.06f)) }
                    // Scroll bar of little squares
                    Row(Modifier.align(Alignment.BottomCenter).padding(bottom = bh * 0.06f).height(bh * 0.07f).width(bw * 0.86f).clip(RoundedCornerShape(50)).background(Color(0xFFE2E2E2)).padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        val n = p.games.size.coerceAtMost(40)
                        for (k in 0 until n) Box(Modifier.weight(1f).fillMaxHeight(0.5f).clip(RoundedCornerShape(1.dp))
                            .background(if (k == cur.index * n / p.games.size.coerceAtLeast(1)) Color(0xFF7FB0E0) else Color(0xFFBDBDBD)))
                    }
                }
            }
        }
    }
}

// =====================================================================================================
// Dreamcast: white and pale blue with the orange swirl, the games as rounded buttons, the cover in a VMU frame.
// =====================================================================================================

private val DcOrange = Color(0xFFF07C1E)

@Composable
internal fun DreamcastPage(p: SkinProps) {
    val bg = Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFE3ECF7)))
    if (LocalConsolePart.current == ConsolePart.BOTTOM) { DetailsBottom(p, bg, Color(0xFF243A6B), Color(0xFF6A7FA8), DcOrange, Color.White, "Play", Color(0xFFD5E0EF), 18.dp); return }
    val cur = rememberMenuCursor(p)
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(cur.index) { list.animateScrollToItem((cur.index - 2).coerceAtLeast(0)) }
    val turn by rememberInfiniteTransition(label = "dc").animateFloat(0f, 360f, infiniteRepeatable(tween(30_000, easing = LinearEasing)), label = "dct")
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
        // The swirl, big and faint behind everything
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.27f, size.height * 0.55f)
            val path = Path()
            var first = true
            var t = 0.0
            while (t < 5 * Math.PI) {
                val r = size.height * 0.02f * t.toFloat() * 1.6f
                val a = t + Math.toRadians(turn.toDouble())
                val pt = Offset(c.x + (kotlin.math.cos(a) * r).toFloat(), c.y + (kotlin.math.sin(a) * r).toFloat())
                if (first) { path.moveTo(pt.x, pt.y); first = false } else path.lineTo(pt.x, pt.y)
                t += 0.05
            }
            drawPath(path, DcOrange.copy(alpha = 0.18f), style = Stroke(size.height * 0.035f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        }
        // The selected cover in a VMU-like frame
        val g = p.games.getOrNull(cur.index)
        Box(Modifier.offset(x = w * 0.1f, y = h * 0.22f).size(h * 0.44f, h * 0.56f).shadow(10.dp, RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp, bottomStart = 60.dp, bottomEnd = 60.dp))
            .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp, bottomStart = 60.dp, bottomEnd = 60.dp)).background(Color(0xFFF4F4F4)).padding(h * 0.03f)) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(0.72f).clip(RoundedCornerShape(6.dp)).background(Color(0xFF9DB7A0))) {
                if (g != null) GameImage(g, p, Modifier.fillMaxSize().padding(4.dp), prefer = "cover")
            }
            Row(Modifier.align(Alignment.BottomCenter).padding(bottom = h * 0.02f), horizontalArrangement = Arrangement.spacedBy(h * 0.04f), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(h * 0.06f).clip(CircleShape).background(Color(0xFFCFCFCF)))
                Box(Modifier.size(h * 0.035f).clip(CircleShape).background(Color(0xFFCFCFCF)))
                Box(Modifier.size(h * 0.035f).clip(CircleShape).background(Color(0xFFCFCFCF)))
            }
        }
        // Header
        Row(Modifier.offset(x = w * 0.06f, y = h * 0.06f), verticalAlignment = Alignment.CenterVertically) {
            Text(p.system.name, color = Color(0xFF243A6B), fontSize = hs(h, 0.05f), fontWeight = FontWeight.Light)
            Text("   " + p.filterLabels.getOrElse(p.filter) { "" }, color = DcOrange, fontSize = hs(h, 0.03f), modifier = Modifier.clickable { p.onFilter((p.filter + 1) % p.filterLabels.size) })
        }
        Row(Modifier.align(Alignment.TopEnd).padding(top = h * 0.07f, end = w * 0.05f)) { LiveClock(Color(0xFF243A6B), hs(h, 0.034f).value, FontWeight.Light) }
        // The list
        androidx.compose.foundation.lazy.LazyColumn(state = list, modifier = Modifier.offset(x = w * 0.48f, y = h * 0.18f).width(w * 0.46f).height(h * 0.66f),
            verticalArrangement = Arrangement.spacedBy(h * 0.02f)) {
            items(p.games.size) { i ->
                val sel = i == cur.index
                Box(Modifier.fillMaxWidth().height(h * 0.095f).shadow(if (sel) 8.dp else 2.dp, RoundedCornerShape(50), spotColor = DcOrange).clip(RoundedCornerShape(50))
                    .background(if (sel) Color.White else Color(0xFFF4F7FC)).border(if (sel) 3.dp else 1.dp, if (sel) DcOrange else Color(0xFFC9D6EA), RoundedCornerShape(50))
                    .menuTap(p, cur, i).padding(horizontal = 26.dp), contentAlignment = Alignment.CenterStart) {
                    Text(p.games[i].title, color = if (sel) Color(0xFF243A6B) else Color(0xFF5D6F96), fontSize = hs(h, 0.034f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Row(Modifier.align(Alignment.BottomEnd).padding(end = w * 0.05f, bottom = h * 0.04f), verticalAlignment = Alignment.CenterVertically) {
            Text("Ⓐ Play     Ⓑ Back", color = Color(0xFF5D6F96), fontSize = hs(h, 0.03f), modifier = Modifier.clickable(onClick = p.onBack))
        }
    }
}
