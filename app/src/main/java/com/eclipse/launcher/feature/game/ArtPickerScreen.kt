package com.eclipse.launcher.feature.game

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.focus.onFocusChanged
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.eclipse.launcher.core.art.CoverArt
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.HintBar
import com.eclipse.launcher.core.input.LocalUiActions
import com.eclipse.launcher.core.design.Tile
import com.eclipse.launcher.core.input.UiAction
import kotlinx.coroutines.launch
import java.io.File

/**
 * Pick a game's cover, background or logo by eye, like other frontends' artwork managers: every picture
 * libretro-thumbnails and SteamGridDB have for it, a picture from the device, or none.
 */
@Composable
fun ArtPickerScreen(
    game: GameEntity,
    art: CoverArt,
    hasKey: Boolean,
    onPickImage: ((ByteArray) -> Unit) -> Unit,
    onBack: () -> Unit,
) {
    val c = Eclipse.colors
    val kinds = CoverArt.Kind.entries
    var tab by remember { mutableStateOf(0) }
    val kind = kinds[tab]
    var choices by remember(tab) { mutableStateOf<List<CoverArt.Choice>?>(null) }
    var message by remember(tab) { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(tab) {
        art.choices(game, kind).onSuccess { choices = it }.onFailure { choices = emptyList(); message = it.message ?: "Couldn't reach the art servers." }
    }
    val ui = LocalUiActions.current
    LaunchedEffect(ui) {
        ui.collect {
            when (it) {
                UiAction.PAGE_LEFT -> tab = (tab + kinds.size - 1) % kinds.size
                UiAction.PAGE_RIGHT -> tab = (tab + 1) % kinds.size
                else -> {}
            }
        }
    }
    fun done(r: Result<Unit>) { busy = false; r.onSuccess { message = "Saved." }.onFailure { message = it.message ?: "That didn't work." } }
    val current = when (kind) { CoverArt.Kind.COVER -> game.coverPath; CoverArt.Kind.HERO -> game.heroPath; CoverArt.Kind.LOGO -> game.logoPath }
    Column(Modifier.fillMaxSize().background(c.space)) {
        Row(Modifier.fillMaxWidth().padding(start = 40.dp, end = 40.dp, top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("ARTWORK", style = MaterialTheme.typography.labelMedium, color = c.textDim)
                Text(game.title, style = MaterialTheme.typography.headlineMedium, color = c.text, maxLines = 1)
            }
            for ((i, k) in kinds.withIndex()) {
                Text(k.label, style = MaterialTheme.typography.titleMedium, color = if (i == tab) c.text else c.textFaint,
                    modifier = Modifier.padding(start = 22.dp).let { m -> if (i == tab) m.background(c.accentSoft, androidx.compose.foundation.shape.RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 6.dp) else m.padding(horizontal = 12.dp, vertical = 6.dp) })
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            val first = remember { FocusRequester() }
            LaunchedEffect(tab) { runCatching { first.requestFocus() } }
            SmallAction("From device", Modifier.focusRequester(first)) {
                onPickImage { bytes -> busy = true; scope.launch { done(art.applyBytes(game, kind, bytes)) } }
            }
            if (current != null) SmallAction("Remove") { scope.launch { art.clear(game, kind); message = "Removed." } }
            Spacer(Modifier.width(16.dp))
            Text(
                when {
                    busy -> "Downloading…"
                    message != null -> message!!
                    choices == null -> "Looking for pictures…"
                    choices!!.isEmpty() && !hasKey -> "Nothing found. Add a free SteamGridDB key in Settings → Art & data for many more choices."
                    choices!!.isEmpty() -> "Nothing found for this game. You can still use a picture from the device."
                    else -> "${choices!!.size} found. Pick one."
                },
                style = MaterialTheme.typography.bodyMedium, color = c.textDim, maxLines = 2,
            )
        }
        val list = choices.orEmpty()
        val ratio = when (kind) { CoverArt.Kind.COVER -> 0.7f; CoverArt.Kind.HERO -> 1.9f; CoverArt.Kind.LOGO -> 2.4f }
        var preview by remember(tab) { mutableStateOf<String?>(null) }
        Row(Modifier.weight(1f).fillMaxWidth()) {
            LazyVerticalGrid(
                GridCells.Adaptive(if (kind == CoverArt.Kind.COVER) 110.dp else 200.dp), Modifier.weight(0.55f).fillMaxHeight(),
                contentPadding = PaddingValues(start = 34.dp, end = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(list, key = { _, ch -> ch.full }) { _, ch ->
                    Tile({ busy = true; scope.launch { done(art.apply(game, kind, ch)) } },
                        Modifier.aspectRatio(ratio).onFocusChanged { if (it.isFocused) preview = ch.thumb }, radius = 10.dp) {
                        Box(Modifier.fillMaxSize().background(if (kind == CoverArt.Kind.LOGO) Color(0xFF2A2D3A) else c.surface)) {
                            AsyncImage(ch.thumb, null, contentScale = if (kind == CoverArt.Kind.LOGO) ContentScale.Fit else ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().padding(if (kind == CoverArt.Kind.LOGO) 10.dp else 0.dp))
                            Text(ch.source, style = MaterialTheme.typography.labelSmall, color = Color.White,
                                modifier = Modifier.align(Alignment.BottomEnd).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }
                }
            }
            Preview(game, kind, preview, Modifier.weight(0.45f).fillMaxHeight().padding(end = 34.dp, bottom = 12.dp))
        }
        HintBar(left = listOf("A" to "Use this", "B" to "Back", "↕↔" to "Preview"), right = listOf("LB" to "Cover · Background · Logo"))
    }
}

@Composable
private fun SmallAction(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = Eclipse.colors
    Tile(onClick, modifier.padding(end = 8.dp).height(40.dp), radius = 12.dp, gap = 2.dp, lift = 1f) { f ->
        Text(label, style = MaterialTheme.typography.labelLarge, color = c.text,
            modifier = Modifier.background(if (f) c.accentSoft else c.surfaceHigh).padding(horizontal = 14.dp, vertical = 10.dp))
    }
}


/**
 * How the game will look with the picture you're on, before you use it: the background with the logo on top
 * (like Home and the game page), and the cover as a library tile. Pictures not being changed stay as they are now.
 */
@Composable
private fun Preview(game: GameEntity, kind: CoverArt.Kind, candidate: String?, modifier: Modifier) {
    val c = Eclipse.colors
    fun pick(k: CoverArt.Kind, now: String?): Any? = if (kind == k && candidate != null) candidate else now?.let { File(it) }
    val hero = pick(CoverArt.Kind.HERO, game.heroPath)
    val cover = pick(CoverArt.Kind.COVER, game.coverPath)
    val logo = pick(CoverArt.Kind.LOGO, game.logoPath)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (candidate == null) "PREVIEW · move over a picture" else "PREVIEW", style = MaterialTheme.typography.labelMedium, color = c.textDim)
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).background(c.surface)) {
            androidx.compose.animation.Crossfade(hero ?: cover, animationSpec = androidx.compose.animation.core.tween(180), label = "pv") { m ->
                if (m != null) AsyncImage(m, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f)))))
            Box(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
                if (logo != null) AsyncImage(logo, game.title, contentScale = ContentScale.Fit, alignment = Alignment.BottomStart, modifier = Modifier.height(56.dp).width(200.dp))
                else Text(game.title, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 2)
            }
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.width(96.dp).aspectRatio(0.7f).clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp)).background(c.surfaceHigh)) {
                androidx.compose.animation.Crossfade(cover, animationSpec = androidx.compose.animation.core.tween(180), label = "pc") { m ->
                    if (m != null) AsyncImage(m, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else Text(game.title, style = MaterialTheme.typography.labelLarge, color = c.textDim, modifier = Modifier.padding(8.dp))
                }
            }
            Column {
                Text("Library tile", style = MaterialTheme.typography.labelLarge, color = c.text)
                Text("Background and logo show on Home, the game page and the top screen.", style = MaterialTheme.typography.bodySmall, color = c.textDim)
            }
        }
    }
}
