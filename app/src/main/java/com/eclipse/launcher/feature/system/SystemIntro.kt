package com.eclipse.launcher.feature.system

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eclipse.launcher.core.design.CardTitle
import com.eclipse.launcher.core.library.GameSystem
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * The "power on" you see when you open a system, Konsoru-style: each family of consoles gets its own short motion
 * (about 1.6 s) in its own colours, then the system's name settles in. The motion is ECLIPSE's own and only hints
 * at each console's feel: no console logos, real startup sounds or system fonts. Any button or a tap skips it;
 * Back still goes back. Off in Theme Studio (System intros, or Fast boot), and with Reduce motion.
 */
@Composable
fun SystemIntro(system: GameSystem, environment: Environment, sound: Boolean = false, onDone: () -> Unit) {
    val style = remember(system.id) { IntroStyle.of(system.id) }
    val p = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    val focus = remember { FocusRequester() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val ctx = LocalContext.current
    val finished = remember { booleanArrayOf(false) }
    fun finish() { if (!finished[0]) { finished[0] = true; onDone() } }
    fun skip() = scope.launch { p.snapTo(1f); fade.animateTo(0f, tween(140)); finish() }
    LaunchedEffect(Unit) {
        runCatching { focus.requestFocus() }
        if (sound) scope.launch { IntroChime.play(ctx, style) }
        p.animateTo(1f, tween(style.ms, easing = LinearEasing))
        fade.animateTo(0f, tween(280, easing = FastOutSlowInEasing))
        finish()
    }
    val bg = style.background(system)
    val ink = style.ink(system)
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }.background(bg)
            .focusRequester(focus).focusable()
            .onPreviewKeyEvent { e ->
                if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.keyCode != android.view.KeyEvent.KEYCODE_BACK) { skip(); true } else false
            }
            .clickable(remember { MutableInteractionSource() }, null) { skip() },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) { style.draw(this, p.value, system) }
        val shown = ((p.value - style.textAt) / 0.22f).coerceIn(0f, 1f)
        val drop = if (style == IntroStyle.SCROLL) 0f else (1f - shown) * 18f
        Column(
            Modifier.graphicsLayer {
                alpha = if (style == IntroStyle.SCROLL) 1f else shown
                translationY = if (style == IntroStyle.SCROLL) scrollY(p.value, size.height) else drop.dp.toPx()
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(system.name, style = CardTitle.copy(fontSize = 64.sp, lineHeight = 66.sp), color = ink)
            Spacer(Modifier.height(6.dp))
            Text("${system.maker}  ·  ${system.year}".uppercase(), style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp),
                color = ink.copy(alpha = 0.6f * if (style == IntroStyle.SCROLL) shownScroll(p.value) else shown))
        }
        // A light band that passes over the name (handhelds and Sega consoles)
        if (style.sheen) Canvas(Modifier.fillMaxSize()) {
            val t = ((p.value - style.textAt - 0.08f) / 0.3f).coerceIn(0f, 1f)
            if (t in 0.001f..0.999f) {
                val x = size.width * (-0.2f + 1.4f * t)
                drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.22f), Color.Transparent),
                    start = Offset(x - 120f, 0f), end = Offset(x + 120f, size.height)))
            }
        }
    }
}

/** The Game Boy-style name scroll: comes down from the top and stops in the middle. */
private fun scrollY(t: Float, height: Float): Float {
    val k = (t / 0.62f).coerceIn(0f, 1f)
    return -height * 0.55f * (1f - k)
}
private fun shownScroll(t: Float) = ((t - 0.62f) / 0.2f).coerceIn(0f, 1f)

private fun ease(x: Float) = (1f - (1f - x.coerceIn(0f, 1f)).let { it * it * it })
private fun seg(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)

/** One look per family of consoles. */
enum class IntroStyle(val ms: Int, val textAt: Float, val sheen: Boolean = false) {
    CUBE(1700, 0.62f),        // GameCube: a cube drops, rolls to the middle and opens into an outline
    TOWERS(1800, 0.58f),      // PS2: light towers rise out of a blue fog
    SHARDS(1600, 0.56f),      // PS1: four coloured lights meet in the middle
    WAVE(1700, 0.5f),         // PS3, PSP: a soft ribbon of light flows across
    BUBBLES(1600, 0.52f),     // Vita: bubbles drift up
    RAYS(1600, 0.5f),         // PS4: rays of blue light
    RINGS(1700, 0.5f),        // Wii, Wii U: soft rings spread on white
    SNAP(1400, 0.58f),        // Switch: two halves slide in and click together
    SPLIT(1500, 0.55f),       // DS, 3DS: two screens light up one after the other
    QUAD(1700, 0.62f),        // N64: four coloured cubes turn and lock together
    SCROLL(1700, 0.62f),      // Game Boy: the name scrolls down to the middle
    BAND(1400, 0.42f, sheen = true),   // GBA, Game Gear, Lynx...: a light band over the name
    METAL(1400, 0.4f, sheen = true),   // Sega home consoles: a metal sweep
    SPIRAL(1700, 0.6f),       // Dreamcast: orange dots spiral in
    ORB(1600, 0.55f),         // Xbox: a green glow opens
    LINE(1250, 0.4f);         // everything else: a line of light opens

    fun background(s: GameSystem): Color = when (this) {
        RINGS, SPIRAL -> Color(0xFFF5F6F8)
        SCROLL -> if (s.id == "gb") Color(0xFFC9D6A3) else Color(0xFFF2F2EE)
        SNAP -> Color(0xFF1B1C1F)
        CUBE -> Color(0xFF15122A)
        TOWERS -> Color(0xFF040B1E)
        SHARDS, ORB, METAL -> Color.Black
        else -> lerp(s.tint, Color.Black, 0.84f)
    }

    fun ink(s: GameSystem): Color = when (this) {
        RINGS -> Color(0xFF6B7280)
        SPIRAL -> Color(0xFF3A3A3A)
        SCROLL -> if (s.id == "gb") Color(0xFF2E3B22) else Color(0xFF3B3B5A)
        else -> Color.White
    }

    fun draw(d: DrawScope, t: Float, s: GameSystem) = with(d) {
        val w = size.width; val h = size.height; val c = center; val u = size.minDimension
        when (this@IntroStyle) {
            CUBE -> {
                val side = u * 0.13f
                val purple = Color(0xFF7B6CF6)
                // drop from above with a small bounce, then roll right to the middle in quarter turns
                val dropT = ease(seg(t, 0f, 0.25f))
                val bounce = if (t in 0.25f..0.32f) sin(seg(t, 0.25f, 0.32f) * PI.toFloat()) * side * 0.18f else 0f
                val rollT = seg(t, 0.3f, 0.55f)
                val x = c.x - side * 2.5f + side * 2.5f * rollT
                val y = -side + (c.y - side * 0.8f + side) * dropT - bounce
                if (t < 0.6f) rotate(90f * (rollT * 2).toInt() + 90f * ((rollT * 2) % 1f), Offset(x, y)) {
                    drawRoundRect(purple, Offset(x - side / 2, y - side / 2), Size(side, side), CornerRadius(side * 0.12f))
                    drawRoundRect(Color.White.copy(alpha = 0.25f), Offset(x - side / 2, y - side / 2), Size(side, side * 0.35f), CornerRadius(side * 0.12f))
                }
                // it opens into an isometric cube outline that fades back as the name appears
                val open = ease(seg(t, 0.55f, 0.8f))
                if (open > 0f) {
                    val r = side * (0.6f + 1.4f * open); val cy = c.y - u * 0.02f
                    val a = Color.White.copy(alpha = 0.85f * (1f - seg(t, 0.82f, 1f) * 0.6f))
                    val top = Offset(c.x, cy - r); val l = Offset(c.x - r * 0.87f, cy - r * 0.5f); val rr = Offset(c.x + r * 0.87f, cy - r * 0.5f)
                    val mid = Offset(c.x, cy); val bl = Offset(c.x - r * 0.87f, cy + r * 0.5f); val br = Offset(c.x + r * 0.87f, cy + r * 0.5f); val bot = Offset(c.x, cy + r)
                    val sw = u * 0.006f
                    listOf(top to l, top to rr, l to mid, rr to mid, mid to bot, l to bl, rr to br, bl to bot, br to bot).forEach { (a1, b1) -> drawLine(a.copy(alpha = a.alpha * 0.35f), a1, b1, sw) }
                    drawCircle(purple.copy(alpha = 0.25f * open), r * 1.6f, mid)
                }
            }
            TOWERS -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF020611), Color(0xFF0A2A6B).copy(alpha = 0.9f)), startY = h * 0.3f, endY = h))
                for (i in 0 until 14) {
                    val fx = ((i * 0.618f) % 1f); val delay = (i % 5) * 0.06f
                    val grow = ease(seg(t, delay, delay + 0.5f))
                    val tw = w * (0.025f + 0.02f * ((i * 7) % 3)); val th = h * (0.22f + 0.35f * ((i * 37 % 10) / 10f)) * grow
                    val x = w * (0.06f + 0.88f * fx)
                    drawRect(Brush.verticalGradient(listOf(Color(0xFF6FA8FF).copy(alpha = 0.55f), Color(0xFF1E4DB7).copy(alpha = 0.08f)), startY = h - th, endY = h),
                        Offset(x, h - th), Size(tw, th))
                }
                // drifting specks
                for (i in 0 until 40) {
                    val px = ((i * 0.37f + t * 0.05f * (1 + i % 3)) % 1f) * w; val py = h * (0.15f + 0.8f * ((i * 0.53f) % 1f)) - t * h * 0.08f
                    drawCircle(Color.White.copy(alpha = 0.35f * sin(PI.toFloat() * seg(t, 0f, 1f))), u * 0.003f, Offset(px, py))
                }
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF8DB7FF).copy(alpha = 0.18f)), startY = h * 0.55f, endY = h))
            }
            SHARDS -> {
                val cols = listOf(Color(0xFFE8473F), Color(0xFFF2C230), Color(0xFF39B26B), Color(0xFF3B7BE0))
                val meet = ease(seg(t, 0.05f, 0.45f)); val sq = u * 0.05f
                val starts = listOf(Offset(-0.6f, -0.5f), Offset(0.6f, -0.5f), Offset(-0.6f, 0.5f), Offset(0.6f, 0.5f))
                val ends = listOf(Offset(-0.5f, -0.5f), Offset(0.5f, -0.5f), Offset(-0.5f, 0.5f), Offset(0.5f, 0.5f))
                val flash = sin(PI.toFloat() * seg(t, 0.42f, 0.62f))
                drawRect(Color.White.copy(alpha = 0.18f * flash))
                for (i in 0..3) {
                    val sx = c.x + starts[i].x * w; val sy = c.y + starts[i].y * h
                    val ex = c.x + ends[i].x * sq * 2.1f; val ey = c.y - u * 0.18f + ends[i].y * sq * 2.1f
                    val pos = Offset(sx + (ex - sx) * meet, sy + (ey - sy) * meet)
                    drawCircle(cols[i].copy(alpha = 0.35f), sq * 1.8f, pos)
                    drawRoundRect(cols[i], Offset(pos.x - sq, pos.y - sq), Size(sq * 2, sq * 2), CornerRadius(sq * 0.3f))
                }
            }
            WAVE -> {
                drawRect(Brush.verticalGradient(listOf(lerp(s.tint, Color.Black, 0.7f), lerp(s.tint, Color.Black, 0.92f))))
                for (k in 0 until 5) {
                    val path = androidx.compose.ui.graphics.Path()
                    val amp = h * (0.05f + 0.02f * k); val ph = t * 4f + k * 0.7f
                    val reveal = ease(seg(t, k * 0.05f, 0.5f + k * 0.05f))
                    for (i in 0..60) {
                        val x = w * i / 60f * reveal
                        val y = h * 0.62f + sin(i / 60f * 2.6f * PI.toFloat() + ph) * amp + k * h * 0.012f
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, Color.White.copy(alpha = 0.22f - k * 0.03f), style = Stroke(width = u * (0.004f + 0.002f * k)))
                }
            }
            BUBBLES -> {
                drawRect(Brush.radialGradient(listOf(lerp(s.tint, Color.White, 0.15f).copy(alpha = 0.5f), Color.Transparent), c, u))
                for (i in 0 until 26) {
                    val fx = (i * 0.618f) % 1f; val sp = 0.4f + (i % 4) * 0.2f
                    val y = h * (1.1f - ((t * sp + (i * 0.13f)) % 1.2f))
                    val r = u * (0.012f + 0.03f * ((i * 17 % 7) / 7f))
                    drawCircle(Color.White.copy(alpha = 0.12f + 0.1f * (i % 3)), r, Offset(w * fx, y), style = Stroke(width = u * 0.003f))
                    drawCircle(Color.White.copy(alpha = 0.05f), r, Offset(w * fx, y))
                }
            }
            RAYS -> {
                val open = ease(seg(t, 0f, 0.5f))
                for (i in 0 until 9) {
                    val a = (-PI / 2 + (i - 4) * 0.18).toFloat()
                    val len = u * 1.2f * open
                    drawLine(Color(0xFF4F8DFF).copy(alpha = 0.10f + 0.04f * (i % 2)), Offset(c.x, h * 1.05f),
                        Offset(c.x + cos(a) * len, h * 1.05f + sin(a) * len), u * 0.09f)
                }
                drawCircle(Brush.radialGradient(listOf(Color(0xFF6FA8FF).copy(alpha = 0.35f * open), Color.Transparent), Offset(c.x, h), u * 0.7f), u * 0.7f, Offset(c.x, h))
            }
            RINGS -> {
                val tint = if (s.id == "wiiu") Color(0xFF3AA7D8) else Color(0xFF9AA3AF)
                for (k in 0 until 4) {
                    val tk = seg(t, k * 0.12f, 0.55f + k * 0.12f)
                    if (tk <= 0f) continue
                    drawCircle(tint.copy(alpha = 0.35f * (1f - tk)), u * (0.08f + 0.6f * ease(tk)), c, style = Stroke(width = u * 0.006f))
                }
                drawCircle(tint.copy(alpha = 0.12f), u * 0.05f * ease(seg(t, 0f, 0.2f)), c)
            }
            SNAP -> {
                val inT = ease(seg(t, 0f, 0.4f)); val bw = u * 0.09f; val bh = u * 0.34f; val gap = u * 0.008f
                val click = if (t in 0.4f..0.5f) sin(seg(t, 0.4f, 0.5f) * PI.toFloat()) * u * 0.01f else 0f
                val lx = -bw + (c.x - bw - gap + bw) * inT - click
                val rx = w - (w - (c.x + gap)) * inT + click
                val y = c.y - bh / 2 - u * 0.12f
                drawRoundRect(Color(0xFFE6454B), Offset(lx, y), Size(bw, bh), CornerRadius(bw * 0.55f))
                drawRoundRect(Color(0xFF29B2E8), Offset(rx, y), Size(bw, bh), CornerRadius(bw * 0.55f))
                drawCircle(Color.Black.copy(alpha = 0.35f), bw * 0.16f, Offset(lx + bw * 0.5f, y + bh * 0.3f))
                drawCircle(Color.Black.copy(alpha = 0.35f), bw * 0.16f, Offset(rx + bw * 0.5f, y + bh * 0.62f))
                if (t > 0.42f) drawCircle(Color.White.copy(alpha = 0.25f * (1f - seg(t, 0.42f, 0.7f))), u * 0.3f * seg(t, 0.42f, 0.7f), Offset(c.x, y + bh / 2), style = Stroke(u * 0.004f))
            }
            SPLIT -> {
                val sw = u * 0.62f; val sh = sw * 0.6f * 0.5f; val x = c.x - sw / 2
                val top = ease(seg(t, 0.05f, 0.3f)); val bot = ease(seg(t, 0.25f, 0.5f))
                val ink = lerp(s.tint, Color.White, 0.4f)
                drawRoundRect(ink.copy(alpha = 0.18f * top), Offset(x, c.y - sh - u * 0.02f), Size(sw, sh), CornerRadius(u * 0.01f))
                drawRoundRect(ink.copy(alpha = 0.6f * top), Offset(x, c.y - sh - u * 0.02f), Size(sw, sh), CornerRadius(u * 0.01f), style = Stroke(u * 0.004f))
                drawRoundRect(ink.copy(alpha = 0.12f * bot), Offset(x + sw * 0.1f, c.y + u * 0.02f), Size(sw * 0.8f, sh), CornerRadius(u * 0.01f))
                drawRoundRect(ink.copy(alpha = 0.6f * bot), Offset(x + sw * 0.1f, c.y + u * 0.02f), Size(sw * 0.8f, sh), CornerRadius(u * 0.01f), style = Stroke(u * 0.004f))
                if (s.id == "3ds") for (i in 0 until 30) {   // depth: specks at different speeds
                    val z = 0.3f + (i % 5) * 0.2f
                    drawCircle(Color.White.copy(alpha = 0.3f * z), u * 0.004f * z, Offset(((i * 0.61f + t * 0.2f * z) % 1f) * w, h * ((i * 0.37f) % 1f)))
                }
            }
            QUAD -> {
                val cols = listOf(Color(0xFFE53935), Color(0xFF43A047), Color(0xFF1E88E5), Color(0xFFFDD835))
                val spin = 1f - ease(seg(t, 0f, 0.6f)); val sz = u * 0.07f
                for (i in 0..3) {
                    val a = (i * PI / 2 + spin * 2.5 * PI).toFloat()
                    val r = u * (0.075f + 0.25f * spin)
                    val p = Offset(c.x + cos(a) * r, c.y - u * 0.12f + sin(a) * r * 0.55f)
                    rotate(spin * 180f, p) { drawRoundRect(cols[i], Offset(p.x - sz / 2, p.y - sz / 2), Size(sz, sz), CornerRadius(sz * 0.18f)) }
                }
            }
            SCROLL -> {}
            BAND -> drawRect(Brush.radialGradient(listOf(lerp(s.tint, Color.White, 0.1f).copy(alpha = 0.45f * ease(seg(t, 0f, 0.4f))), Color.Transparent), c, u * 0.8f))
            METAL -> {
                val sweep = ease(seg(t, 0f, 0.5f))
                drawRect(Brush.horizontalGradient(listOf(Color(0xFF111418), lerp(s.tint, Color(0xFF9AA4B2), 0.4f).copy(alpha = 0.55f), Color(0xFF111418)),
                    startX = w * (sweep - 0.6f), endX = w * (sweep + 0.2f)))
            }
            SPIRAL -> {
                val orange = Color(0xFFF26B21)
                for (i in 0 until 36) {
                    val k = i / 36f
                    val a = k * 5.5f * PI.toFloat() - t * 4f
                    val r = u * 0.42f * (1f - k) * (1.25f - ease(seg(t, 0f, 0.6f)) * 0.55f)
                    drawCircle(orange.copy(alpha = (0.25f + 0.75f * k) * ease(seg(t, 0f, 0.25f))), u * (0.004f + 0.009f * k), Offset(c.x + cos(a) * r, c.y - u * 0.12f + sin(a) * r))
                }
            }
            ORB -> {
                val g = Color(0xFF59C134)
                val open = ease(seg(t, 0f, 0.5f)); val pulse = 1f + 0.06f * sin(t * 12f)
                drawCircle(Brush.radialGradient(listOf(g.copy(alpha = 0.55f), g.copy(alpha = 0.12f), Color.Transparent), Offset(c.x, c.y - u * 0.12f), u * 0.35f * open * pulse),
                    u * 0.35f * open * pulse, Offset(c.x, c.y - u * 0.12f))
                if (s.id == "xbox360") for (k in 0..2) {
                    val a = 0.4f * (1f - abs(k - 1f)) + 0.2f
                    drawCircle(g.copy(alpha = a * open), u * (0.09f + k * 0.035f), Offset(c.x, c.y - u * 0.12f), style = Stroke(u * 0.006f))
                } else drawCircle(Color(0xFFB6F59A).copy(alpha = 0.8f * open), u * 0.035f, Offset(c.x, c.y - u * 0.12f))
            }
            LINE -> {
                val open = seg(t, 0f, 0.35f); val lift = seg(t, 0.25f, 0.7f)
                val lw = w * open; val lh = 2.dp.toPx() + h * 0.5f * lift * lift
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, s.tint.copy(alpha = 0.55f), Color.Transparent), startY = c.y - lh, endY = c.y + lh),
                    Offset(c.x - lw / 2, c.y - lh), Size(lw, lh * 2))
                drawRect(s.tint.copy(alpha = 1f - lift * 0.6f), Offset(c.x - lw / 2, c.y - 1.dp.toPx()), Size(lw, 2.dp.toPx()))
            }
        }
    }

    companion object {
        fun of(id: String): IntroStyle = when (id) {
            "gc" -> CUBE
            "ps2" -> TOWERS
            "psx" -> SHARDS
            "ps3", "psp" -> WAVE
            "psvita" -> BUBBLES
            "ps4" -> RAYS
            "wii", "wiiu" -> RINGS
            "switch" -> SNAP
            "nds", "3ds" -> SPLIT
            "n64" -> QUAD
            "gb", "gbc" -> SCROLL
            "gba", "gg", "lynx", "ngp", "ws", "pokemini", "gameandwatch" -> BAND
            "genesis", "segacd", "32x", "saturn", "sms", "sg1000", "neogeo", "neogeocd" -> METAL
            "dreamcast" -> SPIRAL
            "xbox", "xbox360" -> ORB
            else -> LINE
        }
    }
}
