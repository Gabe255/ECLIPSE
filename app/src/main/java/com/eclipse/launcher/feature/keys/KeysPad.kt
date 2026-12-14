package com.eclipse.launcher.feature.keys

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.EclipseButton
import com.eclipse.launcher.core.design.FocusCard

/**
 * Keys: a trackpad and keyboard for the main screen, meant for the bottom screen of a two-screen handheld
 * (Windows games in Winlator, apps that want a mouse, typing into text boxes).
 */
@Composable
fun KeysPad(modifier: Modifier = Modifier) {
    val c = Eclipse.colors
    val ctx = LocalContext.current
    val on by KeysService.on.collectAsState()
    val padDisplay = LocalView.current.display?.displayId ?: 0
    DisposableEffect(on, padDisplay) {
        if (on) KeysService.instance?.attach(padDisplay)
        onDispose { KeysService.instance?.hideCursor() }
    }
    if (!on) {
        Column(modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Keys: trackpad and keyboard", style = MaterialTheme.typography.titleLarge, color = c.text)
            Text("Turn on \"ECLIPSE Keys\" in Android's accessibility settings. It lets this pad move a pointer, tap, scroll and type on your main screen. It only acts when you use the pad, and it doesn't read or save what's on your screen.",
                style = MaterialTheme.typography.bodyMedium, color = c.textDim, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 12.dp))
            EclipseButton("Open accessibility settings", { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }, primary = true)
        }
        return
    }
    var shift by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    val svc = { KeysService.instance }
    fun typed(ok: Boolean?) { note = if (ok == false) "Nothing on the main screen takes text right now. Tap a text box first." else null }

    Column(modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            // Trackpad: drag moves, tap clicks, long-press holds, two-finger-free scroll strip on the right
            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.textFaint.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                .pointerInput(Unit) { detectDragGestures { ch, d -> ch.consume(); svc()?.move(d.x * 1.6f, d.y * 1.6f) } }
                .pointerInput(Unit) { detectTapGestures(onTap = { svc()?.tap() }, onLongPress = { svc()?.tap(long = true) }) },
                contentAlignment = Alignment.Center) {
                Text("Trackpad  ·  drag to move  ·  tap to click  ·  hold to long-press", style = MaterialTheme.typography.labelMedium, color = c.textFaint)
            }
            Box(Modifier.width(54.dp).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(c.surface)
                .pointerInput(Unit) { detectDragGestures { ch, d -> ch.consume(); svc()?.scroll(d.y * 3f) } }, contentAlignment = Alignment.Center) {
                Text("⇕", style = MaterialTheme.typography.titleLarge, color = c.textDim)
            }
        }
        note?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = c.accent) }
        val rows = listOf("1234567890", "qwertyuiop", "asdfghjkl", "zxcvbnm")
        for ((i, r) in rows.withIndex()) Row(Modifier.fillMaxWidth().height(40.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (i == 3) Key("⇧", 1.4f, on = shift) { shift = !shift }
            for (ch in r) { val s = if (shift) ch.uppercase() else ch.toString(); Key(s) { typed(svc()?.type(s)); if (shift) shift = false } }
            if (i == 3) Key("⌫", 1.4f) { typed(svc()?.backspace()) }
        }
        Row(Modifier.fillMaxWidth().height(40.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Key("Back", 1.3f) { svc()?.back() }
            Key("Home", 1.3f) { svc()?.home() }
            Key(",") { typed(svc()?.type(",")) }
            Key("space", 4f) { typed(svc()?.type(" ")) }
            Key(".") { typed(svc()?.type(".")) }
            Key("Apps", 1.3f) { svc()?.recents() }
            Key("Enter", 1.6f) { typed(svc()?.enter()) }
        }
    }
}

@Composable
private fun RowScope.Key(label: String, weight: Float = 1f, on: Boolean = false, onClick: () -> Unit) {
    val c = Eclipse.colors
    FocusCard(onClick = onClick, modifier = Modifier.weight(weight).fillMaxHeight()) { f ->
        Box(Modifier.fillMaxSize().background(if (on) c.accent.copy(alpha = 0.35f) else androidx.compose.ui.graphics.Color.Transparent), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = if (f) c.accent else c.text, maxLines = 1)
        }
    }
}
