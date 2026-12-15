package com.eclipse.launcher.feature.home

import com.eclipse.launcher.core.design.grab
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.eclipse.launcher.core.apps.AppEntry
import com.eclipse.launcher.core.design.AppIcon
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.HintBar
import com.eclipse.launcher.core.design.Tile

/** Pick which apps sit in the dock. A (or tap) pins or unpins; pinned apps show a check and their place in the dock. */
@Composable
fun PinAppsScreen(apps: List<AppEntry>, pinned: List<String>, onToggle: (String) -> Unit, onBack: () -> Unit) {
    val c = Eclipse.colors
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(c.space)) {
        Column(Modifier.padding(start = 40.dp, end = 40.dp, top = 24.dp, bottom = 8.dp)) {
            Text("DOCK", style = MaterialTheme.typography.labelMedium, color = c.textDim)
            Text("Pick apps for your dock", style = MaterialTheme.typography.headlineMedium, color = c.text)
            Text(if (pinned.isEmpty()) "Nothing pinned yet." else "${pinned.size} pinned. They show in the dock in the order you pin them.",
                style = MaterialTheme.typography.bodyMedium, color = c.textDim)
        }
        val first = remember { FocusRequester() }
        LaunchedEffect(apps.isNotEmpty()) { if (apps.isNotEmpty()) first.grab() }
        LazyVerticalGrid(GridCells.Adaptive(118.dp), Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 34.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(apps, key = { _, a -> a.packageName }) { i, a ->
                val place = pinned.indexOf(a.packageName)
                Tile({ onToggle(a.packageName) }, Modifier.aspectRatio(0.95f).let { if (i == 0) it.focusRequester(first) else it }, radius = 14.dp,
                    ring = if (place >= 0) c.accent else null) {
                    Box(Modifier.fillMaxSize().background(if (place >= 0) c.accentSoft else c.text.copy(alpha = 0.05f))) {
                        Column(Modifier.fillMaxSize().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            AppIcon(a.packageName, Modifier.size(52.dp))
                            Text(a.label, style = MaterialTheme.typography.labelMedium, color = c.text, maxLines = 2, textAlign = TextAlign.Center,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                        }
                        if (place >= 0) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                            Text("${place + 1}", style = MaterialTheme.typography.labelSmall, color = c.space)
                        }
                    }
                }
            }
        }
        HintBar(listOf("A" to "Pin / unpin"), listOf("B" to "Done"))
    }
}
