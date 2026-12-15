package com.eclipse.launcher.feature.system

import com.eclipse.launcher.core.design.grab
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.GameCover
import com.eclipse.launcher.core.design.LocalUiSounds
import com.eclipse.launcher.core.design.UiSounds
import com.eclipse.launcher.core.library.GameSystem
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

/**
 * Konsoru-style console pages: opening a system feels like walking into that console's own menu. Each skin copies
 * the layout and the way you move around the real menu, drawn by ECLIPSE (no console logos, sounds or system fonts).
 */
enum class ConsoleSkin {
    /** PlayStation family: a wave background, categories across, games in a list going down. */
    WAVE,
    /** Wii / Wii U: a grid of rounded channels on light grey, a clock in the bottom bar. */
    CHANNELS,
    /** Switch: one row of big square tiles, round buttons underneath. */
    HOME_ROW,
    /** DS / 3DS: an upper screen showing the selected game, a lower screen with a grid of icons. */
    TWO_SCREEN,
    /** Xbox / Xbox 360: dark, green-lit tiles, the selected one big. */
    TILES,
    /** GameCube, Dreamcast, Saturn, Sega CD: a disc carousel with the selected game large in the middle. */
    CAROUSEL,
    /** Cartridge consoles and handhelds: boxes standing on shelves. */
    SHELF,
    /** Arcade: a cabinet with a glowing marquee, a CRT screen and a neon game list. */
    CABINET,
    /** Wii: Konsoru-style channel menu with the hand pointer. */
    WII_MENU,
    /** PSP / PS3: the XrossMediaBar. */
    XMB,
    /** 3DS: both screens stacked, icon row and the Open bar. */
    THREE_DS,
    SWITCH_HOME, PS4_HOME, PS5_HOME, X360_DASH, GC_MENU, PS2_BROWSER, PS1_CARD, VITA_BUBBLES, WIIU_MENU, DSI_MENU, DC_MENU, CLASSIC_MINI, STEAM_OS, WINDOWS_DESK, XBOX_ORB, DESKTOP, BASIC;

    /** Copied to a T from the real menu, so ECLIPSE's own button strip is hidden. */
    val fullScreen get() = this in setOf(WII_MENU, XMB, THREE_DS, SWITCH_HOME, PS4_HOME, PS5_HOME, X360_DASH, GC_MENU, PS2_BROWSER, PS1_CARD, VITA_BUBBLES, WIIU_MENU, DSI_MENU, DC_MENU, CLASSIC_MINI, STEAM_OS, WINDOWS_DESK, XBOX_ORB, DESKTOP, BASIC)

    /** Has a bottom half (lower screen or game details) that goes on the second screen when there is one. */
    val split get() = fullScreen

    companion object {
        fun forSystem(id: String): ConsoleSkin? = when (id) {
            "psp", "ps3" -> XMB
            "ps2" -> PS2_BROWSER
            "ps4" -> PS4_HOME
            "remote" -> PS5_HOME
            "psx" -> PS1_CARD
            "psvita" -> VITA_BUBBLES
            "wii" -> WII_MENU
            "wiiu" -> WIIU_MENU
            "switch" -> SWITCH_HOME
            "3ds" -> THREE_DS
            "nds" -> DSI_MENU
            "xbox360" -> X360_DASH
            "xbox" -> XBOX_ORB
            "gc" -> GC_MENU
            "dreamcast" -> DC_MENU
            "arcade" -> CABINET
            "nes", "snes", "n64", "genesis", "sms", "gg", "32x", "gb", "gbc", "gba", "virtualboy", "pokemini", "gameandwatch", "sg1000",
            "atari2600", "atari5200", "atari7800", "jaguar", "colecovision", "intellivision", "vectrex", "neogeo", "neogeocd", "3do",
            "scummvm", "saturn", "segacd", "pce", "lynx", "ngp", "ws" -> CLASSIC_MINI
            "amiga", "atarist" -> DESKTOP
            "c64", "zxspectrum", "msx" -> BASIC
            "steam" -> STEAM_OS
            "windows" -> WINDOWS_DESK
            else -> null
        }
    }
}

/** What every skin needs from the system page. Selection is shared, so Y (game menu), RB and SELECT keep working. */
class SkinProps(
    val games: List<GameEntity>,
    val system: GameSystem,
    val focusedUri: String?,
    val onFocus: (GameEntity) -> Unit,
    val onPlay: (GameEntity) -> Unit,
    val filterLabels: List<String>,
    val filter: Int,
    val onFilter: (Int) -> Unit,
    val onBack: () -> Unit,
    val onSort: () -> Unit,
    val sortLabel: String,
    /** False while the intro or a menu is on top: nothing grabs focus then. */
    val active: Boolean,
) {
    val startIndex get() = games.indexOfFirst { it.uri == focusedUri }.coerceAtLeast(0)
    val focused get() = games.getOrNull(startIndex)
}

@Composable
fun ConsolePage(skin: ConsoleSkin, p: SkinProps) {
    when (skin) {
        ConsoleSkin.WAVE -> WavePage(p)
        ConsoleSkin.CHANNELS -> ChannelsPage(p)
        ConsoleSkin.HOME_ROW -> HomeRowPage(p)
        ConsoleSkin.TWO_SCREEN -> TwoScreenPage(p)
        ConsoleSkin.TILES -> TilesPage(p)
        ConsoleSkin.CAROUSEL -> CarouselPage(p)
        ConsoleSkin.SHELF -> ShelfPage(p)
        ConsoleSkin.CABINET -> CabinetPage(p)
        ConsoleSkin.WII_MENU -> WiiMenuPage(p)
        ConsoleSkin.XMB -> XmbPage(p)
        ConsoleSkin.THREE_DS -> ThreeDsPage(p)
        ConsoleSkin.SWITCH_HOME -> SwitchPage(p)
        ConsoleSkin.PS4_HOME -> Ps4Page(p)
        ConsoleSkin.PS5_HOME -> Ps5Page(p)
        ConsoleSkin.X360_DASH -> Xbox360Page(p)
        ConsoleSkin.GC_MENU -> GcCubePage(p)
        ConsoleSkin.PS2_BROWSER -> Ps2Page(p)
        ConsoleSkin.PS1_CARD -> Ps1Page(p)
        ConsoleSkin.VITA_BUBBLES -> VitaPage(p)
        ConsoleSkin.WIIU_MENU -> WiiUPage(p)
        ConsoleSkin.DSI_MENU -> DsPage(p)
        ConsoleSkin.DC_MENU -> DreamcastPage(p)
        ConsoleSkin.CLASSIC_MINI -> ClassicMiniPage(p)
        ConsoleSkin.STEAM_OS -> SteamOsPage(p)
        ConsoleSkin.WINDOWS_DESK -> WindowsPage(p)
        ConsoleSkin.XBOX_ORB -> XboxOrbPage(p)
        ConsoleSkin.DESKTOP -> DesktopPage(p)
        ConsoleSkin.BASIC -> BasicPage(p)
    }
}

// ---------- shared bits ----------

/** A focusable game item: reports focus, plays the move tick, opens with A or a tap. */
@Composable
private fun Modifier.item(p: SkinProps, i: Int, first: FocusRequester, onFocused: (Boolean) -> Unit = {}): Modifier {
    val sounds = LocalUiSounds.current
    val g = p.games[i]
    return this
        .then(if (i == p.startIndex) Modifier.focusRequester(first) else Modifier)
        .onFocusChanged { if (it.isFocused) { p.onFocus(g); sounds?.play(UiSounds.Kind.MOVE) }; onFocused(it.isFocused) }
        .clickable(remember { MutableInteractionSource() }, null) { sounds?.play(UiSounds.Kind.SELECT); p.onPlay(g) }
}

@Composable
private fun GrabFocus(p: SkinProps, first: FocusRequester) {
    LaunchedEffect(p.active, p.games.isNotEmpty()) { if (p.active && p.games.isNotEmpty()) { first.grab() } }
}

@Composable
private fun Art(g: GameEntity, system: GameSystem, modifier: Modifier, wide: Boolean = false, titleSize: Float = 13f) {
    val path = if (wide) g.heroPath ?: g.coverPath else g.coverPath
    if (path != null) Box(modifier) {
        AsyncImage(File(path), g.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        if (g.uri in com.eclipse.launcher.core.design.LocalCrowned.current) Text("♛", color = Color(0xFFFFD24A), fontSize = (titleSize + 3).sp,
            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).background(Color.Black.copy(alpha = 0.55f), CircleShape).padding(horizontal = 5.dp))
    }
    else GameCover(g, system, modifier, titleSize = titleSize.sp)
}

@Composable
private fun Clock(color: Color, size: Float = 18f, weight: FontWeight = FontWeight.Medium) {
    var now by remember { mutableStateOf(java.time.LocalTime.now()) }
    LaunchedEffect(Unit) { while (true) { now = java.time.LocalTime.now(); delay(15_000) } }
    Text(now.format(java.time.format.DateTimeFormatter.ofPattern("h:mm")), color = color, fontSize = size.sp, fontWeight = weight)
}

@Composable
private fun RoundButton(label: String, bg: Color, fg: Color, size: Dp = 54.dp, glyph: String = label.take(1), onClick: () -> Unit) {
    var f by remember { mutableStateOf(false) }
    val s by animateFloatAsState(if (f) 1.12f else 1f, spring(0.65f, 900f), label = "rb")
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(size).scale(s).shadow(if (f) 10.dp else 2.dp, CircleShape).clip(CircleShape).background(bg)
            .border(if (f) 3.dp else 0.dp, if (f) Color(0xFF00C3E3) else Color.Transparent, CircleShape)
            .onFocusChanged { f = it.isFocused }.clickable(remember { MutableInteractionSource() }, null, onClick = onClick),
            contentAlignment = Alignment.Center) {
            Text(glyph, color = fg, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Text(label, color = fg.copy(alpha = if (f) 1f else 0.6f), fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

// ---------- WAVE (PlayStation family) ----------

@Composable
private fun WavePage(p: SkinProps) {
    val tint = p.system.tint
    val t = rememberInfiniteTransition(label = "wave")
    val phase by t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(16_000, easing = LinearEasing)), label = "ph")
    val first = remember { FocusRequester() }
    val list = rememberLazyListState(p.startIndex)
    GrabFocus(p, first)
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(lerp(tint, Color.Black, 0.55f), lerp(tint, Color.Black, 0.2f), lerp(tint, Color.Black, 0.6f))))) {
        Canvas(Modifier.fillMaxSize()) {
            for (k in 0..2) {
                val path = Path()
                val amp = size.height * (0.06f + k * 0.025f)
                val mid = size.height * (0.58f + k * 0.04f)
                path.moveTo(0f, mid)
                var x = 0f
                while (x <= size.width) {
                    path.lineTo(x, mid + amp * sin(x / size.width * 2.2f * PI.toFloat() + phase * (1 + k * 0.3f) + k).toFloat())
                    x += 8f
                }
                drawPath(path, Color.White.copy(alpha = 0.10f - k * 0.025f), style = Stroke(width = 2f + k * 6f))
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val anchor = maxHeight * 0.30f
            // Categories across the top, the current one lit (LB switches)
            Row(Modifier.padding(start = 70.dp, top = 28.dp), verticalAlignment = Alignment.Bottom) {
                p.filterLabels.forEachIndexed { i, l ->
                    Text(l, color = Color.White.copy(alpha = if (i == p.filter) 1f else 0.35f), fontSize = if (i == p.filter) 22.sp else 15.sp,
                        fontWeight = if (i == p.filter) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.padding(end = 28.dp).clickable { p.onFilter(i) })
                }
            }
            Row(Modifier.align(Alignment.TopEnd).padding(top = 26.dp, end = 34.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(p.system.name + "   ", color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp)
                Clock(Color.White)
            }
            LazyColumn(state = list, contentPadding = PaddingValues(top = anchor, bottom = maxHeight * 0.55f), modifier = Modifier.fillMaxSize()) {
                itemsIndexed(p.games, key = { _, g -> g.uri }) { i, g ->
                    var f by remember { mutableStateOf(false) }
                    LaunchedEffect(f) { if (f) list.animateScrollToItem(i) }
                    val icon by animateDpAsState(if (f) 92.dp else 58.dp, spring(0.85f, 800f), label = "ic")
                    Row(Modifier.fillMaxWidth().padding(start = 70.dp, top = 4.dp, bottom = 4.dp).item(p, i, first) { f = it }, verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(icon).shadow(if (f) 14.dp else 0.dp, RoundedCornerShape(8.dp)).clip(RoundedCornerShape(8.dp))) {
                            Art(g, p.system, Modifier.fillMaxSize())
                        }
                        Column(Modifier.padding(start = 22.dp)) {
                            Text(g.title, color = Color.White.copy(alpha = if (f) 1f else 0.55f), fontSize = if (f) 24.sp else 17.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (f) Text(playLine(g), color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

internal fun playLine(g: GameEntity): String = when {
    g.playSeconds >= 3600 -> "Played %dh %02dm".format(g.playSeconds / 3600, g.playSeconds / 60 % 60)
    g.playSeconds >= 60 -> "Played ${g.playSeconds / 60} min"
    g.lastPlayedAt != null -> "Played"
    else -> "Not played yet"
}

// ---------- CHANNELS (Wii / Wii U) ----------

@Composable
private fun ChannelsPage(p: SkinProps) {
    val first = remember { FocusRequester() }
    val grid = rememberLazyGridState(p.startIndex)
    GrabFocus(p, first)
    val blue = Color(0xFF34BEED)
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFF4F6F8), Color(0xFFDDE2E7))))) {
        LazyVerticalGrid(GridCells.Fixed(4), state = grid, modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 46.dp, end = 46.dp, top = 30.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            itemsIndexed(p.games, key = { _, g -> g.uri }) { i, g ->
                var f by remember { mutableStateOf(false) }
                val s by animateFloatAsState(if (f) 1.06f else 1f, spring(0.65f, 900f), label = "ch")
                val shape = RoundedCornerShape(18.dp)
                Box(Modifier.fillMaxWidth().aspectRatio(1.55f).scale(s).shadow(if (f) 16.dp else 3.dp, shape, ambientColor = blue, spotColor = blue)
                    .clip(shape).background(Color.White).border(if (f) 4.dp else 3.dp, if (f) blue else Color(0xFFC9CED4), shape)
                    .item(p, i, first) { f = it }.padding(5.dp).clip(RoundedCornerShape(14.dp))) {
                    Art(g, p.system, Modifier.fillMaxSize(), wide = true)
                }
            }
        }
        // Bottom bar: a curved white panel with the clock in the middle and round buttons at the sides
        Box(Modifier.fillMaxWidth().height(96.dp).background(Brush.verticalGradient(listOf(Color(0xFFE9EDF0), Color(0xFFCCD2D8))))) {
            Row(Modifier.fillMaxSize().padding(horizontal = 36.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton("Back", Color.White, Color(0xFF8A9199), glyph = "‹", onClick = p.onBack)
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Clock(Color(0xFF8A9199), 34f, FontWeight.Light)
                    Text(p.focused?.title ?: p.system.name, color = Color(0xFF8A9199), fontSize = 13.sp, maxLines = 1)
                }
                Spacer(Modifier.weight(1f))
                RoundButton(p.filterLabels[(p.filter + 1) % p.filterLabels.size], Color.White, Color(0xFF8A9199), glyph = "★") { p.onFilter((p.filter + 1) % p.filterLabels.size) }
            }
        }
    }
}

// ---------- HOME_ROW (Switch) ----------

@Composable
private fun HomeRowPage(p: SkinProps) {
    val first = remember { FocusRequester() }
    val row = rememberLazyListState(p.startIndex)
    GrabFocus(p, first)
    val cyan = Color(0xFF00C3E3)
    val bg = Color(0xFF2D2D2D)
    Column(Modifier.fillMaxSize().background(bg)) {
        Row(Modifier.fillMaxWidth().padding(start = 40.dp, end = 40.dp, top = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(p.system.tint), contentAlignment = Alignment.Center) {
                Text(p.system.short.take(2), color = Color.White, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.weight(1f))
            Clock(Color.White, 20f)
        }
        Spacer(Modifier.weight(0.6f))
        Text(p.focused?.title ?: "", color = cyan, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 64.dp, bottom = 10.dp))
        LazyRow(state = row, contentPadding = PaddingValues(horizontal = 60.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            itemsIndexed(p.games, key = { _, g -> g.uri }) { i, g ->
                var f by remember { mutableStateOf(false) }
                LaunchedEffect(f) { if (f) row.animateScrollToItem((i - 1).coerceAtLeast(0)) }
                Box(Modifier.size(230.dp).border(if (f) 5.dp else 0.dp, if (f) cyan else Color.Transparent, RoundedCornerShape(4.dp))
                    .padding(if (f) 7.dp else 0.dp).item(p, i, first) { f = it }) {
                    Art(g, p.system, Modifier.fillMaxSize())
                }
            }
        }
        Spacer(Modifier.weight(0.5f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterHorizontally)) {
            val glyphs = listOf("▦", "★", "◷")
            p.filterLabels.forEachIndexed { i, l -> RoundButton(l, if (i == p.filter) cyan else Color(0xFF474747), Color.White, glyph = glyphs.getOrElse(i) { "•" }) { p.onFilter(i) } }
            RoundButton("Sort: ${p.sortLabel}", Color(0xFF474747), Color.White, glyph = "⇅", onClick = p.onSort)
            RoundButton("Home", Color(0xFF474747), Color.White, glyph = "⌂", onClick = p.onBack)
        }
        Spacer(Modifier.weight(0.4f))
        Box(Modifier.fillMaxWidth().height(1.dp).padding(horizontal = 30.dp).background(Color.White.copy(alpha = 0.25f)))
        Spacer(Modifier.height(44.dp))
    }
}

// ---------- TWO_SCREEN (DS / 3DS) ----------

@Composable
private fun TwoScreenPage(p: SkinProps) {
    val first = remember { FocusRequester() }
    val grid = rememberLazyGridState(p.startIndex)
    GrabFocus(p, first)
    val g = p.focused
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFF7F7F7), Color(0xFFE4E4E4)))).padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Upper screen: the selected game
        Box(Modifier.weight(1f).aspectRatio(1.67f).shadow(8.dp, RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp)).background(Color.Black)) {
            if (g != null) {
                (g.heroPath ?: g.coverPath)?.let { AsyncImage(File(it), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().alpha(0.55f)) }
                Row(Modifier.fillMaxSize().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.fillMaxHeight(0.85f).aspectRatio(0.9f).clip(RoundedCornerShape(8.dp))) { Art(g, p.system, Modifier.fillMaxSize()) }
                    Column(Modifier.padding(start = 18.dp)) {
                        Text(g.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(playLine(g), color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp)
                    }
                }
            }
            Box(Modifier.align(Alignment.TopEnd).padding(10.dp)) { Clock(Color.White, 14f) }
        }
        // Lower screen: the icon grid
        Box(Modifier.weight(1f).aspectRatio(1.33f).shadow(8.dp, RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp)).background(Color(0xFFFAFAFA))) {
            LazyVerticalGrid(GridCells.Fixed(6), state = grid, contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(p.games, key = { _, x -> x.uri }) { i, x ->
                    var f by remember { mutableStateOf(false) }
                    Box(Modifier.aspectRatio(1f).border(if (f) 3.dp else 1.dp, if (f) Color(0xFF3FB7F0) else Color(0xFFDDDDDD), RoundedCornerShape(8.dp))
                        .padding(3.dp).clip(RoundedCornerShape(6.dp)).item(p, i, first) { f = it }) {
                        Art(x, p.system, Modifier.fillMaxSize(), titleSize = 9f)
                    }
                }
            }
        }
    }
}

// ---------- TILES (Xbox / 360) ----------

@Composable
private fun TilesPage(p: SkinProps) {
    val first = remember { FocusRequester() }
    val row = rememberLazyListState(p.startIndex)
    GrabFocus(p, first)
    val green = Color(0xFF6CC24A)
    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF2E5A1F), Color(0xFF0E1A0A), Color(0xFF050805)), Offset(300f, 200f), 1600f))) {
        Column(Modifier.fillMaxSize().padding(top = 26.dp)) {
            Row(Modifier.padding(start = 60.dp), verticalAlignment = Alignment.Bottom) {
                p.filterLabels.forEachIndexed { i, l ->
                    Text(l.lowercase(), color = Color.White.copy(alpha = if (i == p.filter) 1f else 0.35f), fontSize = if (i == p.filter) 34.sp else 24.sp,
                        fontWeight = FontWeight.Light, modifier = Modifier.padding(end = 30.dp).clickable { p.onFilter(i) })
                }
                Spacer(Modifier.weight(1f)); Box(Modifier.padding(end = 40.dp)) { Clock(Color.White) }
            }
            Spacer(Modifier.weight(1f))
            LazyRow(state = row, contentPadding = PaddingValues(horizontal = 60.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom) {
                itemsIndexed(p.games, key = { _, g -> g.uri }) { i, g ->
                    var f by remember { mutableStateOf(false) }
                    LaunchedEffect(f) { if (f) row.animateScrollToItem((i - 1).coerceAtLeast(0)) }
                    val w by animateDpAsState(if (f) 420.dp else 170.dp, spring(0.85f, 750f), label = "tw")
                    Box(Modifier.width(w).height(240.dp).border(if (f) 3.dp else 0.dp, if (f) green else Color.Transparent)
                        .background(Color(0xFF1C2A16)).item(p, i, first) { f = it }) {
                        Art(g, p.system, Modifier.fillMaxSize(), wide = f)
                        if (f) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.8f))))
                        if (f) Text(g.title, color = Color.White, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.BottomStart).padding(14.dp))
                    }
                }
            }
            Spacer(Modifier.weight(1.2f))
        }
    }
}

// ---------- CAROUSEL (GameCube, Dreamcast, Saturn) ----------

@Composable
private fun CarouselPage(p: SkinProps) {
    val first = remember { FocusRequester() }
    val row = rememberLazyListState(p.startIndex)
    GrabFocus(p, first)
    val tint = p.system.tint
    val spin = rememberInfiniteTransition(label = "spin")
    val turn by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(40_000, easing = LinearEasing)), label = "t")
    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(lerp(tint, Color.White, 0.15f), lerp(tint, Color.Black, 0.55f), Color(0xFF08080C)), radius = 1500f))) {
        // slow turning rings behind the discs
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2, size.height * 0.48f)
            for (k in 1..5) {
                val r = size.minDimension * (0.18f + k * 0.1f)
                drawArc(Color.White.copy(alpha = 0.05f + 0.015f * k), turn * (if (k % 2 == 0) 1 else -1) + k * 40f, 250f, false,
                    Offset(c.x - r, c.y - r), androidx.compose.ui.geometry.Size(r * 2, r * 2), style = Stroke(width = 3f + k))
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val side = 200.dp
            LazyRow(state = row, modifier = Modifier.align(Alignment.Center).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = (maxWidth - side) / 2), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                itemsIndexed(p.games, key = { _, g -> g.uri }) { i, g ->
                    var f by remember { mutableStateOf(false) }
                    LaunchedEffect(f) { if (f) row.animateScrollToItem(i) }
                    val s by animateFloatAsState(if (f) 1.25f else 0.78f, spring(0.8f, 800f), label = "cs")
                    Box(Modifier.width(side).aspectRatio(0.72f).scale(s).alpha(if (f) 1f else 0.6f)
                        .shadow(if (f) 20.dp else 0.dp, RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp)).item(p, i, first) { f = it }) {
                        Art(g, p.system, Modifier.fillMaxSize())
                    }
                }
            }
            Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 70.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(p.focused?.title ?: "", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(p.focused?.let(::playLine) ?: "", color = Color.White.copy(alpha = 0.65f), fontSize = 14.sp)
            }
            Row(Modifier.align(Alignment.TopCenter).padding(top = 26.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(p.system.name.uppercase() + "  ·  " + p.filterLabels[p.filter], color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, letterSpacing = 2.sp)
            }
            Box(Modifier.align(Alignment.TopEnd).padding(top = 22.dp, end = 30.dp)) { Clock(Color.White) }
        }
    }
}

// ---------- SHELF (cartridge consoles) ----------

@Composable
private fun ShelfPage(p: SkinProps) {
    val first = remember { FocusRequester() }
    val grid = rememberLazyGridState(p.startIndex)
    GrabFocus(p, first)
    val wood = Color(0xFF6B4A2F)
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF2A1D14), Color(0xFF1A120C))))) {
        Row(Modifier.fillMaxWidth().padding(start = 46.dp, end = 40.dp, top = 22.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(p.system.name, color = Color(0xFFF3E3CF), fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            Text("   ${p.filterLabels[p.filter]}  ·  ${p.games.size}", color = Color(0xFFF3E3CF).copy(alpha = 0.55f), fontSize = 15.sp)
            Spacer(Modifier.weight(1f))
            Text(p.focused?.title ?: "", color = Color(0xFFFFC870), fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(380.dp))
            Spacer(Modifier.width(18.dp)); Clock(Color(0xFFF3E3CF))
        }
        LazyVerticalGrid(GridCells.Fixed(6), state = grid, modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 30.dp, vertical = 10.dp)) {
            itemsIndexed(p.games, key = { _, g -> g.uri }) { i, g ->
                var f by remember { mutableStateOf(false) }
                val lift by animateDpAsState(if (f) (-14).dp else 0.dp, spring(0.65f, 900f), label = "lift")
                Column {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 9.dp).padding(top = 18.dp).aspectRatio(0.74f)
                        .offset(y = lift)
                        .shadow(if (f) 16.dp else 6.dp, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp))
                        .border(if (f) 3.dp else 0.dp, if (f) Color(0xFFFFC870) else Color.Transparent, RoundedCornerShape(4.dp))
                        .item(p, i, first) { f = it }) {
                        Art(g, p.system, Modifier.fillMaxSize(), titleSize = 11f)
                    }
                    // the shelf plank under each row
                    Box(Modifier.fillMaxWidth().height(14.dp).background(Brush.verticalGradient(listOf(lerp(wood, Color.White, 0.15f), wood, lerp(wood, Color.Black, 0.5f)))))
                }
            }
        }
    }
}



// ---------- CABINET (Arcade) ----------

@Composable
private fun CabinetPage(p: SkinProps) {
    val cur = rememberMenuCursor(p)
    val list = rememberLazyListState(p.startIndex)
    LaunchedEffect(cur.index) { if (p.games.isNotEmpty()) list.animateScrollToItem((cur.index - 4).coerceAtLeast(0)) }
    val g = p.games.getOrNull(cur.index)
    val t = rememberInfiniteTransition(label = "neon")
    val glow by t.animateFloat(0.75f, 1f, infiniteRepeatable(tween(1400), androidx.compose.animation.core.RepeatMode.Reverse), label = "g")
    val neon = Color(0xFFFF3EA5); val cyan = Color(0xFF35E6FF)
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0B0716), Color(0xFF140A26), Color(0xFF07040D)))).menuKeys(p, cur) { k ->
        when (k) {
            Key.DirectionDown -> (cur.index + 1).coerceAtMost(p.games.size - 1)
            Key.DirectionUp -> (cur.index - 1).coerceAtLeast(0)
            Key.DirectionRight -> (cur.index + 8).coerceAtMost(p.games.size - 1)
            Key.DirectionLeft -> (cur.index - 8).coerceAtLeast(0)
            else -> null
        }
    }) {
        // Marquee
        Box(Modifier.fillMaxWidth().height(70.dp).background(Brush.horizontalGradient(listOf(Color(0xFF1C0F33), Color(0xFF2A1248), Color(0xFF1C0F33)))),
            contentAlignment = Alignment.Center) {
            Text((g?.title ?: p.system.name).uppercase(), color = neon.copy(alpha = glow), fontSize = 28.sp, fontWeight = FontWeight.Black, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 40.dp))
            Row(Modifier.align(Alignment.CenterEnd).padding(end = 24.dp)) { Clock(cyan, 16f) }
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(Brush.horizontalGradient(listOf(cyan, neon, cyan))))
        Row(Modifier.weight(1f).fillMaxWidth().padding(28.dp)) {
            // Neon list
            LazyColumn(state = list, modifier = Modifier.weight(0.42f).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                itemsIndexed(p.games, key = { _, x -> x.uri }) { i, x ->
                    val f = i == cur.index
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(if (f) neon.copy(alpha = 0.18f) else Color.Transparent)
                        .menuTap(p, cur, i).padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (f) "▶ " else "   ", color = cyan, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(x.title.uppercase(), color = if (f) Color.White else cyan.copy(alpha = 0.55f), fontSize = if (f) 17.sp else 15.sp,
                            fontWeight = if (f) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(Modifier.width(26.dp))
            // CRT screen with scanlines
            Column(Modifier.weight(0.58f).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(26.dp)).background(Color.Black)
                    .border(6.dp, Color(0xFF241638), RoundedCornerShape(26.dp))) {
                    if (g != null) Art(g, p.system, Modifier.fillMaxSize().padding(10.dp).clip(RoundedCornerShape(18.dp)), wide = true, titleSize = 20f)
                    Canvas(Modifier.fillMaxSize()) {
                        var y = 0f
                        while (y < size.height) { drawRect(Color.Black.copy(alpha = 0.22f), androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Size(size.width, 1.5f)); y += 4f }
                    }
                    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)), radius = 900f)))
                }
                Text(if (g != null) "PRESS  A  TO  PLAY" + (if (g.playSeconds > 0) "    ·    ${playLine(g).uppercase()}" else "") else "INSERT COIN",
                    color = Color(0xFFFFD24A).copy(alpha = glow), fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}
