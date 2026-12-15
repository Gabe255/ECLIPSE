package com.eclipse.launcher.core.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/**
 * The one focus treatment used everywhere: the focused item lifts, gains an accent ring and glow.
 * Works the same for controller focus and touch (touch just clicks).
 */
@Composable
fun FocusCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    focusScale: Float = 1.06f,
    background: Color = Eclipse.colors.surface,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
    content: @Composable BoxScope.(focused: Boolean) -> Unit,
) {
    val c = Eclipse.colors
    val m = Eclipse.motion
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) focusScale else 1f, tween(m.ms(160)), label = "scale")
    val ring by animateColorAsState(if (focused) c.accent else c.stroke, tween(m.ms(160)), label = "ring")
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .drawBehind {
                if (focused) drawRoundGlow(c.accent.copy(alpha = 0.35f))
            }
            .clip(shape)
            .background(if (focused) c.surfaceHigh else background)
            .border(if (focused) 2.dp else 1.dp, ring, shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .focusable(interactionSource = interaction),
    ) { content(focused) }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRoundGlow(color: Color) {
    drawCircle(
        brush = Brush.radialGradient(listOf(color, Color.Transparent), center = center, radius = size.maxDimension * 0.75f),
        radius = size.maxDimension * 0.75f,
    )
}

/** Pill button used in headers, dialogs and settings. */
@Composable
fun EclipseButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = false) {
    val c = Eclipse.colors
    FocusCard(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        focusScale = 1.04f,
        background = if (primary) c.accent else c.surface,
    ) { focused ->
        Text(
            text.uppercase(),
            style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
            color = if (primary) c.onAccent else if (focused) c.text else c.textDim,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 22.dp, vertical = 12.dp),
        )
    }
}

/**
 * Deep-space background: two soft nebula glows and a fixed star field. Drawn once (no per-frame
 * animation) so it costs nothing while browsing; battery matters on handhelds.
 */
@Composable
fun CosmicBackground(modifier: Modifier = Modifier, tint: Color? = null, content: @Composable BoxScope.() -> Unit = {}) {
    val c = Eclipse.colors
    val stars = remember { List(140) { Triple(Random(it * 31).nextFloat(), Random(it * 77 + 5).nextFloat(), Random(it * 13 + 3).nextFloat()) } }
    Box(modifier.fillMaxSize().background(c.space)) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(c.void, c.space)))
            drawCircle(
                Brush.radialGradient(listOf((tint ?: c.nebulaA).copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(size.width * 0.78f, size.height * 0.18f), radius = size.maxDimension * 0.55f),
                radius = size.maxDimension * 0.55f, center = Offset(size.width * 0.78f, size.height * 0.18f),
            )
            drawCircle(
                Brush.radialGradient(listOf(c.nebulaB.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(size.width * 0.12f, size.height * 0.92f), radius = size.maxDimension * 0.5f),
                radius = size.maxDimension * 0.5f, center = Offset(size.width * 0.12f, size.height * 0.92f),
            )
            if (c.isDark) for ((x, y, s) in stars) {
                drawCircle(c.star.copy(alpha = 0.15f + s * 0.55f), radius = 0.6f + s * 1.4f, center = Offset(x * size.width, y * size.height))
            }
        }
        content()
    }
}

/** Small uppercase label above titles. */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = Eclipse.colors.accent) {
    Text(text.uppercase(), style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = color, modifier = modifier)
}

/** Button-hint chip shown in footers ("Ⓐ Open  Ⓑ Back"). */
@Composable
fun HintChip(button: String, label: String, modifier: Modifier = Modifier) {
    if (!LocalShowHints.current) return
    val c = Eclipse.colors
    androidx.compose.foundation.layout.Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.clip(RoundedCornerShape(50)).background(c.surfaceHigh).border(1.dp, c.stroke, RoundedCornerShape(50))
                .padding(horizontal = 8.dp, vertical = 2.dp),
        ) { Text(button, style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = c.text) }
        Text("  $label", style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = c.textDim)
    }
}


/**
 * How lists scroll when focus moves: the selected item glides (a soft spring) and stays inside the middle
 * band of the row instead of hugging the edge, the way console menus move.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Suppress("DEPRECATION")
val GlideIntoView = object : androidx.compose.foundation.gestures.BringIntoViewSpec {
    override val scrollAnimationSpec: androidx.compose.animation.core.AnimationSpec<Float> =
        androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 420f)
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val lead = containerSize * 0.18f
        val trail = containerSize * 0.82f
        if (size > trail - lead) return offset - lead
        return when {
            offset < lead -> offset - lead
            offset + size > trail -> offset + size - trail
            else -> 0f
        }
    }
}
