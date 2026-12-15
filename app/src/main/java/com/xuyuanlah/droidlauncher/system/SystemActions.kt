package com.xuyuanlah.droidlauncher.system

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.provider.MediaStore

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

    /**
     * Opens the camera app ready to take a photo. Falls back to the video camera, which some
     * camera apps answer instead. Returns false when no camera app is installed.
     */
    fun openCamera(context: Context): Boolean = listOf(
        MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA,
        MediaStore.INTENT_ACTION_VIDEO_CAMERA,
    ).any { action ->
        runCatching {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }
}
