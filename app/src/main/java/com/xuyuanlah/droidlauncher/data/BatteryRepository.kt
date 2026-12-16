package com.xuyuanlah.droidlauncher.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Charge level in percent and whether the phone is charging (or full on the charger). */
data class BatteryInfo(val percent: Int, val charging: Boolean)

/** Battery state for the battery widget, from the system's sticky battery broadcast. */
class BatteryRepository(context: Context) {
    private val appContext = context.applicationContext

    /** Emits the current state at once, then on every change, while collected. */
    fun battery(): Flow<BatteryInfo?> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(parse(intent))
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        // The battery broadcast is sticky: registering hands back the latest state right away.
        val sticky = runCatching { appContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED) }.getOrNull()
        sticky?.let { trySend(parse(it)) }
        awaitClose { runCatching { appContext.unregisterReceiver(receiver) } }
    }.distinctUntilChanged()

    private fun parse(intent: Intent): BatteryInfo? {
        val percent = CustomWidgetLogic.batteryPercent(
            intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
            intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1),
        ) ?: return null
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL && intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        return BatteryInfo(percent, charging)
    }
}
