package com.eclipse.launcher.core.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import com.eclipse.launcher.core.library.GameSystem

/**
 * ECLIPSE's own artwork for a system: a planet in the system's colour with an orbit ring and the
 * system's short name. Original art, so no manufacturer logos are needed. Users can replace it with
 * their own image later (system artwork customisation).
 */
@Composable
fun SystemPlanet(system: GameSystem, modifier: Modifier = Modifier, labelSize: TextUnit = TextUnit.Unspecified, showLabel: Boolean = true) {
    val c = Eclipse.colors
    val tint = system.tint
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.30f
            val ctr = Offset(size.width * 0.5f, size.height * 0.46f)
            drawCircle(Brush.radialGradient(listOf(tint.copy(alpha = 0.45f), Color.Transparent), ctr, r * 2.4f), r * 2.4f, ctr)
            drawCircle(
                Brush.linearGradient(listOf(lerp(tint, Color.White, 0.35f), tint, lerp(tint, Color.Black, 0.55f)),
                    start = Offset(ctr.x - r, ctr.y - r), end = Offset(ctr.x + r, ctr.y + r)),
                r, ctr,
            )
            // the eclipse: a dark disc sliding over the planet's lower-right
            drawCircle(lerp(c.void, tint, 0.08f).copy(alpha = 0.55f), r * 0.92f, Offset(ctr.x + r * 0.42f, ctr.y + r * 0.30f))
            drawOval(
                color = lerp(tint, Color.White, 0.5f).copy(alpha = 0.8f),
                topLeft = Offset(ctr.x - r * 1.75f, ctr.y - r * 0.38f),
                size = androidx.compose.ui.geometry.Size(r * 3.5f, r * 0.76f),
                style = Stroke(width = r * 0.06f),
            )
        }
        if (showLabel) Text(
            system.short,
            style = TextStyle(fontWeight = FontWeight.Bold, letterSpacing = 0.12.em, fontSize = labelSize),
            color = Color.White,
            modifier = Modifier.align(Alignment.Center),
        )
    }
}
