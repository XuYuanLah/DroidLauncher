package com.xuyuanlah.droidlauncher.data

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/** Reads launchable apps through LauncherApps, which also covers work profile and Private Space. */
class AppRepository(private val context: Context) {

    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val iconCache = ConcurrentHashMap<String, Bitmap>()

    /** Emits the full, sorted app list now and again whenever a package is added, removed or changed. */
    fun apps(): Flow<List<AppEntry>> = changes()
        .map { loadApps() }
        .flowOn(Dispatchers.IO)

    private fun changes(): Flow<Unit> = callbackFlow {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) = refresh(packageName)
            override fun onPackageAdded(packageName: String, user: UserHandle) = refresh(packageName)
            override fun onPackageChanged(packageName: String, user: UserHandle) = refresh(packageName)
            override fun onPackagesAvailable(names: Array<String>, user: UserHandle, replacing: Boolean) = refreshAll()
            override fun onPackagesUnavailable(names: Array<String>, user: UserHandle, replacing: Boolean) = refreshAll()

            private fun refresh(packageName: String) {
                iconCache.keys.removeAll { it.startsWith("$packageName/") }
                trySend(Unit)
            }

            private fun refreshAll() {
                iconCache.clear()
                trySend(Unit)
            }
        }
        trySend(Unit)
        // This flow is collected on Dispatchers.IO (see apps()), whose threads have no Looper.
        // Without a Handler, registerCallback builds one on the calling thread and crashes.
        // The callback only clears the cache and signals the channel, so the main thread is fine.
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        awaitClose { launcherApps.unregisterCallback(callback) }
    }.conflate()

    private fun loadApps(): List<AppEntry> {
        val own = context.packageName
        val entries = userManager.userProfiles.flatMap { user ->
            val serial = userManager.getSerialNumberForUser(user)
            launcherApps.getActivityList(null, user)
                .filter { it.componentName.packageName != own }
                .map { info ->
                    AppEntry(
                        key = "${info.componentName.flattenToShortString()}#$serial",
                        label = info.label.toString(),
                        component = info.componentName,
                        user = user,
                    )
                }
        }
        return AppListLogic.sortedByLabel(entries) { it.label }
    }

    /** Badged icon for [app], cached in memory. Call off the main thread. */
    suspend fun icon(app: AppEntry, sizePx: Int): Bitmap? = withContext(Dispatchers.IO) {
        iconCache["${app.key}@$sizePx"]?.let { return@withContext it }
        val info = launcherApps.resolveActivity(
            android.content.Intent(android.content.Intent.ACTION_MAIN)
                .addCategory(android.content.Intent.CATEGORY_LAUNCHER)
                .setComponent(app.component),
            app.user,
        ) ?: return@withContext null
        info.getBadgedIcon(0).toBitmap(sizePx, sizePx).also { iconCache["${app.key}@$sizePx"] = it }
    }

    fun launch(app: AppEntry) {
        launcherApps.startMainActivity(app.component, app.user, null, null)
    }

    fun openAppInfo(app: AppEntry) {
        launcherApps.startAppDetailsActivity(app.component, app.user, null, null)
    }

    fun isMainProfile(app: AppEntry): Boolean = app.user == Process.myUserHandle()
}
