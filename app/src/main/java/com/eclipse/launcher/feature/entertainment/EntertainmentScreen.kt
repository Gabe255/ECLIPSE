package com.eclipse.launcher.feature.entertainment

import com.eclipse.launcher.core.design.grab
import com.eclipse.launcher.core.design.keepFocus
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.eclipse.launcher.core.apps.MediaApp
import com.eclipse.launcher.core.apps.MediaKind
import com.eclipse.launcher.core.design.ActionPill
import com.eclipse.launcher.core.design.HintBar
import com.eclipse.launcher.core.design.StatusCluster
import com.eclipse.launcher.core.design.Tile
import com.eclipse.launcher.core.input.LocalUiActions
import com.eclipse.launcher.core.input.UiAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** An app's look: its TV banner if it has one, its icon, and a colour taken from the icon for the card behind it. */
private class AppArt(val banner: ImageBitmap?, val icon: ImageBitmap?, val color: Color)

@Composable
private fun rememberArt(pkg: String): AppArt? {
    val ctx = LocalContext.current
    val art by produceState<AppArt?>(null, pkg) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val pm = ctx.packageManager
                val banner = runCatching { pm.getApplicationBanner(pkg)?.toBitmap(640, 360) }.getOrNull()
                val icon = pm.getApplicationIcon(pkg).toBitmap(192, 192, Bitmap.Config.ARGB_8888)
                AppArt(banner?.asImageBitmap(), icon.asImageBitmap(), dominant(icon))
            }.getOrNull()
        }
    }
    return art
}

/** Average colour of an icon's solid, non-white, non-black pixels, darkened a little for white text. */
private fun dominant(b: Bitmap): Color {
    var r = 0L; var g = 0L; var bl = 0L; var n = 0L
    for (y in 0 until b.height step 6) for (x in 0 until b.width step 6) {
        val p = b.getPixel(x, y)
        if ((p ushr 24) < 200) continue
        val pr = (p shr 16) and 255; val pg = (p shr 8) and 255; val pb = p and 255
        val max = maxOf(pr, pg, pb); val min = minOf(pr, pg, pb)
        if (max > 235 && min > 220 || max < 25) continue
        r += pr; g += pg; bl += pb; n++
    }
    if (n == 0L) return Color(0xFF2A2F3A)
    return lerp(Color(r / n / 255f, g / n / 255f, bl / n / 255f), Color.Black, 0.25f)
}

/**
 * Entertainment, in the spirit of a TV streaming home: tabs on top, a big featured area for the focused app, and rows
 * of wide app cards. ECLIPSE only opens these apps; they don't share what you're watching, so there are no show rows.
 */
@Composable
fun EntertainmentScreen(media: List<MediaApp>, onOpen: (String) -> Unit, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(0) }
    val tabs = listOf<MediaKind?>(null) + MediaKind.entries.filter { k -> media.any { it.kind == k } }
    val ui = LocalUiActions.current
    LaunchedEffect(ui, tabs.size) {
        ui.collect { when (it) { UiAction.PAGE_LEFT -> tab = (tab + tabs.size - 1) % tabs.size; UiAction.PAGE_RIGHT -> tab = (tab + 1) % tabs.size; else -> {} } }
    }
    val kind = tabs.getOrNull(tab)
    val shown = if (kind == null) media else media.filter { it.kind == kind }
    var focused by remember { mutableStateOf(shown.firstOrNull()) }
    val f = focused?.takeIf { it in shown } ?: shown.firstOrNull()
    val bg = Color(0xFF0B0E14)
    Box(Modifier.fillMaxSize().background(bg)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(start = 40.dp, end = 32.dp, top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Entertainment", style = MaterialTheme.typography.titleLarge, color = Color.White, modifier = Modifier.padding(end = 28.dp))
                tabs.forEachIndexed { i, k ->
                    val sel = i == tab
                    Text(k?.title ?: "All", style = MaterialTheme.typography.titleMedium, color = if (sel) Color.White else Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.padding(end = 6.dp).clip(RoundedCornerShape(50)).background(if (sel) Color.White.copy(alpha = 0.16f) else Color.Transparent).padding(horizontal = 14.dp, vertical = 6.dp))
                }
                Spacer(Modifier.weight(1f))
                StatusCluster()
            }
            if (shown.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth().padding(40.dp), contentAlignment = Alignment.CenterStart) {
                    Text("No watching or music apps found. Install the ones you use (YouTube, Netflix, Prime Video, Disney+, Spotify…) and they show up here automatically.",
                        style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.75f), modifier = Modifier.widthIn(max = 640.dp))
                }
            } else {
                Featured(f, onOpen, Modifier.fillMaxWidth().height(250.dp).padding(horizontal = 36.dp, vertical = 14.dp))
                val first = remember(tab) { FocusRequester() }
                LaunchedEffect(tab) { first.grab() }
                val groups = if (kind == null) MediaKind.entries.mapNotNull { k -> media.filter { it.kind == k }.takeIf { it.isNotEmpty() }?.let { k to it } } else listOf(kind to shown)
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(groups, key = { _, g -> g.first.name }) { gi, (k, apps) ->
                        Text(if (kind == null) k.title else "${apps.size} apps", style = MaterialTheme.typography.titleMedium, color = Color.White, modifier = Modifier.padding(start = 42.dp, bottom = 6.dp))
                        LazyRow(Modifier.keepFocus(), contentPadding = PaddingValues(horizontal = 36.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(apps, key = { _, a -> a.app.packageName }) { i, a ->
                                AppCard(a, { onOpen(a.app.packageName) }, { focused = a }, if (gi == 0 && i == 0) Modifier.focusRequester(first) else Modifier)
                            }
                        }
                    }
                }
            }
            HintBar(left = listOf("A" to "Open", "B" to "Back"), right = listOf("LB RB" to "Category"))
        }
    }
}

@Composable
private fun Featured(app: MediaApp?, onOpen: (String) -> Unit, modifier: Modifier) {
    AnimatedContent(app, contentKey = { it?.app?.packageName }, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) }, label = "feat", modifier = modifier) { app ->
        if (app == null) return@AnimatedContent
        val art = rememberArt(app.app.packageName)
        val col = art?.color ?: Color(0xFF2A2F3A)
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(Brush.horizontalGradient(listOf(lerp(col, Color.Black, 0.55f), col)))) {
            art?.banner?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxHeight().widthIn(max = 520.dp).align(Alignment.CenterEnd)) }
                ?: art?.icon?.let { Image(it, null, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 70.dp).size(150.dp).clip(RoundedCornerShape(28.dp))) }
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.55f), 0.6f to Color.Transparent)))
            Column(Modifier.align(Alignment.CenterStart).padding(start = 30.dp)) {
                Text(app.kind.title.uppercase(), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.75f))
                Text(app.app.label, style = MaterialTheme.typography.displayMedium.copy(fontSize = 40.sp), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(12.dp))
                ActionPill("Open", { onOpen(app.app.packageName) }, button = "A", primary = true)
            }
        }
    }
}

@Composable
private fun AppCard(a: MediaApp, onClick: () -> Unit, onFocus: () -> Unit, modifier: Modifier) {
    val art = rememberArt(a.app.packageName)
    Tile(onClick, modifier.size(width = 212.dp, height = 120.dp), radius = 10.dp, gap = 3.dp, lift = 1.05f, onFocused = onFocus) {
        Box(Modifier.fillMaxSize().background(art?.color ?: Color(0xFF232836)), contentAlignment = Alignment.Center) {
            when {
                art?.banner != null -> Image(art.banner, a.app.label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                art?.icon != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(art.icon, null, modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)))
                    Text(a.app.label, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp, start = 8.dp, end = 8.dp))
                }
                else -> Text(a.app.label, style = MaterialTheme.typography.titleMedium, color = Color.White)
            }
        }
    }
}
