package com.eclipse.launcher.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** One choice in an [OptionsMenu]. */
class MenuOption(val label: String, val onClick: () -> Unit)

/**
 * The menu X (or holding A) opens for whatever is focused: a panel on the right, first choice focused,
 * B closes it. Same look on every screen.
 */
@Composable
fun OptionsMenu(title: String, options: List<MenuOption>, onClose: () -> Unit) {
    val c = Eclipse.colors
    val first = remember { FocusRequester() }
    androidx.activity.compose.BackHandler(onBack = onClose)
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.CenterEnd) {
        Column(Modifier.padding(28.dp).widthIn(min = 320.dp, max = 360.dp).clip(RoundedCornerShape(18.dp)).background(c.surface).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            options.forEachIndexed { i, o ->
                Tile({ o.onClick() }, (if (i == 0) Modifier.focusRequester(first) else Modifier).fillMaxWidth().height(46.dp), radius = 12.dp, gap = 2.dp, lift = 1f) { f ->
                    Box(Modifier.fillMaxSize().background(if (f) c.accentSoft else c.surfaceHigh), contentAlignment = Alignment.CenterStart) {
                        Text(o.label, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }
}
