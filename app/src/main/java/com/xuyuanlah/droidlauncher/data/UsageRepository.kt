package com.xuyuanlah.droidlauncher.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Process
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

/** Today's screen time per app, read through Usage access (a special permission the user grants in settings). */
class UsageRepository(private val context: Context) {

    private val usageStats = context.getSystemService(UsageStatsManager::class.java)
    private val appOps = context.getSystemService(AppOpsManager::class.java)

    fun hasAccess(): Boolean {
        val mode = appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Null when Usage access is off. */
    suspend fun today(packageName: String): UsageToday? = withContext(Dispatchers.IO) {
        if (!hasAccess()) return@withContext null
        val now = System.currentTimeMillis()
        val dayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        runCatching {
            val events = usageStats.queryEvents(dayStart, now)
            val list = mutableListOf<UsageLogic.Event>()
            val e = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                if (e.packageName != packageName) continue
                when (e.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> list += UsageLogic.Event(e.timeStamp, true)
                    UsageEvents.Event.ACTIVITY_PAUSED -> list += UsageLogic.Event(e.timeStamp, false)
                }
            }
            UsageLogic.summarize(list, dayStart, now)
        }.getOrNull()
    }

    /** Opens this app's Usage access switch, or the Usage access list where that page is missing. */
    fun openAccessSettings() {
        val direct = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        val list = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        runCatching { context.startActivity(direct.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { runCatching { context.startActivity(list.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    }
}
