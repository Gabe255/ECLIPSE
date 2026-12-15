package com.eclipse.launcher.feature.hub

import com.eclipse.launcher.core.design.UiSounds

import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.eclipse.launcher.EclipseApp
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.AppIcon
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.EclipseTheme
import com.eclipse.launcher.core.design.GameCover
import com.eclipse.launcher.core.design.StatusCluster
import com.eclipse.launcher.core.display.DualScreen
import com.eclipse.launcher.core.display.HubController
import com.eclipse.launcher.core.library.SystemCatalog
import com.eclipse.launcher.feature.AppViewModel
import com.eclipse.launcher.feature.dashboard.DashboardState
import com.eclipse.launcher.feature.dashboard.SystemArtImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

/**
 * ECLIPSE's second screen (the AYN Thor's bottom screen), Cocoon-style: your systems as big rounded tiles, then a
 * system's games, then a round dock. The top screen shows art and info for whatever is selected here.
 * The controller drives this screen whichever window Android sends the buttons to (see [HubController]).
 * Not yet tested on a Thor.
 */
class HubActivity : ComponentActivity() {
    private val app get() = application as EclipseApp
    private val hub get() = app.dual.hub
    private val vm: AppViewModel by lazy {
        ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = AppViewModel(application as EclipseApp) as T
        })[AppViewModel::class.java]
    }

    private val sounds by lazy { UiSounds(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app.dual.hubShowing.value = true
        lifecycleScope.launch { app.dual.closeHub.collect { finish() } }
        hub.onLaunch = { g -> app.dual.events.tryEmit(DualScreen.Event.Launch(g.uri)) }
        hub.onDetails = { g -> app.dual.events.tryEmit(DualScreen.Event.OpenGame(g.uri)) }
        hub.onSwap = ::swap
        // Konsoru-style: opening a system shows its console page on the main screen, this screen becomes its companion
        hub.onOpenSystem = { id -> app.dual.events.tryEmit(DualScreen.Event.OpenSystem(id)) }
        hub.onSound = { k -> sounds.play(when (k) { "select" -> UiSounds.Kind.SELECT; "back" -> UiSounds.Kind.BACK; else -> UiSounds.Kind.MOVE }) }
        setContent {
            val settings by vm.settings.collectAsState()
            val s = settings ?: return@setContent
            hub.confirmIsB = s.swapAB
            sounds.enabled = s.uiSounds; sounds.configure(s.soundPack, s.soundVolume, s.soundOff)
            val state by vm.dashboard.collectAsState()
            val playing by app.dual.nowPlaying.collectAsState()
            val swapped by app.dual.swapped.collectAsState()
            val focus by hub.focus.collectAsState()
            EclipseTheme(mode = s.themeMode, accent = s.accent.color, reducedMotion = s.reducedMotion) {
                com.eclipse.launcher.core.display.SwapSlide(swapped, topScreen = false) { sw ->
                    if (sw) DualShowcase(focus) { hub.activate() }
                    else HubScreen(state, playing, app.dual, onSwap = ::swap, onLaunchApp = vm::launchApp, gamesFor = vm::gamesFor)
                }
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) app.dual.hubShowing.value = false
        super.onDestroy()
    }

    private fun swap() = app.dual.swapRoles()

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // While a console page is open on the main screen, the buttons drive that page (X still swaps).
        if (app.dual.mainSystem.value != null && event.keyCode != KeyEvent.KEYCODE_BUTTON_X) {
            app.dual.forwardKeys.tryEmit(event); return true
        }
        if (hub.key(event)) return true
        // The hub never closes on Back: it is the second screen, not a page.
        if (event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_BUTTON_B) return true
        return super.dispatchKeyEvent(event)
    }

    // Left stick and hat (some pads send the D-pad as a hat): turned into D-pad presses that repeat while held.
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var heldKey = 0
    private val repeat = object : Runnable {
        override fun run() { if (heldKey != 0) { press(heldKey); handler.postDelayed(this, 140) } }
    }
    private fun press(code: Int) {
        val e = KeyEvent(KeyEvent.ACTION_DOWN, code)
        if (app.dual.mainSystem.value != null) {
            app.dual.forwardKeys.tryEmit(e); app.dual.forwardKeys.tryEmit(KeyEvent(KeyEvent.ACTION_UP, code))
        } else hub.key(e)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (ev.source and InputDevice.SOURCE_JOYSTICK != InputDevice.SOURCE_JOYSTICK || ev.action != MotionEvent.ACTION_MOVE) return super.dispatchGenericMotionEvent(ev)
        com.eclipse.launcher.core.input.RightStick.axes(ev).let { (rx, ry) -> com.eclipse.launcher.core.input.RightStick.update(rx, ry) }
        val x = ev.getAxisValue(MotionEvent.AXIS_HAT_X).takeIf { it != 0f } ?: ev.getAxisValue(MotionEvent.AXIS_X)
        val y = ev.getAxisValue(MotionEvent.AXIS_HAT_Y).takeIf { it != 0f } ?: ev.getAxisValue(MotionEvent.AXIS_Y)
        val code = when {
            x < -0.5f -> KeyEvent.KEYCODE_DPAD_LEFT; x > 0.5f -> KeyEvent.KEYCODE_DPAD_RIGHT
            y < -0.5f -> KeyEvent.KEYCODE_DPAD_UP; y > 0.5f -> KeyEvent.KEYCODE_DPAD_DOWN
            else -> 0
        }
        if (code != heldKey) {
            heldKey = code; handler.removeCallbacks(repeat)
            if (code != 0) { press(code); handler.postDelayed(repeat, 320) }
        }
        return true
    }
}

@Composable
internal fun HubScreen(
    state: DashboardState?, playing: Pair<GameEntity, Long>?, dual: DualScreen,
    onSwap: () -> Unit, onLaunchApp: (String) -> Unit,
    gamesFor: (String) -> kotlinx.coroutines.flow.Flow<List<GameEntity>> = { emptyFlow() },
) {
    val c = Eclipse.colors
    val hub = dual.hub
    val nav by hub.state.collectAsState()
    val mainSystem by dual.mainSystem.collectAsState()
    val pageGame by dual.pageGame.collectAsState()
    val consoleBottom by dual.consoleBottom.collectAsState()
    val systems = state?.systems.orEmpty()
    val games by remember(nav.systemId) { nav.systemId?.let(gamesFor) ?: emptyFlow() }.collectAsState(initial = emptyList())
    LaunchedEffect(systems) { hub.systems = systems; hub.refreshFocus() }
    LaunchedEffect(games) { hub.games = games; hub.refreshFocus() }

    // Dock: your apps first (Cocoon-style), a + to pin more, then adding games and the places ECLIPSE has
    val allApps = state?.let { (it.apps + it.streamApps + it.media.map { m -> m.app }).associateBy { a -> a.packageName } } ?: emptyMap()
    val pinned = state?.settings?.dockApps.orEmpty().mapNotNull { allApps[it] }
    var keys by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = keys) { keys = false }
    val dock: List<DockEntry> = pinned.map { a -> DockEntry(a.label, null, a.packageName) { onLaunchApp(a.packageName) } } + listOf(
        DockEntry("Pin app", Icons.Rounded.Add) { dual.events.tryEmit(DualScreen.Event.Route("pinapps")) },
        DockEntry("Add games", Icons.Rounded.AddCircle) { dual.events.tryEmit(DualScreen.Event.AddFolder) },
        DockEntry(if (keys) "Close keys" else "Keys", Icons.Rounded.Edit) { keys = !keys },
        DockEntry("Orbit", Icons.Rounded.Star) { dual.events.tryEmit(DualScreen.Event.Route("pods")) },
        DockEntry("Search", Icons.Rounded.Search) { dual.events.tryEmit(DualScreen.Event.Route("search")) },
        DockEntry("Watch", Icons.Rounded.PlayArrow) { dual.events.tryEmit(DualScreen.Event.Route("entertainment")) },
        DockEntry("Apps", Icons.Rounded.List) { dual.events.tryEmit(DualScreen.Event.Route("library/APPS")) },
        DockEntry("Settings", Icons.Rounded.Settings) { dual.events.tryEmit(DualScreen.Event.Route("settings")) },
        DockEntry("Swap", Icons.Rounded.Refresh, onClick = onSwap),
    )
    LaunchedEffect(dock.map { it.label }) { hub.dock = dock.map { it.label to it.onClick }; hub.refreshFocus() }

    // A console page with a lower screen (3DS, Wii and PSP details) fills this screen, like the real handheld
    val bottom = consoleBottom
    if (bottom != null && mainSystem != null && playing == null && !keys) { Box(Modifier.fillMaxSize()) { bottom() }; return }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(c.space, lerpColor(c.space, c.accent, 0.10f))))) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
            // Header: where you are, and the clock
            Row(Modifier.fillMaxWidth().height(34.dp), verticalAlignment = Alignment.CenterVertically) {
                val sys = nav.systemId?.let { id -> systems.firstOrNull { it.system.id == id } }
                Text(
                    when { playing != null -> "Now playing"; mainSystem != null -> systems.firstOrNull { it.system.id == mainSystem }?.system?.name ?: "Console"; sys != null -> sys.system.name; else -> "Systems" },
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp), color = c.text,
                )
                if (sys != null && playing == null && mainSystem == null) Text("  ${games.size} games  ·  B back", style = MaterialTheme.typography.bodyMedium, color = c.textDim)
                Spacer(Modifier.weight(1f))
                StatusCluster()
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = when { keys -> "keys"; playing != null -> "playing"; mainSystem != null -> "companion"; else -> nav.systemId ?: "" },
                    transitionSpec = {
                        val forward = targetState.isNotEmpty() && targetState != "playing"
                        (slideInHorizontally(tween(160)) { if (forward) it / 3 else -it / 3 } + fadeIn(tween(140))) togetherWith
                            (slideOutHorizontally(tween(140)) { if (forward) -it / 3 else it / 3 } + fadeOut(tween(110)))
                    }, label = "hubpage",
                ) { page ->
                    when {
                        page == "keys" -> com.eclipse.launcher.feature.keys.KeysPad()
                        page == "playing" && playing != null -> NowPlaying(playing.first, playing.second, dual)
                        page == "companion" -> Companion(systems.firstOrNull { it.system.id == mainSystem }, pageGame, dual)
                        page.isEmpty() -> SystemsGrid(systems, nav, hub, state?.hasSources == true)
                        else -> GamesGrid(games, nav, hub, systems.firstOrNull { it.system.id == page })
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            if (state?.settings?.showDock != false) Dock(dock, nav)
            // What the buttons do here (Cocoon-style prompt bar), unless turned off in Settings → Controls
            if (state?.settings?.showHints != false) Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)) {
                val inGames = nav.systemId != null
                for ((k, v) in listOfNotNull("A" to (if (nav.zone == HubController.Zone.DOCK) "Open" else if (inGames) "Play" else "Open"),
                    ("B" to "Back").takeIf { inGames || nav.zone == HubController.Zone.DOCK }, ("Y" to "Details").takeIf { inGames }, "X" to "Swap screens", "▼" to "Dock")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(18.dp).clip(CircleShape).background(c.text.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                            Text(k, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = c.text)
                        }
                        Text(" $v", style = MaterialTheme.typography.labelMedium, color = c.textDim)
                    }
                }
            }
        }
    }
}

private data class DockEntry(val label: String, val icon: ImageVector?, val pkg: String? = null, val onClick: () -> Unit)

private fun lerpColor(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t)

/** Focus look shared by every tile: grows a little with a spring, accent ring and soft shadow. */
@Composable
private fun Modifier.hubFocus(focused: Boolean, shape: androidx.compose.ui.graphics.Shape, ring: Dp = 3.dp): Modifier {
    val c = Eclipse.colors
    val scale by animateFloatAsState(if (focused) 1.07f else 1f, spring(dampingRatio = 0.75f, stiffness = 1100f), label = "hf")
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .then(if (focused) Modifier.shadow(14.dp, shape, ambientColor = c.accent, spotColor = c.accent) else Modifier)
        .then(if (focused) Modifier.border(ring, c.accent, shape) else Modifier)
}

@Composable
private fun SystemsGrid(systems: List<com.eclipse.launcher.feature.dashboard.SystemTile>, nav: HubController.State, hub: HubController, hasSources: Boolean) {
    val c = Eclipse.colors
    if (systems.isEmpty()) {
        Text(if (hasSources) "No games found yet." else "Add your games folder on the top screen: Settings → Library.", style = MaterialTheme.typography.bodyLarge, color = c.textDim)
        return
    }
    androidx.compose.foundation.layout.BoxWithConstraints { val cols = (maxWidth / 150.dp).toInt().coerceIn(3, 7)
    LaunchedEffect(cols) { hub.systemColumns = cols }
    val grid = rememberLazyGridState()
    LaunchedEffect(nav.systemIndex) { keepVisible(grid, nav.systemIndex) }
    LazyVerticalGrid(GridCells.Fixed(cols), state = grid, contentPadding = PaddingValues(10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        itemsIndexed(systems, key = { _, t -> t.system.id }) { i, t ->
            val focused = nav.zone == HubController.Zone.GRID && nav.systemIndex == i
            val shape = RoundedCornerShape(22.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().aspectRatio(1f).hubFocus(focused, shape).clip(shape)
                    .clickable(remember { MutableInteractionSource() }, null) { if (focused) hub.activate() else hub.selectSystem(i) }) {
                    SystemArtImage(t, Modifier.fillMaxSize(), showName = false)
                }
                Text(t.system.name, style = MaterialTheme.typography.labelLarge, color = if (focused) c.text else c.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
    }
}

@Composable
private fun GamesGrid(games: List<GameEntity>, nav: HubController.State, hub: HubController, tile: com.eclipse.launcher.feature.dashboard.SystemTile?) {
    val c = Eclipse.colors
    if (games.isEmpty()) { Text("No games for this system yet.", style = MaterialTheme.typography.bodyLarge, color = c.textDim); return }
    androidx.compose.foundation.layout.BoxWithConstraints { val cols = (maxWidth / 120.dp).toInt().coerceIn(4, 9)
    LaunchedEffect(cols) { hub.gameColumns = cols }
    val grid = rememberLazyGridState()
    LaunchedEffect(nav.gameIndex) { keepVisible(grid, nav.gameIndex) }
    LazyVerticalGrid(GridCells.Fixed(cols), state = grid, contentPadding = PaddingValues(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(games, key = { _, g -> g.uri }) { i, g ->
            val focused = nav.zone == HubController.Zone.GRID && nav.gameIndex == i
            val shape = RoundedCornerShape(12.dp)
            Box(Modifier.fillMaxWidth().aspectRatio(0.72f).hubFocus(focused, shape).clip(shape)
                .clickable(remember { MutableInteractionSource() }, null) { if (focused) hub.activate() else hub.selectGame(i) }) {
                GameCover(g, tile?.system ?: SystemCatalog.byId(g.systemId), Modifier.fillMaxSize(), titleSize = 12.sp)
                if (g.favorite) Text("★", color = Color(0xFFFFD25A), modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
            }
        }
    }
    }
}

/** Scrolls only when the selection is near or past the edge, so the grid doesn't jump on every move. */
private suspend fun keepVisible(grid: androidx.compose.foundation.lazy.grid.LazyGridState, index: Int) {
    val visible = grid.layoutInfo.visibleItemsInfo
    if (visible.isEmpty()) { grid.scrollToItem(index); return }
    val first = visible.first().index; val last = visible.last().index
    if (index < first + 1 || index > last - 1) grid.animateScrollToItem((index - (last - first) / 2).coerceAtLeast(0))
}

@Composable
private fun Dock(items: List<DockEntry>, nav: HubController.State) {
    val c = Eclipse.colors
    // Small icons only, until the D-pad moves into the dock; then full size with names
    val open = nav.zone == HubController.Zone.DOCK
    val icon by androidx.compose.animation.core.animateDpAsState(if (open) 46.dp else 32.dp, spring(0.85f, 900f), label = "dk")
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(c.text.copy(alpha = 0.07f)).padding(horizontal = 10.dp, vertical = if (open) 8.dp else 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        items.forEachIndexed { i, d ->
            val focused = open && nav.dockIndex == i
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(if (open) 64.dp else 44.dp)
                .clickable(remember { MutableInteractionSource() }, null, onClick = d.onClick)) {
                Box(Modifier.size(icon).hubFocus(focused, CircleShape, 2.5.dp).clip(CircleShape)
                    .background(if (focused) c.accent.copy(alpha = 0.35f) else c.text.copy(alpha = 0.10f)), contentAlignment = Alignment.Center) {
                    if (d.pkg != null) AppIcon(d.pkg, Modifier.size(if (open) 30.dp else 22.dp))
                    else d.icon?.let { Icon(it, d.label, tint = c.text, modifier = Modifier.size(if (open) 24.dp else 18.dp)) }
                }
                if (open) Text(d.label, style = MaterialTheme.typography.labelSmall, color = if (focused) c.text else c.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
}

/** Konsoru-style companion: the console page is on the main screen, this one shows the selected game and touch actions. */
@Composable
private fun Companion(tile: com.eclipse.launcher.feature.dashboard.SystemTile?, g: GameEntity?, dual: DualScreen) {
    val c = Eclipse.colors
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp))) {
        val bg = g?.heroPath ?: g?.coverPath
        if (bg != null) coil.compose.AsyncImage(java.io.File(bg), null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize(), alpha = 0.40f)
        else if (tile != null) SystemArtImage(tile, Modifier.fillMaxSize(), showName = false)
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to c.space.copy(alpha = 0.94f), 1f to c.space.copy(alpha = 0.40f))))
        AnimatedContent(g?.uri, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) }, label = "comp") { _ ->
            Row(Modifier.fillMaxSize().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                if (g != null) GameCover(g, SystemCatalog.byId(g.systemId), Modifier.width(132.dp).aspectRatio(0.72f).clip(RoundedCornerShape(12.dp)), titleSize = 14.sp)
                Column(Modifier.padding(start = 20.dp).weight(1f)) {
                    Text(tile?.system?.name ?: "", style = MaterialTheme.typography.titleSmall, color = c.textDim)
                    Text(g?.title ?: "Pick a game on the top screen", style = MaterialTheme.typography.headlineSmall, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (g != null) {
                        val meta = listOfNotNull(g.releaseYear?.toString(), g.genre, com.eclipse.launcher.core.design.playTimeText(g.playSeconds))
                        if (meta.isNotEmpty()) Text(meta.joinToString("  ·  "), style = MaterialTheme.typography.bodyMedium, color = c.textDim, modifier = Modifier.padding(top = 4.dp))
                    }
                    Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (g != null) com.eclipse.launcher.core.design.ActionPill("Play", { dual.events.tryEmit(DualScreen.Event.Launch(g.uri)) }, primary = true)
                        if (g != null) com.eclipse.launcher.core.design.ActionPill("Details", { dual.events.tryEmit(DualScreen.Event.OpenGame(g.uri)) })
                        com.eclipse.launcher.core.design.ActionPill("All systems", { dual.events.tryEmit(DualScreen.Event.Home) })
                    }
                    Text("Your buttons control the top screen  ·  L2 / R2 switch console", style = MaterialTheme.typography.labelMedium, color = c.textDim, modifier = Modifier.padding(top = 12.dp))
                }
            }
        }
    }
}

@Composable
private fun NowPlaying(g: GameEntity, since: Long, dual: DualScreen) {
    val c = Eclipse.colors
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(since) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    val secs = ((now - since) / 1000).coerceAtLeast(0)
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp))) {
        g.heroPath?.let { coil.compose.AsyncImage(java.io.File(it), null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize(), alpha = 0.45f) }
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to c.space.copy(alpha = 0.92f), 1f to c.space.copy(alpha = 0.35f))))
        Row(Modifier.fillMaxSize().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            GameCover(g, SystemCatalog.byId(g.systemId), Modifier.width(140.dp).aspectRatio(0.72f).clip(RoundedCornerShape(12.dp)), titleSize = 14.sp)
            Column(Modifier.padding(start = 20.dp)) {
                Text(SystemCatalog.byId(g.systemId)?.name ?: "", style = MaterialTheme.typography.titleSmall, color = c.textDim)
                Text(g.title, style = MaterialTheme.typography.headlineMedium, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("%d:%02d:%02d this session".format(secs / 3600, secs / 60 % 60, secs % 60), style = MaterialTheme.typography.titleLarge, color = c.text, modifier = Modifier.padding(top = 8.dp))
                Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.eclipse.launcher.core.design.ActionPill("Back to ECLIPSE", { dual.events.tryEmit(DualScreen.Event.Home) }, primary = true)
                    com.eclipse.launcher.core.design.ActionPill("Done playing", { dual.nowPlaying.value = null })
                }
            }
        }
    }
}
