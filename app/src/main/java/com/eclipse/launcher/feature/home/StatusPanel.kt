package com.eclipse.launcher.feature.home

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.playTimeText
import com.eclipse.launcher.feature.dashboard.DashboardState
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

/** What the status panel reads from the device. Everything here is real; anything Android won't say is left out. */
private data class DeviceStatus(
    val battery: Int?, val charging: Boolean, val tempC: Float?,
    val freeGb: Double, val totalGb: Double, val online: Boolean?,
)

private fun readStatus(ctx: Context): DeviceStatus {
    val b = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = b?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = b?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    val status = b?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val temp = b?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
    val fs = android.os.StatFs(android.os.Environment.getExternalStorageDirectory().path)
    val online = runCatching {
        val cm = ctx.getSystemService(android.net.ConnectivityManager::class.java)
        cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }.getOrNull()
    return DeviceStatus(
        battery = if (level >= 0 && scale > 0) level * 100 / scale else null,
        charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
        tempC = if (temp != Int.MIN_VALUE) temp / 10f else null,
        freeGb = fs.availableBytes / 1e9, totalGb = fs.totalBytes / 1e9, online = online,
    )
}

/**
 * Status panel (RB on Home, like Cocoon): time, battery, storage, connection and your library at a glance.
 * Slides in from the right; B or RB closes it.
 */
@Composable
fun StatusPanel(open: Boolean, state: DashboardState?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    BackHandler(enabled = open, onBack = onClose)
    Box(Modifier.fillMaxSize()) {
        if (open) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))
            .pointerInput(Unit) { detectTapGestures(onTap = { onClose() }) })
        AnimatedVisibility(open, Modifier.align(Alignment.CenterEnd), enter = slideInHorizontally { it }, exit = slideOutHorizontally { it }) {
            val c = Eclipse.colors
            var now by remember { mutableStateOf(Date()) }
            var st by remember { mutableStateOf(readStatus(ctx)) }
            LaunchedEffect(Unit) { while (true) { delay(5_000); now = Date(); st = readStatus(ctx) } }
            Column(Modifier.fillMaxHeight().width(340.dp).background(c.surface).padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(android.text.format.DateFormat.getTimeFormat(ctx).format(now), style = MaterialTheme.typography.displayMedium, color = c.text)
                Text(DateFormat.getDateInstance(DateFormat.FULL).format(now), style = MaterialTheme.typography.titleMedium, color = c.textDim)
                Spacer(Modifier.height(4.dp))
                st.battery?.let { Line("Battery", "$it%" + (if (st.charging) " · charging" else "") + (st.tempC?.let { t -> " · %.0f °C".format(t) } ?: "")) }
                Line("Storage", "%.0f GB free of %.0f GB".format(st.freeGb, st.totalGb))
                st.online?.let { Line("Connection", if (it) "Online" else "Offline · ECLIPSE still works, art downloads wait") }
                if (state != null) {
                    Line("Library", "${state.systems.sumOf { it.gameCount }} games on ${state.systems.count { it.gameCount > 0 }} systems")
                    Line("Played", playTimeText(state.totalPlaySeconds) ?: "Nothing yet")
                    state.continuePlaying?.let { Line("Last played", it.title) }
                }
                Spacer(Modifier.weight(1f))
                Text("B or RB to close", style = MaterialTheme.typography.bodyMedium, color = c.textDim)
            }
        }
    }
}

@Composable
private fun Line(label: String, value: String) {
    val c = Eclipse.colors
    Column(Modifier.fillMaxWidth()) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, color = c.textDim)
        Text(value, style = MaterialTheme.typography.titleMedium, color = c.text)
    }
}
