package com.eclipse.launcher.core.display

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable

/**
 * Cocoon-style screen swap: the two screens' contents slide past each other. On the top screen the new content rises
 * in from below (it comes up from the bottom screen); on the bottom screen it drops in from above.
 */
@Composable
fun SwapSlide(swapped: Boolean, topScreen: Boolean, content: @Composable (Boolean) -> Unit) {
    AnimatedContent(swapped, transitionSpec = {
        val dir = if (topScreen) 1 else -1
        (slideInVertically(tween(240)) { h -> dir * h } + fadeIn(tween(180))) togetherWith
            (slideOutVertically(tween(240)) { h -> -dir * h } + fadeOut(tween(180)))
    }, label = "swap") { content(it) }
}
