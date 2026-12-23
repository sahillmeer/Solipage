package org.solipage.app.ui.screens.reader

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ReaderDeviceStatus(
    val formattedTime: String,
    val batteryPercent: Int?,
    val isCharging: Boolean
)

/**
 * Observes local clock ticks and sticky battery broadcasts without extra permissions.
 */
@Composable
fun rememberReaderDeviceStatus(): ReaderDeviceStatus {
    val context = LocalContext.current
    var status by remember(context) { mutableStateOf(readCurrentStatus(context)) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                status = readCurrentStatus(context)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        context.registerReceiver(receiver, filter)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }
    return status
}

private fun readCurrentStatus(context: Context): ReaderDeviceStatus {
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    val batteryIntent = runCatching {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }.getOrNull()

    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    val percent = if (level >= 0 && scale > 0) (level * 100) / scale else null
    val chargeStatus = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val charging = chargeStatus == BatteryManager.BATTERY_STATUS_CHARGING ||
        chargeStatus == BatteryManager.BATTERY_STATUS_FULL

    return ReaderDeviceStatus(
        formattedTime = time,
        batteryPercent = percent,
        isCharging = charging
    )
}
