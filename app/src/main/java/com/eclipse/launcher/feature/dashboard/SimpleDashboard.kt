package com.eclipse.launcher.feature.dashboard

import com.eclipse.launcher.core.design.grab
import com.eclipse.launcher.core.design.keepFocus
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.sp
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.HintBar
import com.eclipse.launcher.core.design.LocalEclipseColors
import com.eclipse.launcher.core.design.StatusCluster
import com.eclipse.launcher.core.design.Tile
import com.eclipse.launcher.core.design.eclipseColors

/**
 * "Simple": a minimal, fast home in the spirit of the Nintendo Switch. Light background, the focused game's name in
 * colour above one row of large square tiles, and a row of round shortcut buttons below.
 */
object SimpleDashboard : DashboardPreset {
    override val id = "simple"
    override val name = "Simple"
    override val description = "One row of big square games and round buttons on a light screen, like the Switch home."

    @Composable
    override fun Render(state: DashboardState, actions: DashboardActions) {
        val dark = Eclipse.colors.isDark
        val teal = Color(0xFF14A3B8)
        CompositionLocalProvider(LocalEclipseColors provides eclipseColors(dark, teal)) {
            val c = Eclipse.colors
            val bg = if (dark) Color(0xFF2D2D2D) else Color(0xFFEBEBEB)
            val fg = if (dark) Color.White else Color(0xFF2D2D2D)
            // Systems only; recent games live in the widgets below
            val items: List<HomeItem> = state.systems.map { HomeItem.System(it) }
            var focusedKey by rememberSaveable { mutableStateOf(items.firstOrNull()?.key) }
            val focused = items.firstOrNull { it.key == focusedKey }
            val first = remember { FocusRequester() }
            LaunchedEffect(items.isNotEmpty()) { first.grab() }
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().background(bg)) {
            val screenH = maxHeight
            Column(Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState())) {
            Column(Modifier.fillMaxWidth().height(screenH)) {
                Row(Modifier.fillMaxWidth().padding(start = 48.dp, end = 40.dp, top = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Round shortcuts to the systems you play most, where the console shows user icons
                    state.systems.take(4).forEach { t ->
                        Tile({ actions.openSystem(t.system.id) }, Modifier.padding(end = 6.dp).size(46.dp), radius = 20.dp, gap = 2.dp, lift = 1.06f, ring = teal, ringWidth = 3.dp) {
                            Box(Modifier.fillMaxSize().background(t.system.tint), contentAlignment = Alignment.Center) {
                                SystemArtImage(t, Modifier.fillMaxSize(), showName = false)
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    StatusCluster()
                }
                Spacer(Modifier.height(18.dp))
                Text(focused?.label ?: if (state.hasSources) "No games yet" else "Add a game folder to start",
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 21.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = teal, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 62.dp, bottom = 8.dp))
                LazyRow(Modifier.keepFocus(), contentPadding = PaddingValues(start = 70.dp, end = 52.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(items, key = { _, it -> it.key }) { i, item ->
                        Tile({ item.open(actions) }, Modifier.size(196.dp).let { if (i == 0) it.focusRequester(first) else it }, radius = 0.dp, gap = 3.dp, lift = 1f,
                            onFocused = { focusedKey = item.key }, ring = teal, ringWidth = 4.dp) { ItemFace(item) }
                    }
                }
                Spacer(Modifier.weight(1f))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    for (s in shortcuts(actions, c)) {
                        Tile(s.run, Modifier.padding(horizontal = 8.dp).size(64.dp), radius = 29.dp, gap = 3.dp, lift = 1.06f, ring = teal, ringWidth = 3.dp) {
                            Box(Modifier.fillMaxSize().background(if (dark) Color(0xFF454545) else Color.White), contentAlignment = Alignment.Center) {
                                Icon(s.icon, s.label, tint = s.color, modifier = Modifier.size(28.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Box(Modifier.fillMaxWidth().padding(horizontal = 36.dp).height(1.dp).background(fg.copy(alpha = 0.6f)))
                HintBar(left = emptyList(), right = listOf("START" to "Settings", "A" to "Start"))
            }
            WidgetStrip(state, actions, Modifier.padding(bottom = 14.dp), light = !dark)
            }
            }
        }
    }
}
