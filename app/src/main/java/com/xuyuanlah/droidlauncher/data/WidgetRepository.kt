package com.xuyuanlah.droidlauncher.data

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.UserManager

/** One widget the user can place, with the names shown in the picker. */
data class WidgetChoice(val info: AppWidgetProviderInfo, val appLabel: String, val label: String)

/** The home screen's single widget slot: hosts the widget and lists the ones installed apps offer. */
class WidgetRepository(context: Context) {
    private val appContext = context.applicationContext
    val manager: AppWidgetManager = AppWidgetManager.getInstance(appContext)
    val host = AppWidgetHost(appContext, HOST_ID)

    fun info(id: Int): AppWidgetProviderInfo? = runCatching { manager.getAppWidgetInfo(id) }.getOrNull()

    /** Home screen widgets from every profile, by app then widget name. */
    fun choices(): List<WidgetChoice> {
        val pm = appContext.packageManager
        val users = appContext.getSystemService(UserManager::class.java).userProfiles
        return users.flatMap { user -> runCatching { manager.getInstalledProvidersForProfile(user) }.getOrDefault(emptyList()) }
            .filter { (it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) != 0 }
            .map { info ->
                val pkg = info.provider.packageName
                val app = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
                WidgetChoice(info, app, info.loadLabel(pm) ?: info.provider.shortClassName)
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, WidgetChoice::appLabel).thenBy(String.CASE_INSENSITIVE_ORDER, WidgetChoice::label))
    }

    /** True when the widget asks to be set up before it is placed. */
    fun needsConfigure(info: AppWidgetProviderInfo): Boolean =
        info.configure != null && (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) == 0

    fun delete(id: Int) {
        runCatching { host.deleteAppWidgetId(id) }
    }

    companion object {
        const val HOST_ID = 0x0D1D
    }
}
