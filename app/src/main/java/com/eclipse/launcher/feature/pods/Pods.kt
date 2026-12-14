package com.eclipse.launcher.feature.pods

import android.Manifest
import android.content.ContentUris
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.eclipse.launcher.core.achievements.RetroAchievements
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.EclipseButton
import com.eclipse.launcher.core.design.FocusCard
import com.eclipse.launcher.core.design.GameCover
import com.eclipse.launcher.core.design.LocalCrowned
import com.eclipse.launcher.core.library.SystemCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class PodInfo(val id: String, val glyph: String, val name: String, val blurb: String)

private val PODS = listOf(
    PodInfo("log", "◷", "Journal", "Your play time: most played, by system, recently played"),
    PodInfo("picnic", "▣", "Gallery", "Your emulator screenshots, sorted by game"),
    PodInfo("roulette", "⟳", "Spin", "Can't pick? Spin for a random game"),
    PodInfo("shelf", "♛", "Trophies", "Completed games and your backlog"),
    PodInfo("keys", "⌨", "Keys", "Trackpad and keyboard for the main screen (best on the bottom screen)"),
)

/** Pods: little apps inside ECLIPSE, like Cocoon's. Everything uses only data ECLIPSE really has. */
@Composable
fun PodsScreen(games: List<GameEntity>, onOpenGame: (GameEntity) -> Unit, onLaunch: (GameEntity) -> Unit = onOpenGame, onBack: () -> Unit) {
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    when (open) {
        "log" -> LogPod(games, onOpenGame) { open = null }
        "picnic" -> PicnicPod(games, onOpenGame) { open = null }
        "roulette" -> RoulettePod(games, onOpenGame, onLaunch) { open = null }
        "shelf" -> ShelfPod(games, onOpenGame) { open = null }
        "keys" -> PodFrame("Keys", "Trackpad and keyboard for the other screen.  B back", { open = null }) { com.eclipse.launcher.feature.keys.KeysPad() }
        else -> PodShelf({ open = it }, onBack)
    }
}

@Composable
private fun PodShelf(onOpen: (String) -> Unit, onBack: () -> Unit) {
    val c = Eclipse.colors
    BackHandler(onBack = onBack)
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    Column(Modifier.fillMaxSize().background(c.space).padding(horizontal = 40.dp, vertical = 24.dp)) {
        Text("Orbit", style = MaterialTheme.typography.headlineMedium, color = c.text)
        Text("Little apps inside ECLIPSE.  A open  ·  B back", style = MaterialTheme.typography.labelLarge, color = c.textFaint)
        Spacer(Modifier.height(18.dp))
        LazyVerticalGrid(GridCells.Adaptive(230.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            items(PODS.size) { i ->
                val p = PODS[i]
                FocusCard(onClick = { onOpen(p.id) }, modifier = (if (i == 0) Modifier.focusRequester(first) else Modifier).fillMaxWidth().height(150.dp)) { f ->
                    Column(Modifier.fillMaxSize().padding(18.dp)) {
                        Text(p.glyph, style = MaterialTheme.typography.displaySmall, color = if (f) c.accent else c.textDim)
                        Spacer(Modifier.weight(1f))
                        Text(p.name, style = MaterialTheme.typography.titleLarge, color = c.text)
                        Text(p.blurb, style = MaterialTheme.typography.bodySmall, color = c.textDim, maxLines = 2)
                    }
                }
            }
        }
    }
}

@Composable
private fun PodFrame(title: String, sub: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    val c = Eclipse.colors
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(c.space).padding(horizontal = 40.dp, vertical = 24.dp)) {
        Text("ORBIT", style = MaterialTheme.typography.labelMedium, color = c.textDim)
        Text(title, style = MaterialTheme.typography.headlineMedium, color = c.text)
        Text(sub, style = MaterialTheme.typography.labelLarge, color = c.textFaint, modifier = Modifier.padding(bottom = 14.dp))
        content()
    }
}

/** Picnic: screenshots from your emulators (found through Android's photo library), grouped by the game they belong to. */
@Composable
private fun PicnicPod(games: List<GameEntity>, onOpenGame: (GameEntity) -> Unit, onBack: () -> Unit) {
    val c = Eclipse.colors
    val ctx = LocalContext.current
    val perm = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, perm) == PackageManager.PERMISSION_GRANTED) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    var groups by remember { mutableStateOf<List<Pair<GameEntity?, List<android.net.Uri>>>?>(null) }
    var big by remember { mutableStateOf<android.net.Uri?>(null) }
    LaunchedEffect(granted, games) { if (granted) groups = withContext(Dispatchers.IO) { findShots(ctx, games) } }
    PodFrame("Gallery", "Screenshots sorted by game.  A view  ·  B back", { if (big != null) big = null else onBack() }) {
        when {
            !granted -> Column {
                Text("Gallery looks through your photos for emulator screenshots (RetroArch, Dolphin, PPSSPP and others). Android asks you first; nothing leaves the device.",
                    style = MaterialTheme.typography.bodyLarge, color = c.textDim)
                Spacer(Modifier.height(12.dp))
                EclipseButton("Allow photo access", { ask.launch(perm) }, primary = true)
            }
            groups == null -> Text("Looking for screenshots…", color = c.textDim)
            groups!!.isEmpty() -> Text("No emulator screenshots found yet. Take one in your emulator and it shows up here.", color = c.textDim)
            big != null -> Box(Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(Color.Black)) {
                AsyncImage(big, null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            }
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                items(groups!!, key = { it.first?.uri ?: "other" }) { (g, shots) ->
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(g?.title ?: "Other screenshots", style = MaterialTheme.typography.titleMedium, color = c.text)
                            Text("  ·  ${shots.size}", style = MaterialTheme.typography.labelLarge, color = c.textDim)
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                            items(shots, key = { it.toString() }) { u ->
                                FocusCard(onClick = { big = u }, modifier = Modifier.height(110.dp).aspectRatio(16f / 9f), shape = RoundedCornerShape(10.dp)) {
                                    AsyncImage(u, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val SHOT_FOLDERS = listOf("retroarch", "screenshot", "dolphin", "ppsspp", "duckstation", "aethersx2", "nethersx2", "melonds", "azahar",
    "citra", "lime3ds", "yuzu", "eden", "citron", "sudachi", "vita3k", "flycast", "redream", "mupen", "drastic", "mgba", "snes9x", "cemu", "winlator", "screenshots")

private fun findShots(ctx: android.content.Context, games: List<GameEntity>): List<Pair<GameEntity?, List<android.net.Uri>>> {
    val keys = games.filter { !it.uri.startsWith("app:") }.map { it to RetroAchievements.norm(it.title) }.filter { it.second.length >= 3 }.sortedByDescending { it.second.length }
    val found = mutableMapOf<GameEntity?, MutableList<android.net.Uri>>()
    val proj = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME, MediaStore.Images.Media.RELATIVE_PATH)
    ctx.contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, proj, null, null, "${MediaStore.Images.Media.DATE_ADDED} DESC")?.use { cur ->
        var n = 0
        while (cur.moveToNext() && n < 3000) {
            n++
            val path = (cur.getString(2) ?: "").lowercase()
            val name = cur.getString(1) ?: ""
            if (SHOT_FOLDERS.none { it in path }) continue
            val key = RetroAchievements.norm(name.substringBeforeLast('.') + " " + path.replace('/', ' '))
            val g = keys.firstOrNull { (_, k) -> " $k " in " $key " }?.first
            found.getOrPut(g) { mutableListOf() } += ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cur.getLong(0))
        }
    }
    return found.entries.sortedWith(compareBy<Map.Entry<GameEntity?, MutableList<android.net.Uri>>> { it.key == null }.thenByDescending { it.value.size })
        .map { it.key to it.value.take(60) }
}

/** Roulette: spin through your games and land on one at random. */
@Composable
private fun RoulettePod(games: List<GameEntity>, onOpenGame: (GameEntity) -> Unit, onLaunch: (GameEntity) -> Unit, onBack: () -> Unit) {
    val c = Eclipse.colors
    val pool = remember(games) { games.filter { !it.hidden } }
    var pick by remember { mutableStateOf<GameEntity?>(null) }
    var unplayedOnly by remember { mutableStateOf(false) }
    val spin = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    fun go() = scope.launch {
        val from = if (unplayedOnly) pool.filter { it.launchCount == 0 }.ifEmpty { pool } else pool
        if (from.isEmpty()) return@launch
        repeat(14) { i -> pick = from.random(); spin.snapTo(0f); spin.animateTo(1f, tween(40 + i * 12)) }
    }
    PodFrame("Spin", "A spin  ·  B back", onBack) {
        if (pool.isEmpty()) { Text("Add some games first.", color = c.textDim); return@PodFrame }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = 200.dp, height = 270.dp).graphicsLayer { rotationY = (1f - spin.value) * 25f }.clip(RoundedCornerShape(14.dp)).background(c.surface)) {
                pick?.let { GameCover(it, SystemCatalog.byId(it.systemId), Modifier.fillMaxSize()) }
                    ?: Text("?", style = MaterialTheme.typography.displayLarge, color = c.textDim, modifier = Modifier.align(Alignment.Center))
            }
            Spacer(Modifier.width(30.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                pick?.let {
                    Text(it.title, style = MaterialTheme.typography.headlineMedium, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(SystemCatalog.byId(it.systemId)?.name ?: "", color = c.textDim)
                }
                val first = remember { FocusRequester() }
                LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
                EclipseButton("⟳  Spin", { go() }, Modifier.focusRequester(first), primary = true)
                EclipseButton(if (unplayedOnly) "✓ Only games I haven't played" else "Only games I haven't played", { unplayedOnly = !unplayedOnly })
                pick?.let { g ->
                    EclipseButton("▶  Play it", { onLaunch(g) })
                    EclipseButton("Details", { onOpenGame(g) })
                }
            }
        }
    }
}

/** Shelf: games with a crown (completed or mastered), and a backlog of games you haven't started. */
@Composable
private fun ShelfPod(games: List<GameEntity>, onOpenGame: (GameEntity) -> Unit, onBack: () -> Unit) {
    val c = Eclipse.colors
    val crowned = LocalCrowned.current
    val done = remember(games, crowned) { games.filter { it.uri in crowned } }
    val started = remember(games, crowned) { games.filter { it.launchCount > 0 && it.uri !in crowned }.sortedByDescending { it.lastPlayedAt ?: 0 } }
    val backlog = remember(games) { games.filter { it.launchCount == 0 && !it.hidden && it.favorite } + games.filter { it.launchCount == 0 && !it.hidden && !it.favorite }.take(40) }
    PodFrame("Trophies", "${done.size} completed  ·  ${started.size} in progress  ·  A open  ·  B back", onBack) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            for ((label, list) in listOf("♛ Completed" to done, "In progress" to started, "Backlog (favorites first)" to backlog)) {
                item {
                    Text(label, style = MaterialTheme.typography.titleMedium, color = c.text)
                    if (list.isEmpty()) Text(if (label.startsWith("♛")) "Mark a game as completed in its Achievements tab, or master it on RetroAchievements." else "Nothing here yet.",
                        style = MaterialTheme.typography.bodyMedium, color = c.textDim)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                        items(list, key = { it.uri }) { g ->
                            FocusCard(onClick = { onOpenGame(g) }, modifier = Modifier.size(width = 110.dp, height = 150.dp), shape = RoundedCornerShape(10.dp)) {
                                GameCover(g, SystemCatalog.byId(g.systemId), Modifier.fillMaxSize(), titleSize = androidx.compose.ui.unit.TextUnit(12f, androidx.compose.ui.unit.TextUnitType.Sp))
                            }
                        }
                    }
                }
            }
        }
    }
}
