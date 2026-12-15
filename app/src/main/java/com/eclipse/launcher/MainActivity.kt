@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.eclipse.launcher

import com.eclipse.launcher.core.design.grab
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import androidx.lifecycle.viewModelScope
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import com.eclipse.launcher.core.design.keepFocus
import androidx.compose.ui.Modifier
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.eclipse.launcher.core.design.EclipseTheme
import com.eclipse.launcher.core.input.InputMap
import com.eclipse.launcher.core.input.UiAction
import com.eclipse.launcher.core.input.LocalUiActions
import androidx.compose.runtime.CompositionLocalProvider
import com.eclipse.launcher.core.library.SystemCatalog
import com.eclipse.launcher.feature.AppViewModel
import com.eclipse.launcher.feature.boot.BootScreen
import com.eclipse.launcher.feature.dashboard.DashboardActions
import com.eclipse.launcher.feature.dashboard.Dashboards
import com.eclipse.launcher.feature.game.GameDetailScreen
import com.eclipse.launcher.feature.game.SearchScreen
import com.eclipse.launcher.feature.settings.SettingsScreen
import com.eclipse.launcher.feature.settings.ThemeStudioScreen
import com.eclipse.launcher.feature.system.SystemScreen
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import java.net.URLDecoder
import java.net.URLEncoder

class MainActivity : ComponentActivity() {
    private val actions = MutableSharedFlow<UiAction>(extraBufferCapacity = 8)
    /** Asks the open screen to take back the controller's selection if it lost it (resume, wake, panel closed). */
    private val refocus = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val sounds by lazy { com.eclipse.launcher.core.design.UiSounds(this) }

    private val pickFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.addSource(uri)
    }

    private val pickEsde = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> if (uri != null) vm.importEsde(uri) }
    private val pickDataFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> if (uri != null) vm.setDataFolder(uri) }
    private val saveBackup = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> if (uri != null) vm.backup(uri) }
    private val openBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.restore(uri) }
    /** One image picker for artwork and wallpapers; the screen that asked gets the picture's bytes. */
    private var onImage: ((ByteArray) -> Unit)? = null
    private val openImage = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val cb = onImage; onImage = null
        if (uri != null && cb != null) runCatching { contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()?.let(cb)
    }

    // If Android's own question doesn't come up or is turned down, fall back to the Home-app settings page.
    private val homeRole = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (!isHomeApp()) runCatching { startActivity(android.content.Intent(android.provider.Settings.ACTION_HOME_SETTINGS)) }
    }

    fun isHomeApp(): Boolean {
        val i = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME)
        return packageManager.resolveActivity(i, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == packageName
    }

    /** Shows ECLIPSE's own "make me your home screen" card while ECLIPSE isn't the home app. */
    var showHomeAsk by androidx.compose.runtime.mutableStateOf(false)

    /** Android's own "make this the home app" question, the first time ECLIPSE runs (and from Settings → Display). */
    fun requestHomeRole(force: Boolean = false) {
        if (android.os.Build.VERSION.SDK_INT < 29) {
            runCatching { startActivity(android.content.Intent(android.provider.Settings.ACTION_HOME_SETTINGS)) }; return
        }
        val rm = getSystemService(android.app.role.RoleManager::class.java) ?: return
        if (!rm.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME)) { runCatching { startActivity(android.content.Intent(android.provider.Settings.ACTION_HOME_SETTINGS)) }; return }
        if (rm.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)) { if (force) runCatching { startActivity(android.content.Intent(android.provider.Settings.ACTION_HOME_SETTINGS)) }; return }
        runCatching { homeRole.launch(rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_HOME)) }
            .onFailure { runCatching { startActivity(android.content.Intent(android.provider.Settings.ACTION_HOME_SETTINGS)) } }
    }

    // Asked on every start until ECLIPSE is the home app or you pick "Don't ask again" (askedHome).
    private fun askToBeHome() {
        val s = vm.settings.value ?: return
        showHomeAsk = !s.askedHome && !isHomeApp()
    }

    private val vm: AppViewModel by lazy {
        ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = AppViewModel(application as EclipseApp) as T
        })[AppViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        getSystemService(android.hardware.display.DisplayManager::class.java).registerDisplayListener(displayListener, handler)
        lifecycleScope.launch {
            // Settings load after the first frame: open the second screen as soon as they're in.
            vm.settings.first { it != null }
            if (!moveToBigScreen()) openSecondScreen()
            askToBeHome()
        }
        enableEdgeToEdge()
        // The startup animation only plays when ECLIPSE starts fresh, never when Android recreates the screen.
        val freshStart = savedInstanceState == null
        setContent {
            val replay = bootAgain
            val settings by vm.settings.collectAsState()
            val s = settings ?: return@setContent   // first frame while settings load: window background shows
            sounds.enabled = s.uiSounds; sounds.configure(s.soundPack, s.soundVolume, s.soundOff)
            vm.onLaunch = { sounds.play(com.eclipse.launcher.core.design.UiSounds.Kind.LAUNCH) }
            com.eclipse.launcher.core.input.InputMap.swapConfirmBack = s.swapAB
            EclipseTheme(mode = s.themeMode, accent = s.accent.color, reducedMotion = s.reducedMotion) {
                val crowned by app.achievements.crowned.collectAsState()
                CompositionLocalProvider(LocalUiActions provides actions, com.eclipse.launcher.core.design.LocalUiSounds provides sounds,
                    com.eclipse.launcher.core.design.LocalCrowned provides crowned,
                    com.eclipse.launcher.feature.dashboard.LocalGlass provides s.glass,
                    com.eclipse.launcher.core.design.LocalShowHints provides s.showHints,
                    androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides com.eclipse.launcher.core.design.GlideIntoView) {
                    EclipseNav(vm, s.bootAnimation && !s.fastBoot && freshStart, actions, refocus, Pickers(
                        folder = { pickFolder.launch(null) }, dataFolder = { pickDataFolder.launch(null) }, esde = { pickEsde.launch(null) },
                        backup = { saveBackup.launch("eclipse-backup.json") }, restore = { openBackup.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        image = { cb -> onImage = cb; openImage.launch(arrayOf("image/*")) }))
                    if (replay) com.eclipse.launcher.feature.boot.BootScreen { bootAgain = false }
                    if (showHomeAsk) HomeAskCard(
                        onYes = { showHomeAsk = false; requestHomeRole() },
                        onLater = { showHomeAsk = false },
                        onNever = { showHomeAsk = false; vm.updateSettings { it.copy(askedHome = true) } },
                    )
                }
            }
        }
    }

    /** True while the startup animation replays over Home after coming back to ECLIPSE. */
    private var bootAgain by androidx.compose.runtime.mutableStateOf(false)
    private var wasStopped = false

    override fun onStop() {
        stopPadWatch()
        super.onStop()
        wasStopped = true
    }

    override fun onStart() {
        super.onStart()
        startPadWatch()
        val s = vm.settings.value
        if (wasStopped && !com.eclipse.launcher.core.launch.OutsideLaunch.pending && s != null && s.bootAnimation && s.bootEvery && !s.fastBoot && !s.reducedMotion) bootAgain = true
        com.eclipse.launcher.core.launch.OutsideLaunch.pending = false
        wasStopped = false
    }

    private val app get() = application as EclipseApp
    private val displayListener = object : android.hardware.display.DisplayManager.DisplayListener {
        override fun onDisplayAdded(id: Int) { openSecondScreen() }
        override fun onDisplayRemoved(id: Int) {}
        override fun onDisplayChanged(id: Int) {}
    }

    /**
     * Two screens: the main screen belongs on the big display. If Android opened ECLIPSE on the small one (it was
     * started from that screen, or Android made it that screen's home), move it once, unless the user swapped on purpose.
     */
    private fun moveToBigScreen(): Boolean {
        val s = vm.settings.value ?: return false
        val dual = app.dual
        if (!s.dualScreen || dual.autoMoved || dual.preferredMain != null || dual.secondary() == null) return false
        val big = dual.largestDisplayId() ?: return false
        if (big == dual.displayIdOf(this)) return false
        dual.autoMoved = true
        return dual.moveMain(this, big) == null
    }

    /** Opens the bottom-screen hub when there is a second screen and the user hasn't turned it off. */
    private fun openSecondScreen() {
        val s = vm.settings.value ?: return
        if (s.dualScreen && !app.dual.hubShowing.value && app.dual.secondary() != null) app.dual.openHub(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) refocus.tryEmit(Unit)
    }

    override fun onResume() {
        super.onResume()
        refocus.tryEmit(Unit)
        if (moveToBigScreen()) return
        openSecondScreen()
        vm.endSession()    // count play time for the game ECLIPSE just opened, if any
        vm.refreshApps()   // apps may have been installed or removed while ECLIPSE was in the background
    }

    /** Gamepad buttons become the keys Compose understands; shortcut buttons become [UiAction]s. */

    override fun onDestroy() {
        getSystemService(android.hardware.display.DisplayManager::class.java).unregisterDisplayListener(displayListener)
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if ((event.keyCode == KeyEvent.KEYCODE_BUTTON_L2 || event.keyCode == KeyEvent.KEYCODE_BUTTON_R2) && !synthTrigger) {
            // This pad sends real trigger buttons: from now on ignore its trigger axes, and drop the button if the axis already pressed it
            triggerKeysSeen = true
            if (android.os.SystemClock.uptimeMillis() - lastSynth < 400) return true
        }
        // Two screens and Home on top: the controller drives the bottom screen, whichever window got the button.
        if (app.dual.hubOwnsController) {
            app.dual.hub.confirmIsB = InputMap.swapConfirmBack
            if (app.dual.hub.key(event)) return true
        }
        val confirm = if (InputMap.swapConfirmBack) KeyEvent.KEYCODE_BUTTON_B else KeyEvent.KEYCODE_BUTTON_A
        // Confirm button: a tap opens, holding it opens the options menu (like a long-press on the screen)
        if (event.keyCode == confirm) {
            when {
                event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 -> { heldLong = false; handler.postDelayed(longPress, 450) }
                event.action == KeyEvent.ACTION_UP -> {
                    handler.removeCallbacks(longPress)
                    if (!heldLong) { inject(KeyEvent.KEYCODE_DPAD_CENTER) }
                }
            }
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 &&
            (event.keyCode == KeyEvent.KEYCODE_BACK || InputMap.translate(event.keyCode) == KeyEvent.KEYCODE_BACK)) {
            sounds.play(com.eclipse.launcher.core.design.UiSounds.Kind.BACK)
        }
        // On a console page, L2 / R2 flip to the previous / next console (Konsoru-style); elsewhere they jump five places
        if (app.dual.mainSystem.value != null && (event.keyCode == KeyEvent.KEYCODE_BUTTON_L2 || event.keyCode == KeyEvent.KEYCODE_BUTTON_R2)) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) actions.tryEmit(if (event.keyCode == KeyEvent.KEYCODE_BUTTON_L2) UiAction.PREV_SYSTEM else UiAction.NEXT_SYSTEM)
            return true
        }
        if (event.keyCode == KeyEvent.KEYCODE_BUTTON_L2 || event.keyCode == KeyEvent.KEYCODE_BUTTON_R2) {
            if (event.action == KeyEvent.ACTION_DOWN) repeat(5) { inject(if (event.keyCode == KeyEvent.KEYCODE_BUTTON_L2) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT) }
            return true
        }
        InputMap.translate(event.keyCode)?.let { mapped ->
            return super.dispatchKeyEvent(KeyEvent(event.downTime, event.eventTime, event.action, mapped, event.repeatCount, event.metaState, event.deviceId, event.scanCode, event.flags, event.source))
        }
        // Shortcut buttons: the focused item gets the first say (pin an app, reset art…); if it doesn't take the
        // button, it becomes a screen-wide action (item menu, swap screens, tabs…).
        val action = InputMap.action(event.keyCode)
        if (action != null) {
            // Only Y lets the selected item answer first (pin an app, dismiss a tile…); LB/RB, X, Start and the
            // sticks' clicks always reach the screen, so a focused tile can never swallow a tab switch.
            if (action == UiAction.OPTIONS && super.dispatchKeyEvent(event)) return true
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) actions.tryEmit(action)
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var heldLong = false
    private val longPress = Runnable { heldLong = true; actions.tryEmit(UiAction.OPTIONS) }

    /** Sends one press of [code] to the screen, as if it came from the D-pad. */
    private fun inject(code: Int) {
        val now = android.os.SystemClock.uptimeMillis()
        super.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0))
        super.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0))
    }

    // ---- Analog triggers: many pads (Xbox-style, some handhelds) report L2/R2 only as axes, never as buttons.
    // A pull past 60% counts as a press; pads that send real L2/R2 buttons as well are left to those.
    private var triggerKeysSeen = false
    private var synthTrigger = false
    private var lastSynth = 0L
    private var l2Down = false
    private var r2Down = false
    private fun triggers(ev: android.view.MotionEvent) {
        if (triggerKeysSeen) return
        val l = maxOf(ev.getAxisValue(android.view.MotionEvent.AXIS_LTRIGGER), ev.getAxisValue(android.view.MotionEvent.AXIS_BRAKE))
        val r = maxOf(ev.getAxisValue(android.view.MotionEvent.AXIS_RTRIGGER), ev.getAxisValue(android.view.MotionEvent.AXIS_GAS))
        val now = android.os.SystemClock.uptimeMillis()
        fun edge(down: Boolean, v: Float, code: Int): Boolean {
            val next = if (down) v > 0.3f else v > 0.6f   // a little hysteresis so a trembling finger doesn't double-press
            if (next != down) {
                synthTrigger = true
                dispatchKeyEvent(KeyEvent(now, now, if (next) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, code, 0))
                synthTrigger = false
                lastSynth = now
            }
            return next
        }
        l2Down = edge(l2Down, l, KeyEvent.KEYCODE_BUTTON_L2)
        r2Down = edge(r2Down, r, KeyEvent.KEYCODE_BUTTON_R2)
    }

    // ---- Controllers coming and going: a short notice, so it's clear the pad was seen ----
    private val padListener = object : android.hardware.input.InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(id: Int) { notice(id, "connected") }
        override fun onInputDeviceRemoved(id: Int) { padNames.remove(id)?.let { android.widget.Toast.makeText(this@MainActivity, "$it disconnected", android.widget.Toast.LENGTH_SHORT).show() } }
        override fun onInputDeviceChanged(id: Int) {}
    }
    private val padNames = mutableMapOf<Int, String>()
    private fun notice(id: Int, what: String) {
        val d = android.view.InputDevice.getDevice(id) ?: return
        val pad = d.sources and android.view.InputDevice.SOURCE_GAMEPAD == android.view.InputDevice.SOURCE_GAMEPAD
        if (!pad || d.isVirtual) return
        padNames[id] = d.name
        android.widget.Toast.makeText(this, "${d.name} $what", android.widget.Toast.LENGTH_SHORT).show()
    }
    private fun startPadWatch() {
        val im = getSystemService(android.hardware.input.InputManager::class.java)
        // Remember pads already plugged in (no notice for them), then listen for changes
        im?.inputDeviceIds?.forEach { id -> android.view.InputDevice.getDevice(id)?.takeIf { !it.isVirtual && it.sources and android.view.InputDevice.SOURCE_GAMEPAD == android.view.InputDevice.SOURCE_GAMEPAD }?.let { padNames[id] = it.name } }
        im?.registerInputDeviceListener(padListener, handler)
    }
    private fun stopPadWatch() {
        getSystemService(android.hardware.input.InputManager::class.java)?.unregisterInputDeviceListener(padListener)
        stick.stop()
        l2Down = false; r2Down = false
    }

    // ---- Sticks: the left stick moves like the D-pad and speeds up while held; the right stick scrolls fast.
    // Presses go through dispatchKeyEvent like real D-pad presses, so the stick always drives the same screen the buttons do.
    private val stick = com.eclipse.launcher.core.input.StickPad { code ->
        val now = android.os.SystemClock.uptimeMillis()
        dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0))
        dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0))
    }

    override fun dispatchGenericMotionEvent(ev: android.view.MotionEvent): Boolean {
        val joystick = ev.isFromSource(android.view.InputDevice.SOURCE_JOYSTICK) && ev.action == android.view.MotionEvent.ACTION_MOVE
        if (!joystick) return super.dispatchGenericMotionEvent(ev)
        triggers(ev)
        val (rxAxis, ryAxis) = com.eclipse.launcher.core.input.RightStick.axes(ev)
        com.eclipse.launcher.core.input.RightStick.update(rxAxis, ryAxis)
        // A D-pad that reports as a hat counts as a full push
        val hx = ev.getAxisValue(android.view.MotionEvent.AXIS_HAT_X); val hy = ev.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
        val x = if (hx != 0f) hx else ev.getAxisValue(android.view.MotionEvent.AXIS_X)
        val y = if (hy != 0f) hy else ev.getAxisValue(android.view.MotionEvent.AXIS_Y)
        // While a page shows a pointer, the right stick moves it instead of scrolling
        stick.update(x, y, if (com.eclipse.launcher.core.input.RightStick.captured > 0) 0f else ryAxis)
        return true
    }
}

// Game addresses go into screen routes as URL-safe Base64 (letters, digits, - and _ only). Plain URL-encoding broke
// because Navigation decodes route arguments itself, so content:// addresses with %3A/%2F got decoded twice and the
// artwork picker couldn't find the game.
private fun enc(s: String) = android.util.Base64.encodeToString(s.toByteArray(), android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING)
private fun dec(s: String) = runCatching { String(android.util.Base64.decode(s, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING)) }.getOrDefault(s)

/** System file pickers, owned by the activity. */
class Pickers(val folder: () -> Unit, val dataFolder: () -> Unit, val esde: () -> Unit = {}, val backup: () -> Unit, val restore: () -> Unit, val image: ((ByteArray) -> Unit) -> Unit = {})

private fun folderLabel(uri: String?): String? = uri?.let {
    runCatching { android.provider.DocumentsContract.getTreeDocumentId(android.net.Uri.parse(it)).replace("primary:", "Internal storage/").replace(":", "/") }.getOrDefault(it)
}

/** Home styles that use LB / RB for their own tabs. */
private val HOMES_WITH_TABS = setOf("eclipse", "cinema")

@Composable
private fun EclipseNav(vm: AppViewModel, boot: Boolean, actions: MutableSharedFlow<UiAction>, refocus: MutableSharedFlow<Unit>, pickers: Pickers) {
    val onPickFolder = pickers.folder
    val nav = rememberNavController()
    val context = androidx.compose.ui.platform.LocalContext.current
    val message by vm.message.collectAsState()
    var statusOpen by remember { mutableStateOf(false) }
    var startOpen by remember { mutableStateOf(false) }
    // While the Start menu or status panel is open, the controller drives it, not the bottom screen
    LaunchedEffect(startOpen, statusOpen) {
        (context.applicationContext as EclipseApp).dual.mainOverlay = startOpen || statusOpen
        if (!startOpen && !statusOpen) refocus.tryEmit(Unit)   // a panel just closed: give the selection back
    }
    // The screen remembers its last selected item; if nothing is selected (panel closed, app resumed, woke from sleep)
    // the selection comes back to that item instead of waiting for a D-pad press.
    val contentFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    var contentHasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        refocus.collect {
            kotlinx.coroutines.delay(60)   // let the closing panel leave first
            if (!contentHasFocus && !startOpen && !statusOpen) runCatching { contentFocus.requestFocus() }
        }
    }
    // The second screen asks for things here; bring ECLIPSE forward (over a game, if one is running) and go there.
    val dual = (context.applicationContext as EclipseApp).dual
    LaunchedEffect(Unit) {
        dual.events.collect { e ->
            if (e is com.eclipse.launcher.core.display.DualScreen.Event.Launch) { vm.launchUri(e.uri); return@collect }
            if (e is com.eclipse.launcher.core.display.DualScreen.Event.AddFolder) { onPickFolder(); return@collect }
            (context as? android.app.Activity)?.let { a ->
                runCatching { a.startActivity(android.content.Intent(a, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
            }
            when (e) {
                is com.eclipse.launcher.core.display.DualScreen.Event.Launch, com.eclipse.launcher.core.display.DualScreen.Event.AddFolder -> {}
                com.eclipse.launcher.core.display.DualScreen.Event.Home -> nav.navigate("home") { popUpTo("home") { inclusive = true } }
                is com.eclipse.launcher.core.display.DualScreen.Event.OpenSystem -> nav.navigate("system/${e.id}") { popUpTo("home") }
                is com.eclipse.launcher.core.display.DualScreen.Event.OpenGame -> nav.navigate("game/${enc(e.uri)}")
                is com.eclipse.launcher.core.display.DualScreen.Event.Route -> nav.navigate(e.route)
            }
        }
    }
    LaunchedEffect(Unit) {
        dual.forwardKeys.collect { e -> (context as? android.app.Activity)?.dispatchKeyEvent(e) }
    }
    LaunchedEffect(Unit) {
        actions.collect { a ->
            if (a != UiAction.PREV_SYSTEM && a != UiAction.NEXT_SYSTEM) return@collect
            val cur = dual.mainSystem.value ?: return@collect
            val ids = vm.dashboard.value?.systems?.map { it.system.id }.orEmpty()
            val i = ids.indexOf(cur); if (i < 0 || ids.size < 2) return@collect
            val next = ids[(i + (if (a == UiAction.NEXT_SYSTEM) 1 else -1) + ids.size) % ids.size]
            dual.hub.selectSystem(ids.indexOf(next))
            nav.navigate("system/$next") { popUpTo("home") }
        }
    }
    androidx.compose.runtime.DisposableEffect(nav) {
        val l = androidx.navigation.NavController.OnDestinationChangedListener { _, d, args ->
            dual.routeHome = d.route == "home"
            dual.mainSystem.value = if (d.route == "system/{id}") args?.getString("id") else null
            // Back on Home: the bottom screen goes back to the systems grid, on the console you came from
            if (d.route == "home") {
                dual.pageGame.value = null
                if (dual.hub.state.value.systemId != null) dual.hub.back()
            }
        }
        nav.addOnDestinationChangedListener(l)
        onDispose { nav.removeOnDestinationChangedListener(l) }
    }
    LaunchedEffect(message) {
        message?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show(); vm.message.value = null }
    }
    val susp = remember { vm.suspended.map { it?.first }.stateIn(vm.viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, null) }
    val dash = object : DashboardActions {
        override fun openSystem(id: String) = nav.navigate("system/$id")
        override fun openGame(uri: String) { if (uri.startsWith("app:")) vm.launchUri(uri) else nav.navigate("game/${enc(uri)}") }
        override fun launchGame(uri: String) { vm.launchUri(uri) }
        override fun openSettings() = nav.navigate("settings")
        override fun openThemeStudio() = nav.navigate("themes")
        override fun addGameFolder() = onPickFolder()
        override fun openPinApps() = nav.navigate("pinapps")
        override fun openPods() = nav.navigate("pods")
        override fun openSearch() = nav.navigate("search")
        override fun launchApp(packageName: String) = vm.launchApp(packageName)
        override fun openSystemArt() = nav.navigate("systemart")
        override fun gamesFor(systemId: String) = (context.applicationContext as EclipseApp).db.games().forSystem(systemId)
        override fun scrapeSystem(id: String) { vm.scrapeSystem(id) }
        override fun hideSystem(id: String) { vm.updateSettings { st -> st.copy(hiddenSystems = st.hiddenSystems + id) } }
        override fun toggleDockApp(packageName: String) {
            vm.updateSettings { st -> st.copy(dockApps = if (packageName in st.dockApps) st.dockApps - packageName else (st.dockApps + packageName).takeLast(8)) }
        }
        override fun reorderSystems(ids: List<String>) { vm.reorderSystems(ids) }
        override fun suspendedGame() = susp
        override fun resumeSuspended() = vm.resumeSuspended()
        override fun dismissSuspended() = vm.dismissSuspended()
        override fun updateSettings(change: (com.eclipse.launcher.core.settings.EclipseSettings) -> com.eclipse.launcher.core.settings.EclipseSettings) { vm.updateSettings(change) }
        override fun openLibrary() = nav.navigate("library/GAMES")
        override fun openStream() = nav.navigate("library/STREAM")
        override fun openEntertainment() = nav.navigate("entertainment")
        override fun toggleFavorite(uri: String, favorite: Boolean) { vm.setFavorite(uri, favorite) }
    }
    LaunchedEffect(Unit) {
        actions.collect { a ->
            val here = nav.currentDestination?.route
            when (a) {
                // START: the Cocoon-style Start menu (search, add games, presets, pods, settings)
                UiAction.MENU -> if (here?.startsWith("settings") != true) startOpen = !startOpen
                UiAction.SEARCH -> if (here != "search") nav.navigate("search")
                // X swaps the two screens on two-screen devices
                UiAction.SWAP_SCREENS -> if (dual.hubShowing.value) dual.swapRoles()
                // RB on a Home without tabs: the status panel (Homes with tabs use LB / RB for them)
                UiAction.PAGE_RIGHT -> if (here == "home" && vm.settings.value?.dashboard !in HOMES_WITH_TABS) statusOpen = !statusOpen
                else -> {}
            }
        }
    }
    // First run: setup instead of Home. People who already added folders before setup existed aren't sent there.
    val needsSetup = remember { vm.settings.value?.setupDone == false && vm.dashboard.value?.hasSources != true }
    val home = if (needsSetup) "setup" else "home"
    // Smooth screen changes: the new screen fades in and settles from slightly larger; going back reverses it.
    val reducedSetting by vm.settings.collectAsState()
    val reduced = reducedSetting?.reducedMotion == true
    val ms = if (reduced) 0 else 170
    NavHost(nav, startDestination = if (boot) "boot" else home,
        modifier = Modifier.focusRequester(contentFocus).onFocusChanged { contentHasFocus = it.hasFocus }
            .keepFocus().focusGroup(),
        enterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(ms)) + androidx.compose.animation.scaleIn(androidx.compose.animation.core.tween(ms), initialScale = 1.03f) },
        exitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(ms / 2)) },
        popEnterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(ms)) + androidx.compose.animation.scaleIn(androidx.compose.animation.core.tween(ms), initialScale = 0.97f) },
        popExitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(ms / 2)) + androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(ms / 2), targetScale = 1.03f) },
    ) {
        composable("boot") {
            var done by remember { mutableStateOf(false) }
            BootScreen { if (!done) { done = true; nav.navigate(home) { popUpTo("boot") { inclusive = true } } } }
        }
        composable("setup") {
            val s by vm.settings.collectAsState()
            val sources by remember { vm.sources() }.collectAsState(emptyList())
            val scan by vm.scan.collectAsState()
            val key by vm.hasSteamGridKey.collectAsState()
            val emus = remember(sources.size) { vm.installedEmulatorNames() }
            com.eclipse.launcher.feature.setup.SetupScreen(sources, scan, folderLabel(s?.dataFolder), emus, key,
                onAddFolder = onPickFolder, onChooseDataFolder = pickers.dataFolder, onSteamGridKey = vm::setSteamGridKey,
                onFinish = { vm.finishSetup(); nav.navigate("home") { popUpTo("setup") { inclusive = true } } })
        }
        composable("home") {
            val state by vm.dashboard.collectAsState()
            val twoScreens by dual.hubShowing.collectAsState()
            // Two screens: the top shows what's selected on the bottom screen, Cocoon-style. One screen: the home style.
            if (twoScreens) {
                val focus by dual.hub.focus.collectAsState()
                val swapped by dual.swapped.collectAsState()
                val playing by dual.nowPlaying.collectAsState()
                com.eclipse.launcher.core.display.SwapSlide(swapped, topScreen = true) { sw ->
                    if (sw) com.eclipse.launcher.feature.hub.HubScreen(state, playing, dual, onSwap = dual::swapRoles, onLaunchApp = vm::launchApp, gamesFor = vm::gamesFor)
                    else com.eclipse.launcher.feature.hub.DualShowcase(focus) { dual.hub.activate() }
                }
            } else state?.let { Dashboards.byId(it.settings.dashboard).Render(it, dash) }
        }
        composable("system/{id}") { entry ->
            val sys = SystemCatalog.byId(entry.arguments?.getString("id") ?: "") ?: return@composable
            val games by remember(sys.id) { vm.gamesFor(sys.id) }.collectAsState(emptyList())
            SystemScreen(sys, games, onPlay = vm::launch, onDetails = { dash.openGame(it.uri) },
                onFavorite = { g, fav -> vm.setFavorite(g.uri, fav) }, onBack = { nav.popBackStack() },
                intro = vm.settings.value?.let { it.systemIntros && !it.fastBoot && !it.reducedMotion } ?: false,
                introSound = vm.settings.value?.introSounds ?: false,
                onHide = { if (it.uri.startsWith("app:")) vm.setAndroidGame(it.fileName, false) else vm.setHidden(it.uri, true) },
                emulators = remember(sys.id) { vm.emulatorsFor(sys.id) },
                onLaunchWith = { g, id -> vm.launchWith(g, id) }, onSetEmulator = { g, id -> vm.setEmulator(g.uri, id) },
                onRefreshArt = { vm.refreshArt(it.uri) }, onChangeArt = { nav.navigate("art/${enc(it.uri)}") },
                consolePages = vm.settings.value?.consolePages ?: true, onFocusedGame = { dual.pageGame.value = it },
                twoScreens = dual.hubShowing.collectAsState().value, onConsoleBottom = { dual.consoleBottom.value = it })
        }
        composable("art/{uri}") { entry ->
            val uri = dec(entry.arguments?.getString("uri") ?: "")
            val game by remember(uri) { vm.game(uri) }.collectAsState(null)
            val key by vm.hasSteamGridKey.collectAsState()
            val g = game ?: return@composable
            com.eclipse.launcher.feature.game.ArtPickerScreen(g, vm.artService, key, pickers.image) { nav.popBackStack() }
        }
        composable("pods") {
            val all by remember { vm.allGames }.collectAsState(emptyList())
            com.eclipse.launcher.feature.pods.PodsScreen(all, { dash.openGame(it.uri) }, { vm.launch(it) }) { nav.popBackStack() }
        }
        composable("pinapps") {
            val d by vm.dashboard.collectAsState()
            val all = (d?.apps.orEmpty() + d?.streamApps.orEmpty() + d?.media.orEmpty().map { it.app }).distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
            com.eclipse.launcher.feature.home.PinAppsScreen(all, d?.settings?.dockApps.orEmpty(), { dash.toggleDockApp(it) }) { nav.popBackStack() }
        }
        composable("entertainment") {
            val d by vm.dashboard.collectAsState()
            com.eclipse.launcher.feature.entertainment.EntertainmentScreen(d?.media.orEmpty(), vm::launchApp) { nav.popBackStack() }
        }
        composable("library/{section}") { entry ->
            val start = runCatching { com.eclipse.launcher.feature.library.LibrarySection.valueOf(entry.arguments?.getString("section") ?: "") }
                .getOrDefault(com.eclipse.launcher.feature.library.LibrarySection.GAMES)
            val all by remember { vm.allGames }.collectAsState(emptyList())
            val d by vm.dashboard.collectAsState()
            com.eclipse.launcher.feature.library.LibraryScreen(start, all, d?.systems.orEmpty(), d?.streamApps.orEmpty(), d?.apps.orEmpty(),
                onGame = { vm.launch(it) }, onSystem = { nav.navigate("system/$it") }, onApp = vm::launchApp, onSearch = { nav.navigate("search") })
        }
        composable("game/{uri}") { entry ->
            val uri = dec(entry.arguments?.getString("uri") ?: "")
            val game by remember(uri) { vm.game(uri) }.collectAsState(null)
            val g = game ?: return@composable
            val sys = SystemCatalog.byId(g.systemId) ?: return@composable
            GameDetailScreen(g, sys, remember(sys.id) { vm.emulatorsFor(sys.id) }, remember(sys.id) { vm.emulatorSuggestions(sys.id) },
                onPlay = { vm.launch(g) }, onFavorite = { vm.setFavorite(g.uri, it) }, onEmulator = { vm.setEmulator(g.uri, it) },
                onBack = { nav.popBackStack() }, onHide = { vm.setHidden(g.uri, true); nav.popBackStack() },
                onChangeArt = { nav.navigate("art/${enc(g.uri)}") })
        }
        composable("search") {
            var q by rememberSaveable { mutableStateOf("") }
            val results by remember(q) { if (q.isBlank()) flowOf(emptyList()) else vm.search(q) }.collectAsState(emptyList())
            SearchScreen(q, results, { q = it }, { dash.openGame(it.uri) }, { nav.popBackStack() })
        }
        composable("settings") {
            val s by vm.settings.collectAsState()
            val sources by remember { vm.sources() }.collectAsState(emptyList())
            val scan by vm.scan.collectAsState()
            val dashState by vm.dashboard.collectAsState()
            val rows = remember(dashState?.systems) {
                dashState?.systems.orEmpty().filter { it.system.id !in com.eclipse.launcher.feature.AppViewModel.APP_SYSTEMS }
                    .map { com.eclipse.launcher.feature.settings.EmulatorRow(it.system, vm.emulatorsFor(it.system.id), vm.emulatorSuggestions(it.system.id)) }
            }
            val art by vm.art.collectAsState()
            val covers by vm.coverCount.collectAsState()
            val key by vm.hasSteamGridKey.collectAsState()
            val hidden by remember { vm.hiddenGames }.collectAsState(emptyList())
            val artUi = com.eclipse.launcher.feature.settings.ArtDataUi(
                status = when (val a = art) {
                    is com.eclipse.launcher.core.art.ArtState.Running -> "Looking for art: ${a.done} of ${a.total}…"
                    is com.eclipse.launcher.core.art.ArtState.Done -> "Last check: ${a.found} new of ${a.checked} looked up." + (a.error?.let { " $it" } ?: "")
                    else -> ""
                },
                coverCount = covers, hasSteamGridKey = key, dataFolderLabel = folderLabel(s?.dataFolder), hidden = hidden,
                onGetArt = vm::fetchArt, onSteamGridKey = vm::setSteamGridKey, onChooseDataFolder = pickers.dataFolder, onImportEsde = pickers.esde,
                onClearDataFolder = vm::clearDataFolder, onBackupToFolder = vm::backupToDataFolder, onBackupToFile = pickers.backup,
                onRestore = pickers.restore, onUnhide = { vm.setHidden(it, false) }, onRunSetup = { nav.navigate("setup") },
                screenScraperReady = vm.screenScraperReady.collectAsState().value,
                screenScraperBuiltIn = com.eclipse.launcher.core.art.ScreenScraper.devConfigured,
                screenScraperStatus = vm.screenScraperStatus.collectAsState().value,
                onScreenScraperDev = vm::setScreenScraperDev,
                onScreenScraperTest = vm::testScreenScraper,
                screenScraperUser = vm.screenScraperUser.collectAsState().value,
                onScreenScraperLogin = vm::setScreenScraperLogin,
            )
            val picker by vm.appPicker.collectAsState()
            val activity = context as android.app.Activity
            val displayUi = com.eclipse.launcher.feature.settings.DisplayUi(
                lines = dual.displays().map(dual::describe),
                second = dual.secondary()?.let(dual::describe),
                hubShowing = dual.hubShowing.collectAsState().value,
                onOpen = { dual.openHub(activity)?.let { vm.message.value = it } },
                onSwap = { dual.swapRoles() },
                onMove = { dual.swap(activity, dual.displayIdOf(activity))?.let { vm.message.value = it } },
                onMakeHome = { (activity as? MainActivity)?.requestHomeRole(force = true) },
            )
            s?.let { SettingsScreen(it, sources, scan, vm::updateSettings, onPickFolder, vm::removeSource, vm::rescan, { nav.navigate("themes") }, { nav.popBackStack() }, rows, artUi, displayUi = displayUi,
                androidApps = picker.first, androidGames = picker.second, onAndroidGame = vm::setAndroidGame) }
        }
        composable("themes") {
            val s by vm.settings.collectAsState()
            val ctx = androidx.compose.ui.platform.LocalContext.current
            s?.let { ThemeStudioScreen(it, vm::updateSettings, { nav.popBackStack() }, onPickWallpaper = {
                pickers.image { bytes ->
                    com.eclipse.launcher.feature.dashboard.Wallpapers.file(ctx).writeBytes(bytes)
                    vm.updateSettings { st -> st.copy(wallpaper = "custom") }
                }
            }, onSystemArt = { nav.navigate("systemart") }) }
        }
        composable("systemart") {
            val d by vm.dashboard.collectAsState()
            com.eclipse.launcher.feature.settings.SystemArtScreen(d?.systems ?: emptyList(), { cb -> pickers.image(cb) }, { nav.popBackStack() })
        }
    }
    val dashForStatus by vm.dashboard.collectAsState()
    com.eclipse.launcher.feature.home.StatusPanel(statusOpen, dashForStatus) { statusOpen = false }
    if (startOpen) vm.settings.collectAsState().value?.let { st ->
        com.eclipse.launcher.feature.start.StartMenu(st, com.eclipse.launcher.feature.start.StartMenuActions(
            search = { nav.navigate("search") }, addGames = { dash.addGameFolder() }, pods = { nav.navigate("pods") },
            themes = { nav.navigate("themes") }, settings = { nav.navigate("settings") }, change = vm::updateSettings,
            status = { statusOpen = true },
        )) { startOpen = false }
    }
    // The guide: a tip from the mascot the first time each screen opens
    val backEntry by nav.currentBackStackEntryAsState()
    val guideOn = vm.settings.collectAsState().value?.guide == true
    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().padding(bottom = 46.dp), contentAlignment = androidx.compose.ui.Alignment.BottomEnd) {
        com.eclipse.launcher.feature.guide.GuideOverlay(backEntry?.destination?.route, dual.hubShowing.collectAsState().value, guideOn)
    }
}


@androidx.compose.runtime.Composable
private fun HomeAskCard(onYes: () -> Unit, onLater: () -> Unit, onNever: () -> Unit) {
    val c = com.eclipse.launcher.core.design.Eclipse.colors
    val first = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { first.grab() }
    androidx.compose.foundation.layout.Box(
        androidx.compose.ui.Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.6f)),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        androidx.compose.foundation.layout.Column(
            androidx.compose.ui.Modifier.widthIn(max = 520.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
                .background(c.surface).padding(26.dp),
        ) {
            androidx.compose.material3.Text("Make ECLIPSE your home screen?", style = androidx.compose.material3.MaterialTheme.typography.headlineSmall, color = c.text)
            androidx.compose.material3.Text("The Home button will open ECLIPSE, and it starts when your handheld turns on. You can change this any time in Settings → Display.",
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.textDim, modifier = androidx.compose.ui.Modifier.padding(top = 8.dp, bottom = 18.dp))
            androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                com.eclipse.launcher.core.design.ActionPill("Set as home", onYes, androidx.compose.ui.Modifier.focusRequester(first), primary = true)
                com.eclipse.launcher.core.design.ActionPill("Not now", onLater)
                com.eclipse.launcher.core.design.ActionPill("Don't ask again", onNever)
            }
        }
    }
}
