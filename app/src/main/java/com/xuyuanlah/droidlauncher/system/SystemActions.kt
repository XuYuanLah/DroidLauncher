package com.xuyuanlah.droidlauncher.system

import android.annotation.SuppressLint
import android.content.Context

/** System actions that have no public API for ordinary apps. */
object SystemActions {

    /**
     * Opens the notification shade. StatusBarManager.expandNotificationsPanel is hidden API but
     * allowed for apps holding EXPAND_STATUS_BAR (a normal permission); launchers have used it for years.
     * The accessibility service is tried first when it is on, since it always works.
     */
    fun expandNotifications(context: Context): Boolean = LockService.openNotifications() || expandByStatusBar(context)

    @SuppressLint("WrongConstant", "PrivateApi", "DiscouragedPrivateApi", "SoonBlockedPrivateApi")
    private fun expandByStatusBar(context: Context): Boolean = runCatching {
        val service = context.getSystemService("statusbar") ?: return false
        service.javaClass.getMethod("expandNotificationsPanel").invoke(service)
        true
    }.getOrDefault(false)
}
