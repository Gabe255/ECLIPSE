package com.eclipse.launcher.feature.hub

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.eclipse.launcher.EclipseApp
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.EclipseTheme
import com.eclipse.launcher.core.design.GameCover
import com.eclipse.launcher.core.design.StatusCluster
import com.eclipse.launcher.core.design.Tile
import com.eclipse.launcher.core.design.keepFocus
import com.eclipse.launcher.core.display.DualScreen
import com.eclipse.launcher.core.library.SystemCatalog
import com.eclipse.launcher.feature.AppViewModel
import com.eclipse.launcher.feature.dashboard.DashboardState
import com.eclipse.launcher.feature.dashboard.SystemArtImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * ECLIPSE's second screen (the AYN Thor's bottom screen). Shows your systems and dock; tap or press A on one and it
 * opens on the main screen. While a game runs it switches to Now Playing. L3 + R3 swaps the two screens.
 * Not yet tested on a Thor.
 */
class HubActivity : ComponentActivity() {
    private val app get() = application as EclipseApp
    private val vm: AppViewModel by lazy {
        ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = AppViewModel(application as EclipseApp) as T
        })[AppViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app.dual.hubShowing.value = true
        lifecycleScope.launch { app.dual.closeHub.collect { finish() } }
        setContent {
            val settings by vm.settings.collectAsState()
            val s = settings ?: return@setContent
            val state by vm.dashboard.collectAsState()
            val playing by app.dual.nowPlaying.collectAsState()
            EclipseTheme(mode = s.themeMode, accent = s.accent.color, reducedMotion = s.reducedMotion) {
                HubScreen(state, playing, app.dual, onSwap = ::swap, onLaunchApp = vm::launchApp)
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) app.dual.hubShowing.value = false
        super.onDestroy()
    }

    private var l3 = false
    private var r3 = false

    private fun swap() {
        // The main screen is on the display this hub isn't on.
        val mainId = app.dual.otherDisplayId(display?.displayId ?: android.view.Display.DEFAULT_DISPLAY) ?: return
        app.dual.swap(this, mainId)?.let { android.widget.Toast.makeText(this, it, android.widget.Toast.LENGTH_LONG).show() }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_BUTTON_THUMBR -> {
                val down = event.action == KeyEvent.ACTION_DOWN
                if (event.keyCode == KeyEvent.KEYCODE_BUTTON_THUMBL) l3 = down else r3 = down
                if (down && l3 && r3 && event.repeatCount == 0) { l3 = false; r3 = false; swap() }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_A -> {
                val e = KeyEvent(event.downTime, event.eventTime, event.action, KeyEvent.KEYCODE_DPAD_CENTER, event.repeatCount, event.metaState, event.deviceId, event.scanCode, event.flags, event.source)
                return super.dispatchKeyEvent(e)
            }
            // The hub never closes on Back: it is the second screen, not a page.
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_B -> return true
        }
        return super.dispatchKeyEvent(event)
    }
}

@Composable
internal fun HubScreen(state: DashboardState?, playing: Pair<com.eclipse.launcher.core.data.GameEntity, Long>?, dual: DualScreen, onSwap: () -> Unit, onLaunchApp: (String) -> Unit) {
    val c = Eclipse.colors
    Column(Modifier.fillMaxSize().background(c.space).padding(horizontal = 18.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (playing != null) "NOW PLAYING" else "ECLIPSE", style = MaterialTheme.typography.titleMedium, color = c.textDim)
            Spacer(Modifier.weight(1f))
            StatusCluster()
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (playing != null) NowPlaying(playing.first, playing.second, dual)
            else if (state == null || state.systems.isEmpty()) Text("Your systems show up here once ECLIPSE finds games.", style = MaterialTheme.typography.bodyLarge, color = c.textDim)
            else LazyVerticalGrid(GridCells.Adaptive(150.dp), Modifier.fillMaxSize().keepFocus(), contentPadding = PaddingValues(4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.systems, key = { it.system.id }) { t ->
                    Tile({ dual.events.tryEmit(DualScreen.Event.OpenSystem(t.system.id)) }, Modifier.fillMaxWidth().aspectRatio(1.35f), radius = 14.dp, gap = 3.dp) {
                        SystemArtImage(t, Modifier.fillMaxSize(), nameSize = 13.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        // Dock: the same pinned apps as Home, plus Home, Search, Settings and Swap
        val allApps = state?.let { (it.apps + it.streamApps).associateBy { a -> a.packageName } } ?: emptyMap()
        LazyRow(Modifier.fillMaxWidth().height(58.dp).keepFocus(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { DockButton("Home") { dual.events.tryEmit(DualScreen.Event.Home) } }
            item { DockButton("Search") { dual.events.tryEmit(DualScreen.Event.Route("search")) } }
            items(state?.settings?.dockApps.orEmpty().mapNotNull { allApps[it] }, key = { it.packageName }) { a -> DockButton(a.label) { onLaunchApp(a.packageName) } }
            item { DockButton("Settings") { dual.events.tryEmit(DualScreen.Event.Route("settings")) } }
            item { DockButton("Swap screens  L3+R3", onSwap) }
        }
    }
}

@Composable
private fun DockButton(label: String, onClick: () -> Unit) {
    val c = Eclipse.colors
    Tile(onClick, Modifier.fillMaxHeight(), radius = 22.dp, gap = 3.dp, lift = 1.03f) {
        Box(Modifier.fillMaxHeight().background(c.text.copy(alpha = 0.1f)).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = c.text, maxLines = 1)
        }
    }
}

@Composable
private fun NowPlaying(g: com.eclipse.launcher.core.data.GameEntity, since: Long, dual: DualScreen) {
    val c = Eclipse.colors
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(since) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    val secs = ((now - since) / 1000).coerceAtLeast(0)
    Box(Modifier.fillMaxSize()) {
        g.heroPath?.let { coil.compose.AsyncImage(java.io.File(it), null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize(), alpha = 0.35f) }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent, 1f to c.space)))
        Row(Modifier.fillMaxSize().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            GameCover(g, SystemCatalog.byId(g.systemId), Modifier.width(150.dp).aspectRatio(0.72f), titleSize = 14.sp)
            Column(Modifier.padding(start = 18.dp)) {
                Text(SystemCatalog.byId(g.systemId)?.name ?: "", style = MaterialTheme.typography.titleSmall, color = c.textDim)
                Text(g.title, style = MaterialTheme.typography.headlineMedium, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("%d:%02d:%02d this session".format(secs / 3600, secs / 60 % 60, secs % 60), style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.padding(top = 6.dp))
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.eclipse.launcher.core.design.ActionPill("Back to ECLIPSE", { dual.events.tryEmit(DualScreen.Event.Home) }, primary = true)
                    com.eclipse.launcher.core.design.ActionPill("Done playing", { dual.nowPlaying.value = null })
                }
            }
        }
    }
}
