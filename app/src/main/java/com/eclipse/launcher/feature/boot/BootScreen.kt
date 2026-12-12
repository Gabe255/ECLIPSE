package com.eclipse.launcher.feature.boot

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.unit.dp
import com.eclipse.launcher.core.design.CosmicBackground
import com.eclipse.launcher.core.design.Eclipse
import kotlinx.coroutines.launch

/**
 * The power-on sequence: a dark moon slides across a bright disc until only the corona ring remains,
 * then the wordmark fades in. About 2.2 s; any button or tap skips it, and it can be turned off.
 */
@Composable
fun BootScreen(onDone: () -> Unit) {
    val c = Eclipse.colors
    val slide = remember { Animatable(0f) }
    val word = remember { Animatable(0f) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focus.requestFocus() }
        launch { slide.animateTo(1f, tween(1400, easing = FastOutSlowInEasing)) }
        kotlinx.coroutines.delay(900)
        word.animateTo(1f, tween(700))
        kotlinx.coroutines.delay(600)
        onDone()
    }
    CosmicBackground(
        Modifier
            .focusRequester(focus)
            .onKeyEvent { onDone(); true }
            .focusable()
            .clickable(remember { MutableInteractionSource() }, null) { onDone() },
    ) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(180.dp)) {
                val r = size.minDimension * 0.30f
                val ctr = center
                val glow = 0.4f + 0.6f * slide.value
                drawCircle(Brush.radialGradient(listOf(c.accent.copy(alpha = 0.55f * glow), Color.Transparent), ctr, r * 2.6f), r * 2.6f, ctr)
                drawCircle(Color(0xFFF2EEFF), r, ctr)
                val moonX = ctr.x + r * 2.2f * (1f - slide.value)
                drawCircle(c.void, r * 0.97f, Offset(moonX, ctr.y))
            }
            Spacer(Modifier.height(18.dp))
            Text("ECLIPSE", style = MaterialTheme.typography.displayLarge, color = c.text, modifier = Modifier.alpha(word.value))
            Text("YOUR GAMING UNIVERSE", style = MaterialTheme.typography.labelMedium, color = c.textDim, modifier = Modifier.alpha(word.value).padding(top = 6.dp))
        }
        Box(Modifier.align(Alignment.BottomCenter).padding(24.dp)) {
            Text("Press any button to skip", style = MaterialTheme.typography.labelMedium, color = c.textFaint)
        }
    }
}
