package com.eclipse.launcher.feature.system

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

// =====================================================================================================
// GameCube: the main menu cube. The selected game sits on the cube's face; its edges name what each
// direction does, and the cube turns when you move to the next game.
// =====================================================================================================

@Composable
internal fun GcCubePage(p: SkinProps) {
    val bg = Brush.radialGradient(listOf(Color(0xFF1C1640), Color(0xFF07060F), Color.Black))
    if (LocalConsolePart.current == ConsolePart.BOTTOM) { DetailsBottom(p, bg, Color.White, Color(0xFFB9B0F0), Color(0xFF8D7CF0), Color.White, "Game Play", Color(0xFF1A1250), 10.dp); return }
    val cur = rememberMenuCursor(p)
    // Turn the cube: +1 = came from the right, -1 = from the left
    var dir by remember { mutableIntStateOf(0) }
    val turn = remember { Animatable(0f) }
    LaunchedEffect(cur.index) { if (dir != 0) { turn.snapTo(dir * 70f); turn.animateTo(0f, tween(260, easing = FastOutSlowInEasing)) } }
    val float by rememberInfiniteTransition(label = "gcf").animateFloat(-1f, 1f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "gcff")
    val n = p.games.size
    BoxWithConstraints(Modifier.fillMaxSize().background(bg).menuKeys(p, cur) { k ->
        when (k) {
            Key.DirectionRight -> { dir = 1; cur.index + 1 }
            Key.DirectionLeft -> { dir = -1; cur.index - 1 }
            Key.DirectionDown -> { p.onFilter((p.filter + 1) % p.filterLabels.size.coerceAtLeast(1)); cur.index }
            Key.DirectionUp -> { p.onSort(); cur.index }
            else -> null
        }
    }) {
        val w = maxWidth; val h = maxHeight
        // Faint grid and a soft purple light
        Canvas(Modifier.fillMaxSize()) {
            val step = size.height / 16f
            var x = 0f; while (x < size.width) { drawLine(Color(0xFF6C5CE7).copy(alpha = 0.06f), Offset(x, 0f), Offset(x, size.height), 1.5f); x += step }
            var y = 0f; while (y < size.height) { drawLine(Color(0xFF6C5CE7).copy(alpha = 0.06f), Offset(0f, y), Offset(size.width, y), 1.5f); y += step }
            drawCircle(Brush.radialGradient(listOf(Color(0xFF6C5CE7).copy(alpha = 0.25f), Color.Transparent), Offset(size.width / 2, size.height / 2), size.height * 0.6f), size.height * 0.6f, Offset(size.width / 2, size.height / 2))
        }
        // Small cube mark in the corner (a plain cube, no logo)
        Canvas(Modifier.offset(x = w * 0.04f, y = h * 0.05f).size(h * 0.09f)) { drawSmallCube() }
        Text(p.system.name, color = Color.White, fontSize = hs(h, 0.034f), fontWeight = FontWeight.Bold, modifier = Modifier.offset(x = w * 0.04f + h * 0.11f, y = h * 0.075f))
        Row(Modifier.align(Alignment.TopEnd).padding(top = h * 0.07f, end = w * 0.04f), verticalAlignment = Alignment.CenterVertically) {
            Text("${if (n == 0) 0 else cur.index + 1} / $n   ", color = Color(0xFF9C93D6), fontSize = hs(h, 0.03f))
            LiveClock(Color.White, hs(h, 0.034f).value, FontWeight.Normal)
        }
        val g = p.games.getOrNull(cur.index)
        val prev = p.games.getOrNull(cur.index - 1); val next = p.games.getOrNull(cur.index + 1)
        val face = h * 0.5f
        // The cube
        Box(Modifier.align(Alignment.Center).offset(y = (h * 0.012f) * float).size(face * 1.5f), contentAlignment = Alignment.Center) {
            Box(Modifier.size(face).graphicsLayer { rotationY = turn.value - 14f; rotationX = 12f; cameraDistance = 14f * density }) {
                // Side faces give the cube depth
                Canvas(Modifier.fillMaxSize()) {
                    val d = size.width * 0.12f
                    drawPath(Path().apply { moveTo(size.width, 0f); lineTo(size.width + d, d * 0.6f); lineTo(size.width + d, size.height + d * 0.6f); lineTo(size.width, size.height); close() }, Color(0xFF3A2C8E))
                    drawPath(Path().apply { moveTo(0f, size.height); lineTo(d, size.height + d * 0.6f); lineTo(size.width + d, size.height + d * 0.6f); lineTo(size.width, size.height); close() }, Color(0xFF241A63))
                }
                Box(Modifier.fillMaxSize().shadow(18.dp, RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFFBFC3D6), Color(0xFF7D81A0), Color(0xFF4C4F6E))))
                    .border(3.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(10.dp)).padding(face * 0.16f)) {
                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).background(Color(0xFF2A2550)).clickable { g?.let(p.onPlay) }) {
                        if (g != null) GameImage(g, p, Modifier.fillMaxSize(), prefer = "cover")
                    }
                }
                // Edge labels, like "Game Play / Options / Calendar / Memory Card"
                EdgeText(g?.title ?: "", Modifier.align(Alignment.TopCenter).padding(top = face * 0.03f).fillMaxWidth(0.8f), h, 0.042f)
                EdgeText("Options: ${p.filterLabels.getOrElse(p.filter) { "" }}", Modifier.align(Alignment.BottomCenter).padding(bottom = face * 0.035f).fillMaxWidth(0.8f).clickable { p.onFilter((p.filter + 1) % p.filterLabels.size.coerceAtLeast(1)) }, h, 0.032f)
                Box(Modifier.align(Alignment.CenterStart).width(face * 0.16f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    EdgeText(prev?.title ?: "", Modifier.requiredWidth(face * 0.8f).rotate(-90f).clickable { if (prev != null) { dir = -1; cur.index-- } }, h, 0.028f)
                }
                Box(Modifier.align(Alignment.CenterEnd).width(face * 0.16f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    EdgeText(next?.title ?: "", Modifier.requiredWidth(face * 0.8f).rotate(90f).clickable { if (next != null) { dir = 1; cur.index++ } }, h, 0.028f)
                }
            }
        }
        // Prompts
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = h * 0.05f), verticalAlignment = Alignment.CenterVertically) {
            GcPrompt("A", Color(0xFF3FB34F), "Game Play", h)
            Spacer(Modifier.width(26.dp)); GcPrompt("◀▶", Color(0xFF55557A), "Turn", h)
            Spacer(Modifier.width(26.dp)); GcPrompt("▲", Color(0xFF55557A), "Sort: ${p.sortLabel}", h, p.onSort)
            Spacer(Modifier.width(26.dp)); GcPrompt("B", Color(0xFFE23B3B), "Back", h, p.onBack)
        }
    }
}

@Composable
private fun EdgeText(t: String, m: Modifier, h: androidx.compose.ui.unit.Dp, f: Float) =
    Text(t, m, color = Color.White, fontSize = hs(h, f), fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)

@Composable
private fun GcPrompt(btn: String, c: Color, label: String, h: androidx.compose.ui.unit.Dp, onClick: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = if (onClick != null) Modifier.clickable { onClick() } else Modifier) {
        Box(Modifier.height(h * 0.05f).widthIn(min = h * 0.05f).clip(CircleShape).background(c).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
            Text(btn, color = Color.White, fontSize = hs(h, 0.024f), fontWeight = FontWeight.Bold)
        }
        Text(" ··· $label", color = Color.White, fontSize = hs(h, 0.028f))
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSmallCube() {
    val s = size.minDimension; val c = Offset(s / 2, s / 2); val r = s * 0.42f
    val top = Offset(c.x, c.y - r); val rt = Offset(c.x + r * 0.87f, c.y - r / 2); val rb = Offset(c.x + r * 0.87f, c.y + r / 2)
    val bot = Offset(c.x, c.y + r); val lb = Offset(c.x - r * 0.87f, c.y + r / 2); val lt = Offset(c.x - r * 0.87f, c.y - r / 2)
    fun poly(o: List<Offset>, col: Color) = drawPath(Path().apply { moveTo(o[0].x, o[0].y); o.drop(1).forEach { lineTo(it.x, it.y) }; close() }, col)
    poly(listOf(top, rt, c, lt), Color(0xFF9C8CFF)); poly(listOf(lt, c, bot, lb), Color(0xFF6C5CE7)); poly(listOf(c, rt, rb, bot), Color(0xFF4A3AA8))
}

// =====================================================================================================
// Original Xbox: the green glowing dashboard. A light orb on the left, glowing green pills on the right.
// =====================================================================================================

private val XGreen = Color(0xFF9BE22D)

@Composable
internal fun XboxOrbPage(p: SkinProps) {
    val bg = Brush.radialGradient(listOf(Color(0xFF2E5A12), Color(0xFF0F2306), Color(0xFF050C02)))
    if (LocalConsolePart.current == ConsolePart.BOTTOM) { DetailsBottom(p, bg, Color(0xFFE6FFC2), Color(0xFF9FCB6A), XGreen, Color(0xFF0F2306), "Play", Color(0xFF1A3A0A), 30.dp); return }
    val cur = rememberMenuCursor(p)
    val list = rememberLazyListState()
    LaunchedEffect(cur.index) { list.animateScrollToItem((cur.index - 2).coerceAtLeast(0)) }
    val pulse by rememberInfiniteTransition(label = "xo").animateFloat(0.85f, 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "xop")
    BoxWithConstraints(Modifier.fillMaxSize().background(bg).menuKeys(p, cur) { k ->
        when (k) {
            Key.DirectionDown -> cur.index + 1
            Key.DirectionUp -> cur.index - 1
            Key.DirectionRight -> { p.onFilter((p.filter + 1) % p.filterLabels.size.coerceAtLeast(1)); cur.index }
            Key.DirectionLeft -> { p.onSort(); cur.index }
            else -> null
        }
    }) {
        val w = maxWidth; val h = maxHeight
        // Glowing tubes running across the back
        Canvas(Modifier.fillMaxSize()) {
            for (k in 0 until 3) {
                val y = size.height * (0.25f + k * 0.25f)
                val path = Path().apply { moveTo(0f, y); cubicTo(size.width * 0.3f, y - size.height * 0.15f, size.width * 0.6f, y + size.height * 0.15f, size.width, y - size.height * 0.05f) }
                drawPath(path, XGreen.copy(alpha = 0.10f), style = Stroke(size.height * 0.03f))
                drawPath(path, XGreen.copy(alpha = 0.22f), style = Stroke(size.height * 0.006f))
            }
        }
        val g = p.games.getOrNull(cur.index)
        // The orb, with the selected game's cover inside
        val orb = h * 0.56f
        Box(Modifier.offset(x = w * 0.07f, y = h * 0.2f).size(orb), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2, size.height / 2)
                drawCircle(Brush.radialGradient(listOf(XGreen.copy(alpha = 0.55f * pulse), Color.Transparent), c, size.width * 0.62f), size.width * 0.62f, c)
                drawCircle(Brush.radialGradient(listOf(Color(0xFFE9FFB8), XGreen, Color(0xFF3B7A12)), Offset(c.x - size.width * 0.12f, c.y - size.width * 0.12f), size.width * 0.55f), size.width * 0.42f, c)
            }
            Box(Modifier.size(orb * 0.6f).clip(CircleShape).border(3.dp, Color(0xFFE9FFB8), CircleShape)) {
                if (g != null) GameImage(g, p, Modifier.fillMaxSize(), prefer = "cover")
            }
        }
        Text(p.system.name.uppercase(), color = XGreen, fontSize = hs(h, 0.05f), fontWeight = FontWeight.Black, letterSpacing = hs(h, 0.006f), modifier = Modifier.offset(x = w * 0.07f, y = h * 0.07f))
        Text(p.filterLabels.getOrElse(p.filter) { "" } + "  ·  " + p.sortLabel, color = Color(0xFF9FCB6A), fontSize = hs(h, 0.028f), modifier = Modifier.offset(x = w * 0.07f, y = h * 0.14f))
        // Glowing pills
        LazyColumn(state = list, modifier = Modifier.offset(x = w * 0.5f, y = h * 0.12f).width(w * 0.44f).height(h * 0.72f), verticalArrangement = Arrangement.spacedBy(h * 0.022f)) {
            items(p.games.size) { i ->
                val sel = i == cur.index
                Box(Modifier.fillMaxWidth().height(h * 0.095f).clip(RoundedCornerShape(50))
                    .background(if (sel) Brush.horizontalGradient(listOf(Color(0xFFD4FF7A), XGreen)) else Brush.horizontalGradient(listOf(Color(0xFF2C5A10), Color(0xFF1A3A0A))))
                    .border(2.dp, XGreen.copy(alpha = if (sel) 1f else 0.4f), RoundedCornerShape(50)).menuTap(p, cur, i).padding(horizontal = 24.dp),
                    contentAlignment = Alignment.CenterStart) {
                    Text(p.games[i].title, color = if (sel) Color(0xFF0F2306) else Color(0xFFCFF59A), fontSize = hs(h, 0.036f), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Row(Modifier.align(Alignment.BottomEnd).padding(end = w * 0.05f, bottom = h * 0.045f), verticalAlignment = Alignment.CenterVertically) {
            listOf(Triple("A", Color(0xFF3FB34F), "Select"), Triple("B", Color(0xFFE23B3B), "Back")).forEach { (b, c, l) ->
                Box(Modifier.size(h * 0.05f).clip(CircleShape).background(c).then(if (b == "B") Modifier.clickable { p.onBack() } else Modifier), contentAlignment = Alignment.Center) {
                    Text(b, color = Color.White, fontSize = hs(h, 0.026f), fontWeight = FontWeight.Bold)
                }
                Text(" $l   ", color = Color(0xFFCFF59A), fontSize = hs(h, 0.03f))
            }
        }
    }
}

// =====================================================================================================
// Home computers. Amiga / Atari ST: a desktop with a "Games" window of icons and an info window.
// =====================================================================================================

private class DeskTheme(val desk: Color, val bar: Color, val barText: Color, val win: Color, val winText: Color, val stripe: Color, val accent: Color, val title: String)

private fun deskTheme(id: String) = when (id) {
    "atarist" -> DeskTheme(Color(0xFF00A651), Color.White, Color.Black, Color.White, Color.Black, Color.Black, Color(0xFF00A651), "Desk  File  View  Options")
    else -> DeskTheme(Color(0xFF0055AA), Color.White, Color(0xFF0055AA), Color(0xFF0055AA), Color.White, Color.White, Color(0xFFFF8800), "Workbench screen")
}

@Composable
internal fun DesktopPage(p: SkinProps) {
    val t = deskTheme(p.system.id)
    if (LocalConsolePart.current == ConsolePart.BOTTOM) { DetailsBottom(p, Brush.verticalGradient(listOf(t.desk, t.desk)), t.winText, t.winText.copy(alpha = 0.8f), t.accent, Color.White, "Run", t.win, 0.dp); return }
    val cur = rememberMenuCursor(p)
    val cols = 5; val per = cols * 3
    val mono = FontFamily.Monospace
    BoxWithConstraints(Modifier.fillMaxSize().background(t.desk).menuKeys(p, cur) { k ->
        when (k) {
            Key.DirectionRight -> cur.index + 1
            Key.DirectionLeft -> cur.index - 1
            Key.DirectionDown -> (cur.index + cols).takeIf { it < p.games.size }
            Key.DirectionUp -> (cur.index - cols).takeIf { it >= 0 }
            else -> null
        }
    }) {
        val w = maxWidth; val h = maxHeight
        // Screen title bar
        Row(Modifier.fillMaxWidth().height(h * 0.06f).background(t.bar).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(t.title, color = t.barText, fontFamily = mono, fontSize = hs(h, 0.03f), fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(p.sortLabel, color = t.barText, fontFamily = mono, fontSize = hs(h, 0.026f), modifier = Modifier.clickable { p.onSort() }.padding(end = 14.dp))
            LiveClock(t.barText, hs(h, 0.028f).value, FontWeight.Bold)
        }
        // The Games window
        val page = cur.index / per
        DeskWindow(t, "${p.system.name} : ${p.filterLabels.getOrElse(p.filter) { "Games" }}", Modifier.offset(x = w * 0.03f, y = h * 0.1f).width(w * 0.6f).height(h * 0.8f), h,
            onTitle = { p.onFilter((p.filter + 1) % p.filterLabels.size.coerceAtLeast(1)) }) {
            Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (r in 0 until 3) Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (c in 0 until cols) {
                        val i = page * per + r * cols + c
                        val g = p.games.getOrNull(i)
                        val sel = g != null && i == cur.index
                        Column(Modifier.weight(1f).fillMaxHeight().then(if (g != null) Modifier.menuTap(p, cur, i) else Modifier), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (g != null) {
                                Box(Modifier.weight(1f).aspectRatio(1f).border(2.dp, if (sel) t.accent else Color.Transparent).padding(3.dp)) {
                                    GameImage(g, p, Modifier.fillMaxSize(), prefer = "cover")
                                    if (sel) Box(Modifier.fillMaxSize().background(t.accent.copy(alpha = 0.25f)))
                                }
                                Text(g.title, color = if (sel) t.desk else t.winText, fontFamily = mono, fontSize = hs(h, 0.02f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.background(if (sel) t.winText else Color.Transparent).padding(horizontal = 3.dp))
                            }
                        }
                    }
                }
            }
        }
        // Info window
        val g = p.games.getOrNull(cur.index)
        DeskWindow(t, "Info", Modifier.offset(x = w * 0.66f, y = h * 0.1f).width(w * 0.31f).height(h * 0.8f), h) {
            Column(Modifier.fillMaxSize().padding(12.dp)) {
                Text(g?.title ?: "", color = t.winText, fontFamily = mono, fontSize = hs(h, 0.032f), fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                listOfNotNull(g?.releaseYear?.let { "Year:   $it" }, g?.developer?.let { "Maker:  $it" }, g?.let { "Played: ${playLine(it)}" }).forEach {
                    Text(it, color = t.winText, fontFamily = mono, fontSize = hs(h, 0.024f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                }
                Text(g?.description ?: "", color = t.winText.copy(alpha = 0.85f), fontFamily = mono, fontSize = hs(h, 0.022f), overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(top = 10.dp))
                Row {
                    DeskButton(t, "Run", h) { g?.let(p.onPlay) }; Spacer(Modifier.width(10.dp)); DeskButton(t, "Quit", h, p.onBack)
                }
            }
        }
    }
}

@Composable
private fun DeskWindow(t: DeskTheme, title: String, m: Modifier, h: androidx.compose.ui.unit.Dp, onTitle: (() -> Unit)? = null, body: @Composable () -> Unit) {
    Column(m.background(t.win).border(2.dp, t.stripe)) {
        Row(Modifier.fillMaxWidth().height(h * 0.055f).background(t.bar).then(if (onTitle != null) Modifier.clickable { onTitle() } else Modifier).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(h * 0.03f).border(2.dp, t.barText))
            // Striped drag bar
            Canvas(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 8.dp, vertical = h * 0.012f)) {
                val n = 4; for (k in 0 until n) { val y = size.height * (k + 0.5f) / n; drawLine(t.barText, Offset(0f, y), Offset(size.width, y), size.height / (n * 2.5f)) }
            }
            Text(" $title ", color = t.barText, fontFamily = FontFamily.Monospace, fontSize = hs(h, 0.026f), fontWeight = FontWeight.Bold, maxLines = 1,
                modifier = Modifier.background(t.bar))
            Box(Modifier.padding(start = 8.dp).size(h * 0.03f).border(2.dp, t.barText))
        }
        Box(Modifier.fillMaxSize()) { body() }
    }
}

@Composable
private fun DeskButton(t: DeskTheme, label: String, h: androidx.compose.ui.unit.Dp, onClick: () -> Unit) =
    Box(Modifier.border(2.dp, t.winText).clickable { onClick() }.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(label, color = t.winText, fontFamily = FontFamily.Monospace, fontSize = hs(h, 0.026f), fontWeight = FontWeight.Bold)
    }

// =====================================================================================================
// C64 / ZX Spectrum / MSX: the BASIC screen. Your games listed like a disk directory, the selected one in
// reverse, and the LOAD line typed out with a blinking cursor.
// =====================================================================================================

private class BasicTheme(val border: Color, val screen: Color, val ink: Color, val header: List<String>, val load: (String) -> String)

private fun basicTheme(id: String) = when (id) {
    "zxspectrum" -> BasicTheme(Color(0xFFD7D7D7), Color(0xFFD7D7D7), Color.Black, listOf("ECLIPSE BASIC", ""), { "LOAD \"$it\"" })
    "msx" -> BasicTheme(Color(0xFF5455ED), Color(0xFF5455ED), Color.White, listOf("ECLIPSE BASIC version 1.0", "Ok"), { "RUN \"$it\"" })
    else -> BasicTheme(Color(0xFF7C70DA), Color(0xFF3E31A2), Color(0xFF7C70DA), listOf("    **** ECLIPSE 64 BASIC ****", " 64K RAM SYSTEM  38911 BASIC BYTES FREE", "", "READY.", "LOAD\"$\",8"), { "LOAD\"$it\",8,1" })
}

@Composable
internal fun BasicPage(p: SkinProps) {
    val t = basicTheme(p.system.id)
    if (LocalConsolePart.current == ConsolePart.BOTTOM) { DetailsBottom(p, Brush.verticalGradient(listOf(t.screen, t.screen)), t.ink, t.ink.copy(alpha = 0.8f), t.ink, t.screen, "RUN", t.border, 0.dp); return }
    val cur = rememberMenuCursor(p)
    val list = rememberLazyListState()
    LaunchedEffect(cur.index) { list.animateScrollToItem((cur.index - 4).coerceAtLeast(0)) }
    val blink by rememberInfiniteTransition(label = "bl").animateFloat(0f, 1f, infiniteRepeatable(tween(1000, easing = LinearEasing)), label = "blc")
    val mono = FontFamily.Monospace
    BoxWithConstraints(Modifier.fillMaxSize().background(t.border).menuKeys(p, cur) { k ->
        when (k) {
            Key.DirectionDown -> cur.index + 1
            Key.DirectionUp -> cur.index - 1
            Key.DirectionRight -> { p.onFilter((p.filter + 1) % p.filterLabels.size.coerceAtLeast(1)); cur.index }
            Key.DirectionLeft -> { p.onSort(); cur.index }
            else -> null
        }
    }) {
        val w = maxWidth; val h = maxHeight
        val fs = hs(h, 0.038f)
        Column(Modifier.fillMaxSize().padding(horizontal = w * 0.06f, vertical = h * 0.07f).background(t.screen).padding(horizontal = 16.dp, vertical = 12.dp)) {
            t.header.forEach { Text(it, color = t.ink, fontFamily = mono, fontSize = fs, maxLines = 1) }
            Text("0 \"${p.filterLabels.getOrElse(p.filter) { "" }.uppercase().take(16).padEnd(16)}\" ${p.sortLabel.uppercase().take(5)}", color = t.screen, fontFamily = mono, fontSize = fs, maxLines = 1,
                modifier = Modifier.background(t.ink).clickable { p.onFilter((p.filter + 1) % p.filterLabels.size.coerceAtLeast(1)) })
            LazyColumn(state = list, modifier = Modifier.weight(1f)) {
                items(p.games.size) { i ->
                    val g = p.games[i]; val sel = i == cur.index
                    val blocks = ((g.playSeconds / 60) % 999).toString().padEnd(5)
                    Text("$blocks\"${g.title.uppercase().take(24)}\"".padEnd(34) + "PRG", color = if (sel) t.screen else t.ink, fontFamily = mono, fontSize = fs, maxLines = 1,
                        modifier = Modifier.fillMaxWidth().background(if (sel) t.ink else Color.Transparent).menuTap(p, cur, i))
                }
            }
            Text("${p.games.size} GAMES.", color = t.ink, fontFamily = mono, fontSize = fs)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t.load(p.games.getOrNull(cur.index)?.title?.uppercase() ?: ""), color = t.ink, fontFamily = mono, fontSize = fs, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).clickable { p.games.getOrNull(cur.index)?.let(p.onPlay) })
                Box(Modifier.size(width = h * 0.03f, height = h * 0.045f).background(if (blink < 0.5f) t.ink else Color.Transparent))
            }
        }
        Text("A RUN   B BACK   ◀ SORT   ▶ SHOW", color = if (t.border == t.screen) t.ink.copy(alpha = 0.7f) else t.screen, fontFamily = mono, fontSize = hs(h, 0.024f),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = h * 0.015f).clickable { p.onBack() })
    }
}
