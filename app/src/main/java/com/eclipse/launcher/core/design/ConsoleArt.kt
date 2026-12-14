package com.eclipse.launcher.core.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.eclipse.launcher.core.library.GameSystem

/**
 * ECLIPSE's default picture for a system, used until you pick an art pack or your own picture: a card in the
 * system's colours with a clean outline of its hardware (handheld, clamshell, cube, disc console...), its name and
 * maker. Drawn by the app, so no logos or photos belong to anyone else.
 */
@Composable
fun ConsoleCard(system: GameSystem, modifier: Modifier = Modifier, games: Int? = null, nameSize: TextUnit = 17.sp, showName: Boolean = true) {
    // ECLIPSE's own system art (assets/sysart, drawn by tools/sysart.js): square for tiles, wide for banners
    if (BundledSystemArt.has(system.id)) {
        androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
            val wide = maxHeight.value > 0f && maxWidth / maxHeight > 1.35f
            coil.compose.AsyncImage(BundledSystemArt.uri(system.id, wide), system.name,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
            if (showName) Column(Modifier.fillMaxWidth().align(Alignment.BottomStart)
                .background(Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.5f))).padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(system.name, style = CardTitle.copy(fontSize = nameSize, lineHeight = nameSize * 1.05f), color = Color.White, maxLines = 2)
                if (games != null) Text("$games ${if (games == 1) "game" else "games"}", style = TextStyle(fontSize = (nameSize.value * 0.6f).sp),
                    color = Color.White.copy(alpha = 0.75f), maxLines = 1)
            }
        }
        return
    }
    val tint = system.tint
    val top = lerp(tint, Color.White, 0.35f)
    val bottom = lerp(tint, Color.Black, 0.25f)
    Box(modifier.background(Brush.linearGradient(listOf(top, tint, bottom), start = Offset.Zero, end = Offset(600f, 900f)))) {
        // soft light from the top-left and a dark floor, so the outline reads on every colour
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), Offset(size.width * 0.2f, 0f), size.maxDimension * 0.8f),
                size.maxDimension * 0.8f, Offset(size.width * 0.2f, 0f))
            drawRect(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.45f)))
        }
        // the hardware outline, in the upper part of the card
        Canvas(Modifier.fillMaxWidth().fillMaxHeight(if (showName) 0.74f else 1f).padding(horizontal = 10.dp, vertical = 8.dp).align(Alignment.TopCenter)) {
            val side = minOf(size.width, size.height * 1.25f)
            val box = Size(side, side * 0.8f)
            val o = Offset((size.width - box.width) / 2, (size.height - box.height) / 2)
            // soft shadow under the hardware, then the hardware itself
            drawOval(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent)), Offset(o.x + box.width * 0.1f, o.y + box.height * 0.82f), Size(box.width * 0.8f, box.height * 0.22f))
            ConsoleShape.of(system.id).draw(this, o, box, lerp(Color.White, tint, 0.08f))
        }
        if (showName) Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(system.maker.uppercase(), style = TextStyle(fontSize = (nameSize.value * 0.55f).sp, letterSpacing = 0.14.em, fontWeight = FontWeight.SemiBold),
                color = Color.White.copy(alpha = 0.7f), maxLines = 1)
            Text(system.name, style = CardTitle.copy(fontSize = nameSize, lineHeight = nameSize * 1.05f), color = Color.White, maxLines = 2)
            if (games != null) Text("$games ${if (games == 1) "game" else "games"}", style = TextStyle(fontSize = (nameSize.value * 0.6f).sp),
                color = Color.White.copy(alpha = 0.65f), maxLines = 1)
        }
    }
}

/** Hardware shapes. Each draws inside a box 1.25 : 1 (x and y given as fractions of it). */
enum class ConsoleShape {
    TALL_HANDHELD, WIDE_HANDHELD, PSP, VITA, CLAMSHELL, HYBRID, CUBE, SLAB, TABLET, CART_BOX, SNES, N64, LONG_LOW,
    DISC_TOP, ROUND_SQUARE, SLIM_STACK, CURVED, SLANT, BIG_BOX, RING_BOX, ARCADE, PHONE, FOLDER, COMPUTER, WOOD_BOX, CARD_CONSOLE;

    fun draw(d: DrawScope, o: Offset, box: Size, ink: Color) = with(d) {
        val W = box.width; val H = box.height
        val sw = W * 0.018f
        val line = Stroke(width = sw * 0.7f, cap = StrokeCap.Round)
        // Solid, toy-like hardware (iiSU-style icons) instead of thin outlines: a light body, dark glass, dark buttons
        val fill = ink
        val edge = Color.Black.copy(alpha = 0.22f)
        val dark = Color(0xFF15171D)
        fun p(x: Float, y: Float) = Offset(o.x + x * W, o.y + y * H)
        fun rr(x: Float, y: Float, w: Float, h: Float, r: Float, filled: Boolean = true, a: Float = 1f) {
            if (filled) drawRoundRect(fill, p(x, y), Size(w * W, h * H), CornerRadius(r * W))
            drawRoundRect(edge.copy(alpha = edge.alpha * a), p(x, y), Size(w * W, h * H), CornerRadius(r * W), style = line)
        }
        fun screen(x: Float, y: Float, w: Float, h: Float, r: Float = 0.012f) {
            drawRoundRect(dark, p(x, y), Size(w * W, h * H), CornerRadius(r * W))
            drawRoundRect(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.18f), Color.Transparent), p(x, y), p(x + w * 0.6f, y + h)), p(x, y), Size(w * W, h * H), CornerRadius(r * W))
        }
        fun circle(x: Float, y: Float, r: Float, filled: Boolean = false) {
            if (filled) drawCircle(dark.copy(alpha = 0.85f), r * W, p(x, y)) else drawCircle(edge, r * W, p(x, y), style = line)
        }
        fun dpad(x: Float, y: Float, s: Float) {
            val a = s * W; val b = a / 3f; val c = p(x, y)
            val path = Path().apply {
                moveTo(c.x - b / 2, c.y - a / 2); lineTo(c.x + b / 2, c.y - a / 2); lineTo(c.x + b / 2, c.y - b / 2); lineTo(c.x + a / 2, c.y - b / 2)
                lineTo(c.x + a / 2, c.y + b / 2); lineTo(c.x + b / 2, c.y + b / 2); lineTo(c.x + b / 2, c.y + a / 2); lineTo(c.x - b / 2, c.y + a / 2)
                lineTo(c.x - b / 2, c.y + b / 2); lineTo(c.x - a / 2, c.y + b / 2); lineTo(c.x - a / 2, c.y - b / 2); lineTo(c.x - b / 2, c.y - b / 2); close()
            }
            drawPath(path, dark.copy(alpha = 0.85f))
        }
        fun faceButtons(x: Float, y: Float, s: Float, four: Boolean = true) {
            if (four) { circle(x, y - s, s * 0.45f, true); circle(x, y + s, s * 0.45f, true); circle(x - s, y, s * 0.45f, true); circle(x + s, y, s * 0.45f, true) }
            else { circle(x - s * 0.6f, y + s * 0.35f, s * 0.55f, true); circle(x + s * 0.6f, y - s * 0.35f, s * 0.55f, true) }
        }
        fun ln(x1: Float, y1: Float, x2: Float, y2: Float, a: Float = 1f) = drawLine(edge.copy(alpha = 0.35f * a), p(x1, y1), p(x2, y2), sw, StrokeCap.Round)

        when (this@ConsoleShape) {
            TALL_HANDHELD -> {
                rr(0.33f, 0.04f, 0.34f, 0.92f, 0.04f)
                screen(0.38f, 0.11f, 0.24f, 0.30f)
                dpad(0.42f, 0.60f, 0.075f); faceButtons(0.585f, 0.59f, 0.03f, four = false)
                for (i in 0..2) ln(0.53f + i * 0.03f, 0.88f, 0.57f + i * 0.03f, 0.80f, 0.6f)
            }
            WIDE_HANDHELD -> {
                rr(0.08f, 0.24f, 0.84f, 0.52f, 0.14f)
                screen(0.31f, 0.32f, 0.38f, 0.36f)
                dpad(0.19f, 0.5f, 0.075f); faceButtons(0.81f, 0.5f, 0.03f, four = false)
                ln(0.12f, 0.26f, 0.2f, 0.26f, 0.5f); ln(0.8f, 0.26f, 0.88f, 0.26f, 0.5f)
            }
            PSP -> {
                rr(0.04f, 0.3f, 0.92f, 0.4f, 0.2f)
                screen(0.25f, 0.35f, 0.5f, 0.3f)
                dpad(0.14f, 0.45f, 0.06f); circle(0.14f, 0.6f, 0.022f)
                faceButtons(0.86f, 0.49f, 0.028f)
            }
            VITA -> {
                rr(0.04f, 0.3f, 0.92f, 0.4f, 0.2f)
                screen(0.24f, 0.34f, 0.52f, 0.32f, 0.02f)
                dpad(0.13f, 0.44f, 0.055f); circle(0.16f, 0.6f, 0.026f)
                faceButtons(0.87f, 0.44f, 0.024f); circle(0.84f, 0.6f, 0.026f)
            }
            CLAMSHELL -> {
                rr(0.27f, 0.04f, 0.46f, 0.42f, 0.04f); screen(0.34f, 0.09f, 0.32f, 0.32f)
                ln(0.29f, 0.49f, 0.71f, 0.49f, 0.6f)
                rr(0.27f, 0.52f, 0.46f, 0.44f, 0.04f); screen(0.38f, 0.57f, 0.24f, 0.28f)
                dpad(0.32f, 0.66f, 0.05f); faceButtons(0.68f, 0.66f, 0.02f)
            }
            HYBRID -> {
                drawRoundRect(Color(0xFFE6454B).copy(alpha = 0.85f), p(0.12f, 0.24f), Size(0.13f * W, 0.52f * H), CornerRadius(0.06f * W))
                drawRoundRect(Color(0xFF29B2E8).copy(alpha = 0.85f), p(0.75f, 0.24f), Size(0.13f * W, 0.52f * H), CornerRadius(0.06f * W))
                rr(0.25f, 0.24f, 0.5f, 0.52f, 0.015f); screen(0.28f, 0.28f, 0.44f, 0.44f)
                circle(0.185f, 0.37f, 0.026f, true); circle(0.815f, 0.6f, 0.026f, true)
                faceButtons(0.815f, 0.38f, 0.02f); dpad(0.185f, 0.6f, 0.05f)
            }
            CUBE -> {
                val top = Path().apply { moveTo(p(0.5f, 0.12f).x, p(0.5f, 0.12f).y); lineTo(p(0.8f, 0.27f).x, p(0.8f, 0.27f).y); lineTo(p(0.5f, 0.42f).x, p(0.5f, 0.42f).y); lineTo(p(0.2f, 0.27f).x, p(0.2f, 0.27f).y); close() }
                drawPath(top, lerp(ink, Color.White, 0.5f)); drawPath(top, edge, style = line)
                val left = Path().apply { moveTo(p(0.2f, 0.27f).x, p(0.2f, 0.27f).y); lineTo(p(0.5f, 0.42f).x, p(0.5f, 0.42f).y); lineTo(p(0.5f, 0.88f).x, p(0.5f, 0.88f).y); lineTo(p(0.2f, 0.73f).x, p(0.2f, 0.73f).y); close() }
                val right = Path().apply { moveTo(p(0.8f, 0.27f).x, p(0.8f, 0.27f).y); lineTo(p(0.5f, 0.42f).x, p(0.5f, 0.42f).y); lineTo(p(0.5f, 0.88f).x, p(0.5f, 0.88f).y); lineTo(p(0.8f, 0.73f).x, p(0.8f, 0.73f).y); close() }
                drawPath(left, fill); drawPath(right, lerp(ink, Color.Black, 0.2f)); drawPath(left, edge, style = line); drawPath(right, edge, style = line)
                drawOval(edge, p(0.38f, 0.21f), Size(0.24f * W, 0.12f * H), style = line)
                ln(0.27f, 0.62f, 0.27f, 0.68f); ln(0.33f, 0.65f, 0.33f, 0.71f)
            }
            SLAB -> {
                rr(0.36f, 0.06f, 0.15f, 0.88f, 0.025f); ln(0.385f, 0.14f, 0.385f, 0.62f, 0.7f)
                circle(0.435f, 0.85f, 0.012f, true)
                rr(0.6f, 0.28f, 0.07f, 0.56f, 0.03f); circle(0.635f, 0.38f, 0.016f, true); circle(0.635f, 0.6f, 0.01f, true)
            }
            TABLET -> {
                rr(0.06f, 0.22f, 0.88f, 0.56f, 0.12f); screen(0.28f, 0.28f, 0.44f, 0.44f)
                circle(0.16f, 0.35f, 0.03f); circle(0.84f, 0.35f, 0.03f); dpad(0.16f, 0.58f, 0.06f); faceButtons(0.84f, 0.58f, 0.025f)
            }
            CART_BOX -> {
                rr(0.12f, 0.34f, 0.76f, 0.4f, 0.02f)
                rr(0.24f, 0.4f, 0.52f, 0.14f, 0.01f)
                ln(0.12f, 0.6f, 0.88f, 0.6f, 0.5f)
                rr(0.18f, 0.64f, 0.1f, 0.05f, 0.005f); rr(0.31f, 0.64f, 0.1f, 0.05f, 0.005f)
                circle(0.62f, 0.67f, 0.022f); circle(0.72f, 0.67f, 0.022f)
            }
            SNES -> {
                rr(0.12f, 0.3f, 0.76f, 0.44f, 0.1f)
                rr(0.32f, 0.3f, 0.36f, 0.12f, 0.03f)
                rr(0.2f, 0.5f, 0.08f, 0.06f, 0.01f); rr(0.72f, 0.5f, 0.08f, 0.06f, 0.01f)
                for (i in 0..3) ln(0.36f + i * 0.09f, 0.6f, 0.4f + i * 0.09f, 0.6f, 0.5f)
            }
            N64 -> {
                val body = Path().apply {
                    moveTo(p(0.08f, 0.74f).x, p(0.08f, 0.74f).y); lineTo(p(0.12f, 0.46f).x, p(0.12f, 0.46f).y)
                    lineTo(p(0.32f, 0.44f).x, p(0.32f, 0.44f).y); cubicTo(p(0.36f, 0.28f).x, p(0.36f, 0.28f).y, p(0.64f, 0.28f).x, p(0.64f, 0.28f).y, p(0.68f, 0.44f).x, p(0.68f, 0.44f).y)
                    lineTo(p(0.88f, 0.46f).x, p(0.88f, 0.46f).y); lineTo(p(0.92f, 0.74f).x, p(0.92f, 0.74f).y); close()
                }
                drawPath(body, fill); drawPath(body, edge, style = line)
                rr(0.4f, 0.33f, 0.2f, 0.06f, 0.01f)
                for (i in 0..3) circle(0.26f + i * 0.16f, 0.66f, 0.02f)
            }
            LONG_LOW -> {
                rr(0.06f, 0.4f, 0.88f, 0.26f, 0.04f)
                circle(0.5f, 0.5f, 0.12f); drawCircle(fill, 0.12f * W, p(0.5f, 0.5f))
                ln(0.42f, 0.5f, 0.58f, 0.5f)
                ln(0.12f, 0.6f, 0.26f, 0.6f, 0.6f); circle(0.84f, 0.58f, 0.015f, true)
            }
            DISC_TOP -> {
                rr(0.14f, 0.26f, 0.72f, 0.5f, 0.03f)
                circle(0.42f, 0.51f, 0.16f); circle(0.42f, 0.51f, 0.03f)
                circle(0.72f, 0.38f, 0.025f); circle(0.72f, 0.5f, 0.025f)
                ln(0.2f, 0.7f, 0.3f, 0.7f, 0.6f); ln(0.62f, 0.7f, 0.8f, 0.7f, 0.6f)
            }
            ROUND_SQUARE -> {
                rr(0.24f, 0.16f, 0.52f, 0.66f, 0.07f)
                circle(0.5f, 0.42f, 0.17f); circle(0.5f, 0.42f, 0.035f)
                for (i in 0..3) rr(0.29f + i * 0.115f, 0.7f, 0.07f, 0.06f, 0.01f)
            }
            SLIM_STACK -> {
                rr(0.1f, 0.34f, 0.8f, 0.14f, 0.015f); rr(0.1f, 0.52f, 0.8f, 0.14f, 0.015f)
                for (i in 0..6) ln(0.66f + i * 0.03f, 0.38f, 0.66f + i * 0.03f, 0.44f, 0.5f)
                ln(0.16f, 0.41f, 0.46f, 0.41f, 0.6f); circle(0.84f, 0.59f, 0.012f, true)
            }
            CURVED -> {
                val body = Path().apply {
                    moveTo(p(0.08f, 0.72f).x, p(0.08f, 0.72f).y); lineTo(p(0.08f, 0.5f).x, p(0.08f, 0.5f).y)
                    cubicTo(p(0.2f, 0.26f).x, p(0.2f, 0.26f).y, p(0.8f, 0.26f).x, p(0.8f, 0.26f).y, p(0.92f, 0.5f).x, p(0.92f, 0.5f).y)
                    lineTo(p(0.92f, 0.72f).x, p(0.92f, 0.72f).y); close()
                }
                drawPath(body, fill); drawPath(body, edge, style = line)
                ln(0.2f, 0.58f, 0.62f, 0.58f, 0.7f); circle(0.8f, 0.62f, 0.014f, true)
            }
            SLANT -> {
                fun slab(y: Float, h: Float) {
                    val s = Path().apply { moveTo(p(0.12f, y + h).x, p(0.12f, y + h).y); lineTo(p(0.18f, y).x, p(0.18f, y).y); lineTo(p(0.9f, y).x, p(0.9f, y).y); lineTo(p(0.84f, y + h).x, p(0.84f, y + h).y); close() }
                    drawPath(s, fill); drawPath(s, edge, style = line)
                }
                slab(0.32f, 0.16f); slab(0.52f, 0.16f)
                ln(0.5f, 0.32f, 0.47f, 0.48f, 0.7f)
            }
            BIG_BOX -> {
                rr(0.1f, 0.28f, 0.8f, 0.46f, 0.05f)
                circle(0.5f, 0.38f, 0.07f); drawCircle(dark.copy(alpha = 0.5f), 0.04f * W, p(0.5f, 0.38f))
                ln(0.22f, 0.6f, 0.78f, 0.6f, 0.7f); circle(0.18f, 0.66f, 0.014f, true)
            }
            RING_BOX -> {
                rr(0.08f, 0.3f, 0.84f, 0.42f, 0.05f)
                ln(0.18f, 0.44f, 0.6f, 0.44f, 0.7f)
                circle(0.77f, 0.51f, 0.075f); circle(0.77f, 0.51f, 0.04f)
                for (i in 0..5) ln(0.16f + i * 0.06f, 0.6f, 0.19f + i * 0.06f, 0.66f, 0.45f)
            }
            ARCADE -> {
                rr(0.3f, 0.04f, 0.4f, 0.12f, 0.01f)
                rr(0.3f, 0.16f, 0.4f, 0.8f, 0.005f)
                screen(0.35f, 0.22f, 0.3f, 0.28f)
                rr(0.27f, 0.56f, 0.46f, 0.1f, 0.01f)
                circle(0.37f, 0.6f, 0.018f, true); ln(0.37f, 0.6f, 0.37f, 0.54f)
                for (i in 0..2) circle(0.5f + i * 0.06f, 0.61f, 0.014f, true)
            }
            PHONE -> {
                rr(0.36f, 0.06f, 0.28f, 0.88f, 0.05f); screen(0.385f, 0.13f, 0.23f, 0.7f)
                ln(0.46f, 0.9f, 0.54f, 0.9f, 0.7f)
            }
            FOLDER -> {
                val f = Path().apply {
                    moveTo(p(0.16f, 0.26f).x, p(0.16f, 0.26f).y); lineTo(p(0.4f, 0.26f).x, p(0.4f, 0.26f).y); lineTo(p(0.46f, 0.34f).x, p(0.46f, 0.34f).y)
                    lineTo(p(0.84f, 0.34f).x, p(0.84f, 0.34f).y); lineTo(p(0.84f, 0.78f).x, p(0.84f, 0.78f).y); lineTo(p(0.16f, 0.78f).x, p(0.16f, 0.78f).y); close()
                }
                drawPath(f, fill); drawPath(f, edge, style = line)
                dpad(0.4f, 0.57f, 0.08f); faceButtons(0.62f, 0.57f, 0.03f, four = false)
            }
            COMPUTER -> {
                rr(0.24f, 0.08f, 0.52f, 0.5f, 0.03f); screen(0.29f, 0.13f, 0.42f, 0.38f, 0.02f)
                ln(0.46f, 0.58f, 0.44f, 0.66f); ln(0.54f, 0.58f, 0.56f, 0.66f)
                rr(0.14f, 0.7f, 0.72f, 0.16f, 0.015f)
                for (r in 0..1) for (i in 0..8) drawRect(dark.copy(alpha = 0.5f), p(0.18f + i * 0.072f, 0.73f + r * 0.06f), Size(0.05f * W, 0.03f * H))
            }
            WOOD_BOX -> {
                rr(0.1f, 0.38f, 0.8f, 0.3f, 0.02f)
                for (i in 0..5) ln(0.14f + i * 0.04f, 0.5f, 0.14f + i * 0.04f, 0.64f, 0.45f)
                rr(0.4f, 0.32f, 0.2f, 0.1f, 0.01f)
                for (i in 0..3) rr(0.64f + i * 0.055f, 0.5f, 0.03f, 0.1f, 0.005f)
            }
            CARD_CONSOLE -> {
                rr(0.28f, 0.28f, 0.44f, 0.44f, 0.03f)
                rr(0.33f, 0.28f, 0.34f, 0.08f, 0.01f)
                ln(0.34f, 0.5f, 0.66f, 0.5f, 0.5f); circle(0.62f, 0.62f, 0.014f, true)
            }
        }
    }

    companion object {
        fun of(id: String): ConsoleShape = when (id) {
            "gb", "gbc" -> TALL_HANDHELD
            "gba", "gg", "lynx", "ngp", "ws" -> WIDE_HANDHELD
            "psp" -> PSP
            "psvita" -> VITA
            "nds", "3ds" -> CLAMSHELL
            "switch" -> HYBRID
            "gc" -> CUBE
            "wii" -> SLAB
            "wiiu" -> TABLET
            "nes" -> CART_BOX
            "snes" -> SNES
            "n64" -> N64
            "genesis", "segacd", "32x", "sms" -> LONG_LOW
            "psx", "saturn" -> DISC_TOP
            "dreamcast" -> ROUND_SQUARE
            "ps2" -> SLIM_STACK
            "ps3" -> CURVED
            "ps4" -> SLANT
            "xbox" -> BIG_BOX
            "xbox360" -> RING_BOX
            "arcade" -> ARCADE
            "android" -> PHONE
            "remote" -> SLANT
            "windows", "steam" -> COMPUTER
            "ports" -> FOLDER
            "dos" -> COMPUTER
            "atari2600", "atari5200", "atari7800", "intellivision", "colecovision" -> WOOD_BOX
            "pokemini", "gameandwatch" -> TALL_HANDHELD
            "amiga", "c64", "atarist", "msx", "zxspectrum", "scummvm" -> COMPUTER
            "3do", "neogeocd", "jaguar" -> DISC_TOP
            "neogeo", "sg1000" -> LONG_LOW
            "virtualboy", "vectrex" -> CARD_CONSOLE
            "pce" -> CARD_CONSOLE
            else -> WIDE_HANDHELD
        }
    }
}


/** The system art that ships inside ECLIPSE (original drawings, no logos). */
object BundledSystemArt {
    private val ids = setOf("nes","snes","n64","gc","wii","wiiu","gb","gbc","gba","nds","3ds","switch","psx","ps2","ps3","ps4","ps5","psp","psvita",
        "xbox","xbox360","genesis","sms","gg","segacd","32x","saturn","dreamcast","arcade","pce","atari2600","lynx","ngp","ws","ports","dos","android","windows","steam","remote",
        "amiga","c64","3do","virtualboy","pokemini","gameandwatch","neogeo","neogeocd","sg1000","atari5200","atari7800","jaguar","atarist","colecovision","intellivision","vectrex","msx","zxspectrum","scummvm")
    fun has(id: String) = id in ids
    fun uri(id: String, wide: Boolean) = "file:///android_asset/sysart/$id${if (wide) "_wide" else ""}.webp"
}
