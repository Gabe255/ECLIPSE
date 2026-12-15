package com.eclipse.launcher.feature.system

import com.eclipse.launcher.core.design.grab
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.GameCover
import com.eclipse.launcher.core.design.LocalUiSounds
import com.eclipse.launcher.core.design.UiSounds
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.roundToInt

/*
 * Konsoru-style console pages: each one is laid out like that console's own home menu.
 * Selection is kept here (not in Compose focus) so the cursor moves exactly like the real menu, page by page.
 */

/** Which half of a console page this composition draws: both (one screen), or the top / bottom of two screens. */
enum class ConsolePart { WHOLE, TOP, BOTTOM }
val LocalConsolePart = androidx.compose.runtime.compositionLocalOf { ConsolePart.WHOLE }

/** One cursor per system, so the top and bottom screens (two windows) share the same selection. */
private val cursors = mutableMapOf<String, MenuCursor>()

/** Moves a system page's selection, e.g. to a random game. */
internal fun jumpCursor(systemId: String, index: Int) { cursors[systemId]?.let { if (index in 0 until it.count) it.index = index } }

/** Selection shared by the paged console menus: D-pad moves, A plays, a tap selects and a second tap plays. */
@Composable
internal fun rememberMenuCursor(p: SkinProps): MenuCursor {
    val c = remember(p.system.id) { cursors.getOrPut(p.system.id) { MenuCursor() } }
    c.count = p.games.size
    LaunchedEffect(p.system.id, p.games.size) { c.index = p.startIndex.coerceIn(0, (p.games.size - 1).coerceAtLeast(0)) }
    return c
}

internal class MenuCursor {
    var index by mutableIntStateOf(0)
    var count = 0
}

/** The focus holder for a menu: turns D-pad presses into [move] and A into play. */
@Composable
internal fun Modifier.menuKeys(p: SkinProps, cur: MenuCursor, confirm: (() -> Boolean)? = null, move: (Key) -> Int?): Modifier {
    // The bottom screen only takes taps; the controller drives the top screen's copy of the page
    if (LocalConsolePart.current == ConsolePart.BOTTOM) return this
    val fr = remember { FocusRequester() }
    val sounds = LocalUiSounds.current
    LaunchedEffect(p.active) { if (p.active) { fr.grab() } }
    LaunchedEffect(cur.index, p.games) { p.games.getOrNull(cur.index)?.let(p.onFocus) }
    return this.focusRequester(fr).focusable().onPreviewKeyEvent { e ->
        when (e.key) {
            Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.ButtonA -> {
                if (e.type == KeyEventType.KeyUp && confirm?.invoke() != true) p.games.getOrNull(cur.index)?.let { sounds?.play(UiSounds.Kind.SELECT); p.onPlay(it) }
                true
            }
            Key.DirectionLeft, Key.DirectionRight, Key.DirectionUp, Key.DirectionDown -> {
                if (e.type == KeyEventType.KeyDown) {
                    val n = move(e.key)
                    if (n != null && n != cur.index && n in 0 until cur.count) { cur.index = n; sounds?.play(UiSounds.Kind.MOVE) }
                    n != null
                } else true
            }
            else -> false
        }
    }
}

/** Taps: the first selects, a second on the same item plays it. */
@Composable
internal fun Modifier.menuTap(p: SkinProps, cur: MenuCursor, i: Int): Modifier {
    val sounds = LocalUiSounds.current
    return clickable(remember { MutableInteractionSource() }, null) {
        if (cur.index == i) p.games.getOrNull(i)?.let { sounds?.play(UiSounds.Kind.SELECT); p.onPlay(it) }
        else { cur.index = i; sounds?.play(UiSounds.Kind.MOVE) }
    }
}

@Composable
internal fun GameImage(g: GameEntity, p: SkinProps, modifier: Modifier, prefer: String = "hero", fit: Boolean = false, plain: Boolean = false) {
    val path = when (prefer) {
        "logo" -> g.logoPath
        "cover" -> g.coverPath ?: g.heroPath
        else -> g.heroPath ?: g.coverPath
    }
    if (path != null) AsyncImage(File(path), g.title, contentScale = if (fit) ContentScale.Fit else ContentScale.Crop, modifier = modifier)
    else if (plain) Box(modifier.background(Brush.linearGradient(listOf(androidx.compose.ui.graphics.lerp(p.system.tint, Color.White, 0.15f), androidx.compose.ui.graphics.lerp(p.system.tint, Color.Black, 0.45f)))))
    else GameCover(g, p.system, modifier, titleSize = 14.sp)
}

internal fun today(pattern: String) = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern(pattern))

// =====================================================================================================
// Wii: channels 4×3 per page, the hand pointer, a name bubble, and the curved bar with the date.
// =====================================================================================================

private val WiiBlue = Color(0xFF34B9E8)
private val WiiText = Color(0xFF4FB4E3)

@Composable
internal fun WiiMenuPage(p: SkinProps) {
    if (LocalConsolePart.current == ConsolePart.BOTTOM) { WiiDetails(p, rememberMenuCursor(p)); return }
    val cur = rememberMenuCursor(p)
    val perPage = 12
    val pages = ((p.games.size + perPage - 1) / perPage).coerceAtLeast(1)
    val pager = rememberPagerState(cur.index / perPage) { pages }
    LaunchedEffect(cur.index) { val pg = cur.index / perPage; if (pager.currentPage != pg) pager.animateScrollToPage(pg) }
    val sounds = LocalUiSounds.current
    // Where each visible channel is (in this page's coordinates), so the free pointer can select what it touches
    val rects = remember { mutableStateMapOf<Int, Rect>() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(Size.Zero) }
    val selRect = rects[cur.index]
    val snapped by animateOffsetAsState(selRect?.let { Offset(it.left + it.width * 0.42f, it.top + it.height * 0.45f) } ?: Offset.Zero, spring(0.8f, 500f), label = "hand")
    // Right stick: the hand moves freely and points at channels, like a Wii Remote
    var free by remember { mutableStateOf<Offset?>(null) }
    var byPointer by remember { mutableIntStateOf(-1) }
    LaunchedEffect(cur.index) { if (cur.index != byPointer) free = null }
    DisposableEffect(Unit) { com.eclipse.launcher.core.input.RightStick.captured++; onDispose { com.eclipse.launcher.core.input.RightStick.captured-- } }
    LaunchedEffect(Unit) {
        // Runs frame by frame only while the stick is pushed, so an idle menu costs nothing
        com.eclipse.launcher.core.input.RightStick.vec.collect { v0 ->
            if (v0 == Offset.Zero) return@collect
            var last = 0L
            while (com.eclipse.launcher.core.input.RightStick.vec.value != Offset.Zero) {
                androidx.compose.runtime.withFrameNanos { now ->
                    val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f); last = now
                    val v = com.eclipse.launcher.core.input.RightStick.vec.value
                    if (boxSize.width > 0) {
                        val speed = boxSize.width * 0.75f
                        val start = free ?: snapped
                        val n = Offset((start.x + v.x * speed * dt).coerceIn(0f, boxSize.width), (start.y + v.y * speed * dt).coerceIn(0f, boxSize.height))
                        free = n
                        val hit = rects.entries.firstOrNull { (i, r) -> i / perPage == pager.currentPage && r.contains(n) }?.key
                        if (hit != null && hit != cur.index && hit < p.games.size) { byPointer = hit; cur.index = hit; sounds?.play(UiSounds.Kind.MOVE) }
                    }
                }
            }
        }
    }
    val hand = free ?: snapped

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFFFDFDFD))
        .onGloballyPositioned { val o = it.positionInRoot(); if (o != origin) origin = o; val z = Size(it.size.width.toFloat(), it.size.height.toFloat()); if (z != boxSize) boxSize = z }
        .menuKeys(p, cur) { k ->
            val col = cur.index % 4; val row = (cur.index % perPage) / 4; val page = cur.index / perPage
            when (k) {
                Key.DirectionRight -> if (col < 3) cur.index + 1 else if (page < pages - 1) (page + 1) * perPage + row * 4 else null
                Key.DirectionLeft -> if (col > 0) cur.index - 1 else if (page > 0) (page - 1) * perPage + row * 4 + 3 else null
                Key.DirectionDown -> if (row < 2) cur.index + 4 else null
                Key.DirectionUp -> if (row > 0) cur.index - 4 else null
                else -> null
            }?.coerceAtMost(p.games.size - 1)
        }) {
        val w = maxWidth; val h = maxHeight
        val density = LocalDensity.current
        // Top band with the blue line under it
        Box(Modifier.fillMaxWidth().height(h * 0.095f).background(Color(0xFFD9DADF)))
        Box(Modifier.offset(y = h * 0.095f).fillMaxWidth().height(4.dp).background(Color(0xFF6CC3EA)))
        // Channels
        HorizontalPager(pager, Modifier.fillMaxWidth().height(h * 0.615f).offset(y = h * 0.115f), userScrollEnabled = true, beyondViewportPageCount = 1) { page ->
            Column(Modifier.fillMaxSize().padding(horizontal = w * 0.078f), verticalArrangement = Arrangement.spacedBy(h * 0.022f)) {
                for (r in 0 until 3) Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(w * 0.017f)) {
                    for (c in 0 until 4) {
                        val i = page * perPage + r * 4 + c
                        val g = p.games.getOrNull(i)
                        val sel = g != null && i == cur.index
                        Box(Modifier.weight(1f).fillMaxHeight()
                            .onGloballyPositioned { lc -> val b = lc.boundsInRoot().translate(-origin); if (rects[i] != b) rects[i] = b }
                            .then(if (g != null) Modifier.menuTap(p, cur, i) else Modifier)) {
                            WiiChannel(g, p, sel)
                        }
                    }
                }
            }
        }
        // Name bubble under the selected channel, then the pointer above everything
        val g = p.games.getOrNull(cur.index)
        if (g != null && selRect != null) {
            val bubbleW = selRect.width * 1.15f
            Box(Modifier.offset { IntOffset((selRect.center.x - bubbleW / 2).roundToInt(), (selRect.bottom + selRect.height * 0.06f).roundToInt()) }
                .size(with(density) { bubbleW.toDp() }, with(density) { (selRect.height * 0.42f).toDp() })
                .shadow(4.dp, RoundedCornerShape(50)).clip(RoundedCornerShape(50)).background(Color(0xFFE6E6E6)).border(2.dp, Color(0xFFC4C4C4), RoundedCornerShape(50)),
                contentAlignment = Alignment.Center) {
                Text(g.title, color = Color(0xFF3C3C3C), fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 18.dp))
            }
        }
        // Bottom bar
        WiiBottomBar(p, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(h * 0.25f))
        if (selRect != null || free != null) Canvas(Modifier.fillMaxSize()) { drawWiiHand(hand) }
    }
}

/** Two screens: the Wii's lower screen shows the game on a TV-shaped frame, with Start and the description. */
@Composable
private fun WiiDetails(p: SkinProps, cur: MenuCursor) {
    val g = p.games.getOrNull(cur.index)
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black).padding(10.dp)) {
        val h = maxHeight
        val tv = RoundedCornerShape(topStart = 60.dp, topEnd = 60.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        Column(Modifier.fillMaxSize().clip(tv).background(Color(0xFFF1F1F1))) {
            Box(Modifier.fillMaxWidth().weight(0.74f).padding(6.dp).clip(RoundedCornerShape(topStart = 54.dp, topEnd = 54.dp, bottomStart = 18.dp, bottomEnd = 18.dp))) {
                if (g != null) GameImage(g, p, Modifier.fillMaxSize(), prefer = "hero")
            }
            Row(Modifier.fillMaxWidth().weight(0.26f)
                .background(Brush.verticalGradient(listOf(Color(0xFFEDEDED), Color(0xFFDADADA))))
                .padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    if (g?.logoPath != null) GameImage(g, p, Modifier.height(h * 0.07f).fillMaxWidth(0.6f), prefer = "logo", fit = true)
                    else Text(g?.title ?: "", color = Color(0xFF3C3C3C), fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(6.dp))
                    g?.releaseYear?.let { Text("Released  $it", color = Color(0xFF444444), fontSize = 15.sp) }
                    Text(g?.developer ?: p.system.maker, color = Color(0xFF888888), fontSize = 15.sp, maxLines = 1)
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Box(Modifier.fillMaxWidth(0.82f).height(h * 0.13f).shadow(3.dp, RoundedCornerShape(50)).clip(RoundedCornerShape(50))
                        .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFE4E4E4)))).border(3.dp, Color(0xFF8ED0EE), RoundedCornerShape(50))
                        .clickable { g?.let(p.onPlay) }, contentAlignment = Alignment.Center) {
                        Text("Start", color = Color(0xFF333333), fontSize = 30.sp)
                    }
                }
                Text(g?.description ?: "", color = Color(0xFF444444), fontSize = 14.sp, lineHeight = 18.sp, maxLines = 6, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun WiiChannel(g: GameEntity?, p: SkinProps, sel: Boolean) {
    val s by animateFloatAsState(if (sel) 1.03f else 1f, spring(0.6f, 900f), label = "ch")
    val shape = RoundedCornerShape(22.dp)
    Box(Modifier.fillMaxSize().scale(s).shadow(if (sel) 10.dp else 2.dp, shape, ambientColor = WiiBlue, spotColor = WiiBlue).clip(shape)
        .background(Brush.verticalGradient(listOf(Color(0xFFFBFBFB), Color(0xFFE2E2E2), Color(0xFFC6C6C6))))
        .border(if (sel) 6.dp else 3.dp, if (sel) Color(0xFF6CC9EC) else Color(0xFFBDBDBD), shape)) {
        when {
            g == null -> Text("Wii", color = Color.Black.copy(alpha = 0.05f), fontSize = 54.sp, fontWeight = FontWeight.Light, modifier = Modifier.align(Alignment.Center))
            sel -> GameImage(g, p, Modifier.fillMaxSize().padding(6.dp).clip(RoundedCornerShape(16.dp)))
            g.logoPath != null -> GameImage(g, p, Modifier.fillMaxSize().padding(horizontal = 26.dp, vertical = 18.dp), prefer = "logo", fit = true)
            else -> GameImage(g, p, Modifier.fillMaxSize().padding(6.dp).clip(RoundedCornerShape(16.dp)))
        }
    }
}

/** The Wii pointer: a white glove pointing up, black outline, a blue "1" on the palm. */
private fun DrawScope.drawWiiHand(tip: Offset) {
    val u = size.minDimension / 1080f * 1.25f
    val at = Offset(tip.x - 31f * u, tip.y)
    fun rr(x: Float, y: Float, w: Float, h: Float, r: Float) = Path().apply { addRoundRect(RoundRect(Rect(at.x + x * u, at.y + y * u, at.x + (x + w) * u, at.y + (y + h) * u), CornerRadius(r * u))) }
    val parts = listOf(rr(22f, 0f, 18f, 58f, 9f), rr(10f, 38f, 52f, 46f, 16f), rr(0f, 46f, 22f, 16f, 8f), rr(38f, 36f, 14f, 22f, 7f), rr(50f, 40f, 13f, 20f, 6f))
    val shadow = parts.map { Path().apply { addPath(it, Offset(4f * u, 5f * u)) } }
    shadow.forEach { drawPath(it, Color.Black.copy(alpha = 0.18f)) }
    parts.forEach { drawPath(it, Color(0xFF1A1A1A), style = Stroke(width = 6f * u)) }
    parts.forEach { drawPath(it, Brush.verticalGradient(listOf(Color.White, Color(0xFFDCEFF8)), at.y, at.y + 84 * u)) }
    // "1" on the palm
    val one = Path().apply {
        moveTo(at.x + 32f * u, at.y + 52f * u); lineTo(at.x + 38f * u, at.y + 48f * u); lineTo(at.x + 38f * u, at.y + 76f * u)
    }
    drawPath(one, WiiBlue, style = Stroke(width = 5f * u))
}

@Composable
private fun WiiBottomBar(p: SkinProps, modifier: Modifier) {
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            val dip = h * 0.42f
            val edge = Path().apply {
                moveTo(0f, 0f); lineTo(w * 0.19f, 0f)
                cubicTo(w * 0.25f, 0f, w * 0.26f, dip, w * 0.33f, dip)
                lineTo(w * 0.67f, dip)
                cubicTo(w * 0.74f, dip, w * 0.75f, 0f, w * 0.81f, 0f)
                lineTo(w, 0f)
            }
            val fill = Path().apply { addPath(edge); lineTo(w, h); lineTo(0f, h); close() }
            drawPath(fill, Brush.verticalGradient(listOf(Color(0xFFE4E5E9), Color(0xFFCFD0D5)), 0f, h))
            drawPath(edge, Color(0xFF6CC3EA), style = Stroke(width = 4f))
            // Inner groove lines like the real bar
            drawLine(Color.White.copy(alpha = 0.7f), Offset(0f, h * 0.22f), Offset(w * 0.17f, h * 0.22f), 3f)
            drawLine(Color.White.copy(alpha = 0.7f), Offset(w * 0.83f, h * 0.22f), Offset(w, h * 0.22f), 3f)
        }
        // "Wii Menu" sits in the notch, the date in the bar below it
        Text(p.system.name + " Menu", color = WiiText, fontSize = 40.sp, fontWeight = FontWeight.Normal,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp))
        Text(today("EEE M/d/yyyy"), color = Color(0xFF555555), fontSize = 23.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp))
        // Left: the round system button (back to ECLIPSE) and the SD card (filter). Right: the envelope (sort).
        Row(Modifier.align(Alignment.BottomStart).padding(start = 40.dp, bottom = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            WiiRoundButton(onClick = p.onBack) { Text("Wii", color = Color(0xFF8C8C8C), fontSize = 34.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(48.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { p.onFilter((p.filter + 1) % p.filterLabels.size) }) {
                Box(Modifier.size(40.dp, 52.dp).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 12.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                    .background(Color(0xFFE9F6FC)).border(2.dp, Color(0xFF8ED0EE), RoundedCornerShape(topStart = 4.dp, topEnd = 12.dp, bottomStart = 4.dp, bottomEnd = 4.dp)),
                    contentAlignment = Alignment.Center) { Text("SD", color = WiiBlue, fontSize = 14.sp, fontWeight = FontWeight.Black) }
                Text(p.filterLabels[p.filter], color = Color(0xFF7A7A7A), fontSize = 11.sp)
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 40.dp, bottom = 22.dp)) {
            WiiRoundButton(onClick = p.onSort) {
                Canvas(Modifier.size(46.dp, 32.dp)) {
                    drawRoundRect(Color(0xFF8C8C8C), cornerRadius = CornerRadius(3f))
                    val v = Path().apply { moveTo(0f, 0f); lineTo(size.width / 2, size.height * 0.55f); lineTo(size.width, 0f) }
                    drawPath(v, Color.White, style = Stroke(width = 4f))
                }
            }
        }
    }
}

@Composable
private fun WiiRoundButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.size(112.dp).clip(CircleShape).background(Color(0xFFD6D7DB)).padding(8.dp)) {
        Box(Modifier.fillMaxSize().shadow(3.dp, CircleShape).clip(CircleShape)
            .background(Brush.radialGradient(listOf(Color.White, Color(0xFFE6E7EA)), center = Offset(60f, 50f)))
            .border(4.dp, Color(0xFF6CC3EA), CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) { content() }
    }
}

// =====================================================================================================
// PSP / PS3: the XrossMediaBar. Category icons across, games going down, the colour of the month.
// =====================================================================================================

/** The XMB background colour for each month, as the real menu cycles it. */
private val XmbMonth = listOf(0xFF8A8F98, 0xFFC29A1F, 0xFF6E9E2E, 0xFFD06A9A, 0xFF3E9A4C, 0xFF7B4DB8,
    0xFF2399A0, 0xFF2F7CC8, 0xFF9B2A57, 0xFFC08A1C, 0xFF8A5A2E, 0xFFB01F3A).map { Color(it) }

@Composable
internal fun XmbPage(p: SkinProps) {
    if (LocalConsolePart.current == ConsolePart.BOTTOM) { XmbDetails(p, rememberMenuCursor(p)); return }
    val cur = rememberMenuCursor(p)
    val base = XmbMonth[java.time.LocalDate.now().monthValue - 1]
    val idx by androidx.compose.animation.core.animateFloatAsState(cur.index.toFloat(), spring(0.9f, 380f), label = "xmb")
    BoxWithConstraints(Modifier.fillMaxSize()
        .background(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(base, Color.Black, 0.45f), base, androidx.compose.ui.graphics.lerp(base, Color.White, 0.55f), androidx.compose.ui.graphics.lerp(base, Color.White, 0.8f))))
        .menuKeys(p, cur) { k ->
            when (k) {
                Key.DirectionDown -> (cur.index + 1).coerceAtMost(p.games.size - 1)
                Key.DirectionUp -> (cur.index - 1).coerceAtLeast(0)
                Key.DirectionLeft -> { p.onFilter((p.filter + p.filterLabels.size - 1) % p.filterLabels.size); cur.index }
                Key.DirectionRight -> { p.onFilter((p.filter + 1) % p.filterLabels.size); cur.index }
                else -> null
            }
        }) {
        val w = maxWidth; val h = maxHeight
        // Soft waves near the bottom
        val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "xw")
        val ph by t.animateFloat(0f, (2 * Math.PI).toFloat(), androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(14_000, easing = androidx.compose.animation.core.LinearEasing)), label = "xp")
        Canvas(Modifier.fillMaxSize()) {
            for (k in 0..1) {
                val mid = size.height * (0.64f + k * 0.035f); val amp = size.height * 0.035f
                val path = Path().apply {
                    moveTo(0f, size.height); lineTo(0f, mid)
                    var x = 0f
                    while (x <= size.width) { lineTo(x, mid + amp * kotlin.math.sin((x / size.width * 4.4f + ph + k * 1.7f).toDouble()).toFloat()); x += 10f }
                    lineTo(size.width, size.height); close()
                }
                drawPath(path, Color.White.copy(alpha = 0.14f + k * 0.06f))
            }
        }
        // Date, time and battery, top right
        Row(Modifier.align(Alignment.TopEnd).padding(top = h * 0.03f, end = w * 0.04f), verticalAlignment = Alignment.CenterVertically) {
            Text(today("d/M"), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.width(18.dp))
            LiveClock(Color.White, 56f, FontWeight.Normal, "HH:mm")
            Spacer(Modifier.width(18.dp))
            BatteryIcon(Color.White, Color(0xFF8FD67E))
        }
        val colX = w * 0.133f
        val selW = w * 0.15f; val smallW = w * 0.105f; val ratio = 0.556f
        val selH = selW * ratio; val smallH = smallW * ratio
        val rowY = h * 0.13f; val selY = h * 0.35f; val gap = h * 0.035f; val step = smallH + h * 0.03f
        // Category icons (the game one is lit; left/right switch filters)
        val icons = listOf("tool", "game", "net")
        icons.forEachIndexed { i, kind ->
            val lit = i == 1
            Box(Modifier.offset(x = colX + selW / 2 - w * 0.0375f + w * 0.14f * (i - 1), y = rowY).size(w * 0.075f).clickable {
                when (i) { 0 -> p.onSort(); 2 -> p.onFilter((p.filter + 1) % p.filterLabels.size) }
            }) {
                Canvas(Modifier.fillMaxSize()) { drawXmbIcon(kind, Color.White.copy(alpha = if (lit) 1f else 0.45f)) }
            }
        }
        if (p.filterLabels.size > 1) Box(Modifier.offset(x = colX, y = rowY + w * 0.078f).width(selW), contentAlignment = Alignment.Center) {
            Text(p.filterLabels[p.filter], color = Color.White, fontSize = 20.sp, maxLines = 1)
        }
        // Games: icon on the left, name to the right. The selected one sits under the icons, earlier ones above them.
        p.games.forEachIndexed { i, g ->
            val d = i - idx
            if (d < -2.5f || d > 5f) return@forEachIndexed
            val f = 1f - kotlin.math.min(kotlin.math.abs(d), 1f)
            val cw = smallW + (selW - smallW) * f; val ch = cw * ratio
            val y = when {
                d >= 1f -> selY + selH + gap + step * (d - 1f)
                d >= 0f -> selY + (selH + gap) * d
                else -> { val above = rowY - h * 0.03f - smallH; selY + (above - selY) * kotlin.math.min(-d, 1f) + step * kotlin.math.min(0f, d + 1f) }
            }
            val sel = i == cur.index
            Row(Modifier.offset(x = colX + (selW - cw) / 2, y = y).menuTap(p, cur, i), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(cw, ch).shadow(if (sel) 14.dp else 3.dp, RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp))
                    .then(if (sel) Modifier.border(4.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(10.dp)) else Modifier)) {
                    GameImage(g, p, Modifier.fillMaxSize(), prefer = "hero", plain = true)
                }
                Spacer(Modifier.width(28.dp + (selW - cw) / 2))
                Column {
                    Text(g.title, color = Color.White.copy(alpha = if (sel) 1f else 0.82f), fontSize = if (sel) 34.sp else 26.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = w * 0.55f),
                        style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.35f), Offset(1f, 2f), 6f)))
                    if (sel) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOfNotNull(g.releaseYear?.toString(), g.players?.let { "$it players" }, g.playSeconds.takeIf { it >= 60 }?.let { playLine(g) }).forEach {
                            Text(it, color = Color.White, fontSize = 20.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.22f)).padding(horizontal = 12.dp, vertical = 4.dp))
                        }
                    }
                }
            }
        }
    }
}

/** Two screens: the PSP's lower screen shows the game's details on the month colour, with the disc. */
@Composable
private fun XmbDetails(p: SkinProps, cur: MenuCursor) {
    val g = p.games.getOrNull(cur.index)
    val base = XmbMonth[java.time.LocalDate.now().monthValue - 1]
    BoxWithConstraints(Modifier.fillMaxSize()
        .background(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(base, Color.Black, 0.45f), base, androidx.compose.ui.graphics.lerp(base, Color.White, 0.8f))))
        .padding(horizontal = 28.dp, vertical = 22.dp)) {
        val w = maxWidth; val h = maxHeight
        Column(Modifier.fillMaxSize()) {
            Text(g?.title ?: "", color = Color.White, fontSize = 30.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(g?.releaseYear?.toString(), g?.developer, g?.players?.let { "$it Players" }).joinToString("  •  "),
                color = Color.White.copy(alpha = 0.8f), fontSize = 17.sp, modifier = Modifier.padding(top = 6.dp))
            Box(Modifier.padding(vertical = 14.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.35f)))
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Box(Modifier.weight(1.1f).fillMaxHeight()) {
                    if (g != null) Box(Modifier.fillMaxWidth().fillMaxHeight(0.78f).clip(RoundedCornerShape(12.dp)).clickable { p.onPlay(g) }) { GameImage(g, p, Modifier.fillMaxSize(), prefer = "hero") }
                    // The disc, half over the picture like the real menu
                    if (g != null) Box(Modifier.align(Alignment.BottomEnd).offset(x = 14.dp).size(h * 0.32f)) {
                        Canvas(Modifier.fillMaxSize()) {
                            val r = size.minDimension / 2; val c = Offset(size.width / 2, size.height / 2)
                            drawCircle(Color.Black.copy(alpha = 0.25f), r, c + Offset(3f, 5f))
                            drawCircle(Color(0xFFF4F4F4), r, c)
                            drawCircle(Color(0xFF2B2B2B), r * 0.84f, c)
                            drawCircle(Brush.sweepGradient(listOf(Color(0xFF6E6E6E), Color(0xFFB9B9B9), Color(0xFF6E6E6E), Color(0xFFB9B9B9), Color(0xFF6E6E6E)), c), r * 0.8f, c)
                            drawCircle(Color.White, r * 0.3f, c)
                            drawCircle(Color(0xFFDDDDDD), r * 0.12f, c)
                        }
                        Box(Modifier.align(Alignment.Center).fillMaxSize(0.62f).clip(CircleShape)) {
                            GameImage(g, p, Modifier.fillMaxSize(), prefer = "cover")
                            Box(Modifier.align(Alignment.Center).fillMaxSize(0.42f).clip(CircleShape).background(Color.White))
                        }
                    }
                }
                Box(Modifier.weight(0.9f).fillMaxHeight(0.82f).clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.32f))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(16.dp)).padding(18.dp)) {
                    Text(g?.description ?: "No description yet. Scrape this game to fill it in.", color = Color.White, fontSize = 17.sp, lineHeight = 24.sp,
                        maxLines = 9, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("GAME DETAILS", color = Color.White.copy(alpha = 0.7f), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                Text("○ Back", color = Color.White, fontSize = 18.sp, modifier = Modifier.clickable(onClick = p.onBack).padding(6.dp))
            }
        }
    }
}

private fun DrawScope.drawXmbIcon(kind: String, c: Color) {
    val w = size.width; val h = size.height
    when (kind) {
        "tool" -> {
            drawRoundRect(c, Offset(w * 0.04f, h * 0.38f), Size(w * 0.92f, h * 0.48f), CornerRadius(w * 0.06f))
            drawRoundRect(c, Offset(w * 0.32f, h * 0.22f), Size(w * 0.36f, h * 0.2f), CornerRadius(w * 0.04f))
            drawLine(androidx.compose.ui.graphics.lerp(c, Color.Black, 0.3f), Offset(w * 0.04f, h * 0.58f), Offset(w * 0.96f, h * 0.58f), w * 0.05f)
        }
        "game" -> {
            val body = Path().apply {
                moveTo(w * 0.18f, h * 0.36f); cubicTo(w * 0.3f, h * 0.3f, w * 0.7f, h * 0.3f, w * 0.82f, h * 0.36f)
                cubicTo(w * 0.98f, h * 0.44f, w * 1.0f, h * 0.8f, w * 0.88f, h * 0.84f)
                cubicTo(w * 0.8f, h * 0.87f, w * 0.74f, h * 0.72f, w * 0.66f, h * 0.68f); lineTo(w * 0.34f, h * 0.68f)
                cubicTo(w * 0.26f, h * 0.72f, w * 0.2f, h * 0.87f, w * 0.12f, h * 0.84f)
                cubicTo(w * 0.0f, h * 0.8f, w * 0.02f, h * 0.44f, w * 0.18f, h * 0.36f); close()
            }
            drawPath(body, Color.Black.copy(alpha = 0.2f), style = Stroke(w * 0.04f))
            drawPath(body, c)
        }
        else -> {
            val r = w * 0.44f; val ctr = Offset(w / 2, h / 2)
            drawCircle(c, r, ctr, style = Stroke(w * 0.07f))
            drawOval(c, Offset(w / 2 - r * 0.45f, h / 2 - r), Size(r * 0.9f, r * 2), style = Stroke(w * 0.07f))
            drawLine(c, Offset(w / 2 - r, h / 2), Offset(w / 2 + r, h / 2), w * 0.07f)
        }
    }
}

@Composable
internal fun LiveClock(color: Color, size: Float, weight: FontWeight, pattern: String = "h:mm") {
    var now by remember { mutableStateOf(java.time.LocalTime.now()) }
    LaunchedEffect(Unit) { while (true) { now = java.time.LocalTime.now(); delay(15_000) } }
    Text(now.format(java.time.format.DateTimeFormatter.ofPattern(pattern)), color = color, fontSize = size.sp, fontWeight = weight)
}

/** The device's real battery level, drawn as a small battery. */
@Composable
internal fun BatteryIcon(frame: Color, fill: Color, width: androidx.compose.ui.unit.Dp = 54.dp) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var level by remember { mutableStateOf(1f) }
    LaunchedEffect(Unit) {
        while (true) {
            val i = ctx.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
            val l = i?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1; val s = i?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100) ?: 100
            if (l >= 0 && s > 0) level = l / s.toFloat()
            delay(60_000)
        }
    }
    Canvas(Modifier.size(width, width * 0.5f)) {
        val bw = size.width * 0.9f
        drawRoundRect(frame, Offset.Zero, Size(bw, size.height), CornerRadius(size.height * 0.2f), style = Stroke(size.height * 0.12f))
        drawRoundRect(frame, Offset(bw, size.height * 0.3f), Size(size.width - bw, size.height * 0.4f), CornerRadius(2f))
        val pad = size.height * 0.18f
        drawRoundRect(fill, Offset(pad, pad), Size((bw - pad * 2) * level.coerceIn(0.05f, 1f), size.height - pad * 2), CornerRadius(size.height * 0.1f))
    }
}

// =====================================================================================================
// 3DS: two screens stacked like the handheld. Top: the game's banner on the theme. Bottom: the toolbar,
// the speech bubble with the name, a row of icons with the green frame, and the "Open" bar.
// =====================================================================================================

@Composable
internal fun ThreeDsPage(p: SkinProps) {
    val part = LocalConsolePart.current
    val cur = rememberMenuCursor(p)
    val row = androidx.compose.foundation.lazy.rememberLazyListState()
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
            // Top screen (5:3)
            if (part != ConsolePart.BOTTOM) Box(Modifier.height(if (part == ConsolePart.TOP) h - 12.dp else h * 0.47f).aspectRatioW(5f / 3f).padding(top = 6.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFEDEDF0))) {
                Canvas(Modifier.fillMaxSize()) {
                    val s = size.height / 4.2f
                    var y = -s * 0.3f; var r = 0
                    while (y < size.height) {
                        var x = -s * 0.5f + (r % 2) * s * 0.5f
                        while (x < size.width) { drawRoundRect(Color.White.copy(alpha = 0.75f), Offset(x, y), Size(s * 0.8f, s * 0.8f), CornerRadius(s * 0.2f)); x += s }
                        y += s; r++
                    }
                }
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Canvas(Modifier.size(30.dp, 26.dp)) {
                        for (b in 0..3) { val bh = size.height * (0.3f + b * 0.23f); drawRect(Color(0xFF4FB4E3), Offset(b * size.width / 4f, size.height - bh), Size(size.width / 6f, bh)) }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("Internet", color = Color.White, fontSize = 16.sp, modifier = Modifier.clip(RoundedCornerShape(6.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF8FD0EE), Color(0xFF4FA9D8)))).padding(horizontal = 34.dp, vertical = 3.dp))
                }
                Box(Modifier.align(Alignment.TopEnd).padding(10.dp)) { BatteryIcon(Color.Black, Color(0xFF4FB4E3), 40.dp) }
                if (g != null) Box(Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 46.dp), contentAlignment = Alignment.Center) {
                    if (g.logoPath != null) GameImage(g, p, Modifier.fillMaxSize(), prefer = "logo", fit = true)
                    else Box(Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp))) { GameImage(g, p, Modifier.fillMaxSize()) }
                }
            }
            if (part == ConsolePart.WHOLE) Spacer(Modifier.height(h * 0.02f))
            // Bottom screen (4:3)
            if (part != ConsolePart.TOP) Column(Modifier.weight(1f).padding(top = if (part == ConsolePart.BOTTOM) 6.dp else 0.dp).aspectRatioW(4f / 3f).padding(bottom = 6.dp).clip(RoundedCornerShape(4.dp)).background(Brush.verticalGradient(listOf(Color(0xFFE9E9E6), Color(0xFFDCDCD8))))) {
                // Toolbar
                Row(Modifier.fillMaxWidth().weight(0.13f).background(Brush.verticalGradient(listOf(Color.White, Color(0xFFE2E3E6)))), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly) {
                    ToolIcon("sun") { p.onBack() }
                    ToolIcon("grid") { p.onFilter((p.filter + 1) % p.filterLabels.size) }
                    ToolIcon("pencil") { p.onSort() }
                    ToolIcon("face") { p.games.getOrNull(cur.index)?.let(p.onPlay) }
                    ToolIcon("chat") { p.onFilter(1.coerceAtMost(p.filterLabels.size - 1)) }
                    ToolIcon("globe") { p.onFilter(0) }
                }
                // Speech bubble with the name
                Box(Modifier.fillMaxWidth().weight(0.36f), contentAlignment = Alignment.Center) {
                    if (g != null) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Column(Modifier.fillMaxWidth(0.66f).shadow(3.dp, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)).background(Color(0xFFF2F2EF)).padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(g.title, color = Color(0xFF333333), fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 12.dp))
                            Text(g.developer ?: p.system.maker, color = Color(0xFF666666), fontSize = 17.sp, maxLines = 1)
                        }
                        Box(Modifier.width(2.dp).height(10.dp).background(Color(0xFFCCCCCC)))
                        Box(Modifier.size(12.dp).clip(CircleShape).background(Color(0xFFF2F2EF)).border(1.dp, Color(0xFFCCCCCC), CircleShape))
                    }
                }
                // Icon row
                BoxWithConstraints(Modifier.fillMaxWidth().weight(0.36f)) {
                    val tile = maxHeight * 0.86f
                    androidx.compose.foundation.lazy.LazyRow(state = row, modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = (maxWidth - tile) / 2),
                        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        items(p.games.size) { i ->
                            val sel = i == cur.index
                            Box(Modifier.fillMaxHeight(0.86f).aspectRatioW(1f).then(if (sel) Modifier.border(4.dp, Color(0xFF5DBB63), RoundedCornerShape(12.dp)) else Modifier).padding(5.dp)
                                .shadow(3.dp, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp))
                                .background(Brush.verticalGradient(listOf(Color(0xFFF6F6F6), Color(0xFFBDBDBD)))).padding(7.dp).clip(RoundedCornerShape(8.dp)).menuTap(p, cur, i)) {
                                GameImage(p.games[i], p, Modifier.fillMaxSize(), prefer = "cover")
                            }
                        }
                    }
                    if (cur.index > 0) PageArrow("◀", Modifier.align(Alignment.CenterStart).padding(start = 4.dp)) { cur.index-- }
                    if (cur.index < p.games.size - 1) PageArrow("▶", Modifier.align(Alignment.CenterEnd).padding(end = 4.dp)) { cur.index++ }
                }
                // "Open"
                Box(Modifier.fillMaxWidth().weight(0.15f).background(Brush.verticalGradient(listOf(Color(0xFFD5D6D3), Color(0xFFF2F2F0), Color(0xFFDADAD7))))
                    .clickable { p.games.getOrNull(cur.index)?.let(p.onPlay) }, contentAlignment = Alignment.Center) {
                    Text("Open", color = Color(0xFF111111), fontSize = (h.value * 0.04f).sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun ToolIcon(kind: String, onClick: () -> Unit) {
    Box(Modifier.fillMaxHeight().aspectRatio(1f).clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize(0.72f)) {
            val w = size.width; val ctr = Offset(w / 2, w / 2)
            when (kind) {
                "sun" -> { drawCircle(Color(0xFF6E7FB8), w * 0.2f, ctr); for (k in 0 until 8) { val a = k * Math.PI / 4; drawCircle(Color(0xFF6E7FB8), w * 0.07f, ctr + Offset((kotlin.math.cos(a) * w * 0.38f).toFloat(), (kotlin.math.sin(a) * w * 0.38f).toFloat())) } }
                "grid" -> for (x in 0..1) for (y in 0..1) drawRoundRect(Color(0xFF5E6E82), Offset(w * (0.1f + x * 0.42f), w * (0.1f + y * 0.42f)), Size(w * 0.36f, w * 0.36f), CornerRadius(3f))
                "pencil" -> { val pth = Path().apply { moveTo(w * 0.15f, w * 0.85f); lineTo(w * 0.22f, w * 0.6f); lineTo(w * 0.68f, w * 0.14f); lineTo(w * 0.86f, w * 0.32f); lineTo(w * 0.4f, w * 0.78f); close() }
                    drawPath(pth, Color(0xFFDCE88A)); drawPath(pth, Color(0xFF9DB82E), style = Stroke(w * 0.07f)) }
                "face" -> { drawRoundRect(Color(0xFFE07A2E), Offset(w * 0.08f, w * 0.08f), Size(w * 0.84f, w * 0.84f), CornerRadius(w * 0.18f), style = Stroke(w * 0.08f))
                    drawCircle(Color(0xFFE07A2E), w * 0.05f, Offset(w * 0.36f, w * 0.4f)); drawCircle(Color(0xFFE07A2E), w * 0.05f, Offset(w * 0.64f, w * 0.4f))
                    drawArc(Color(0xFFE07A2E), 20f, 140f, false, Offset(w * 0.3f, w * 0.38f), Size(w * 0.4f, w * 0.3f), style = Stroke(w * 0.07f)) }
                "chat" -> { drawRoundRect(Color(0xFF4CAF50), Offset(w * 0.06f, w * 0.1f), Size(w * 0.88f, w * 0.62f), CornerRadius(w * 0.12f), style = Stroke(w * 0.08f))
                    for (k in 0..2) drawLine(Color(0xFF4CAF50), Offset(w * 0.24f, w * (0.28f + k * 0.14f)), Offset(w * 0.76f, w * (0.28f + k * 0.14f)), w * 0.06f)
                    drawPath(Path().apply { moveTo(w * 0.4f, w * 0.72f); lineTo(w * 0.5f, w * 0.9f); lineTo(w * 0.6f, w * 0.72f); close() }, Color(0xFF4CAF50)) }
                else -> { drawCircle(Color(0xFF2F8FC8), w * 0.42f, ctr, style = Stroke(w * 0.08f)); drawOval(Color(0xFF2F8FC8), Offset(w * 0.3f, w * 0.08f), Size(w * 0.4f, w * 0.84f), style = Stroke(w * 0.07f))
                    drawLine(Color(0xFF2F8FC8), Offset(w * 0.08f, w * 0.5f), Offset(w * 0.92f, w * 0.5f), w * 0.07f)
                    drawLine(Color(0xFF2F8FC8), Offset(w * 0.16f, w * 0.3f), Offset(w * 0.84f, w * 0.3f), w * 0.05f); drawLine(Color(0xFF2F8FC8), Offset(w * 0.16f, w * 0.7f), Offset(w * 0.84f, w * 0.7f), w * 0.05f) }
            }
        }
    }
}

@Composable
private fun PageArrow(glyph: String, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.size(26.dp, 52.dp).clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.92f)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(glyph, color = Color(0xFF4F7186), fontSize = 22.sp)
    }
}

/** Width from height at a fixed aspect ratio (for boxes sized by their height). */
internal fun Modifier.aspectRatioW(ratio: Float) = this.aspectRatio(ratio, matchHeightConstraintsFirst = true)
