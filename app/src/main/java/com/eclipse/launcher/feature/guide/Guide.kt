package com.eclipse.launcher.feature.guide

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.eclipse.launcher.core.design.Eclipse
import kotlinx.coroutines.delay

/** Tips for each screen, in plain words. Keyed by the start of the screen's route. */
private fun tipFor(route: String, twoScreens: Boolean): String? = when {
    route == "home" && twoScreens -> "Use the bottom screen: A opens, B goes back, Y shows details, X swaps the screens. Down reaches your dock."
    route == "home" -> "Left and right pick a system, A opens it. Y for options, Start for settings, down for your dock."
    route.startsWith("system/") -> "A plays. Y opens the game menu (artwork, emulator, hide). RB favorites, LB filters, Select sorts."
    route.startsWith("game/") -> "A plays. The Artwork button changes the cover, background and logo."
    route.startsWith("art/") -> "LB switches cover, background and logo. Pick a picture, or use one from your device."
    route == "settings" -> "Up and down pick a section, right goes into it. Left and right change a value."
    route == "pinapps" -> "A pins an app to your dock. Press B when you're done."
    route == "pods" -> "Orbit holds little apps: Journal, Gallery, Spin and Trophies. LB switches between them."
    route == "search" -> "Type a name. Results update as you type."
    route == "entertainment" -> "LB switches between Watch, Live, Music and Your media. A opens an app."
    else -> null
}

/**
 * ECLIPSE's guide: a small eclipse with eyes that pops up in the corner with a tip the first time you open each screen,
 * then gets out of the way. Tap it to hide it; turn it off in Settings → Appearance → Guide.
 */
@Composable
fun GuideOverlay(route: String?, twoScreens: Boolean, enabled: Boolean, modifier: Modifier = Modifier) {
    val seen = remember { mutableSetOf<String>() }
    var tip by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(route, enabled) {
        tip = null
        val key = route?.substringBefore('/') ?: return@LaunchedEffect
        if (!enabled || key in seen) return@LaunchedEffect
        val t = tipFor(route, twoScreens) ?: return@LaunchedEffect
        seen += key
        delay(700); tip = t; delay(7000); tip = null
    }
    AnimatedVisibility(tip != null, modifier, enter = slideInHorizontally(tween(350)) { it / 2 } + fadeIn(), exit = slideOutHorizontally(tween(300)) { it / 2 } + fadeOut()) {
        val c = Eclipse.colors
        Row(Modifier.padding(16.dp).clickable { tip = null }, verticalAlignment = Alignment.Bottom) {
            Box(Modifier.widthIn(max = 340.dp).background(c.surface.copy(alpha = 0.96f), RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)).padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(tip ?: "", style = MaterialTheme.typography.bodyMedium, color = c.text)
            }
            Mascot(Modifier.padding(start = 8.dp).size(58.dp))
        }
    }
}

/** The mascot: a dark moon with a glowing eclipse rim and two blinking eyes, bobbing gently. */
@Composable
fun Mascot(modifier: Modifier = Modifier) {
    val accent = Eclipse.colors.accent
    val t = rememberInfiniteTransition(label = "mascot")
    val bob by t.animateFloat(-3f, 3f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    val blink by t.animateFloat(1f, 1f, infiniteRepeatable(keyframes { durationMillis = 4200; 1f at 3900; 0.1f at 4000; 1f at 4150 }), label = "blink")
    Canvas(modifier.offset(y = bob.dp)) {
        val r = size.minDimension / 2
        val ctr = Offset(size.width / 2, size.height / 2)
        drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.55f), Color.Transparent), ctr, r * 1.05f), r * 1.05f, ctr)
        drawCircle(Color(0xFFFFE7B0), r * 0.86f, ctr + Offset(-r * 0.06f, -r * 0.05f))
        drawCircle(Color(0xFF14121C), r * 0.84f, ctr + Offset(r * 0.04f, r * 0.02f))
        val eyeW = r * 0.2f; val eyeH = r * 0.3f * blink
        for (dx in listOf(-0.3f, 0.32f)) drawOval(Color.White, Offset(ctr.x + dx * r - eyeW / 2, ctr.y - r * 0.12f - eyeH / 2), Size(eyeW, eyeH))
        drawCircle(accent.copy(alpha = 0.5f), r * 0.08f, ctr + Offset(-r * 0.5f, r * 0.22f))
        drawCircle(accent.copy(alpha = 0.5f), r * 0.08f, ctr + Offset(r * 0.55f, r * 0.22f))
    }
}
