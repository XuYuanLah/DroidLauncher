package com.xuyuanlah.droidlauncher.notifications

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.xuyuanlah.droidlauncher.data.InfoLogic
import com.xuyuanlah.droidlauncher.data.NotificationInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Keeps the single most recent notification for the home screen preview. Runs only once the user
 * grants Notification access; nothing is stored, the preview lives in memory.
 */
class NotificationPreviewService : NotificationListenerService() {

    override fun onListenerConnected() {
        instance = this
        publish()
    }

    override fun onListenerDisconnected() {
        instance = null
        latest.value = null
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = publish()

    override fun onNotificationRemoved(sbn: StatusBarNotification) = publish()

    private fun publish() {
        val active = runCatching { activeNotifications?.toList() }.getOrNull().orEmpty()
        val byKey = active.associateBy { it.key }
        val blocked = blockedPackages
        val pick = InfoLogic.latestNotification(active.filter { it.packageName !in blocked }.map(::describe), packageName)
        latest.value = pick?.let { byKey[it.key] }?.let(::toInfo)
    }

    private fun describe(sbn: StatusBarNotification): InfoLogic.PostedNotification {
        val n = sbn.notification
        return InfoLogic.PostedNotification(
            key = sbn.key,
            packageName = sbn.packageName,
            postTime = sbn.postTime,
            ongoing = sbn.isOngoing,
            clearable = sbn.isClearable,
            groupSummary = n.flags and Notification.FLAG_GROUP_SUMMARY != 0,
            hasText = title(n) != null || text(n) != null,
        )
    }

    private fun toInfo(sbn: StatusBarNotification): NotificationInfo {
        val n = sbn.notification
        return NotificationInfo(
            key = sbn.key,
            packageName = sbn.packageName,
            app = appLabel(sbn.packageName),
            postTime = sbn.postTime,
            sender = title(n).orEmpty(),
            text = text(n).orEmpty(),
            contentIntent = n.contentIntent,
            autoCancel = n.flags and Notification.FLAG_AUTO_CANCEL != 0,
        )
    }

    private fun title(n: Notification): String? =
        n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.takeIf { it.isNotBlank() }

    private fun text(n: Notification): String? =
        (n.extras.getCharSequence(Notification.EXTRA_TEXT) ?: n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
            ?.toString()?.lineSequence()?.firstOrNull { it.isNotBlank() }

    private fun appLabel(pkg: String): String = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    companion object {
        private val latest = MutableStateFlow<NotificationInfo?>(null)

        @Volatile
        private var blockedPackages: Set<String> = emptySet()

        /** Packages the user excluded from the preview; re-picks the preview right away. */
        fun setBlocked(packages: Set<String>) {
            if (packages == blockedPackages) return
            blockedPackages = packages
            instance?.publish()
        }

        /** The notification to preview, or null when there is none or access is off. */
        val preview: StateFlow<NotificationInfo?> = latest.asStateFlow()

        // The connected listener, needed to dismiss notifications. Cleared on disconnect and destroy.
        @SuppressLint("StaticFieldLeak")
        @Volatile
        private var instance: NotificationPreviewService? = null

        fun isAccessGranted(context: Context): Boolean =
            context.getSystemService(NotificationManager::class.java)
                .isNotificationListenerAccessGranted(ComponentName(context, NotificationPreviewService::class.java))

        /** Notification access has no runtime dialog; this opens the system page where the user flips it. */
        fun openAccessSettings(context: Context) {
            val component = ComponentName(context, NotificationPreviewService::class.java)
            val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(detail) }.onFailure {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }

        fun dismiss(info: NotificationInfo) {
            runCatching { instance?.cancelNotification(info.key) }
        }

        /** Opens what the notification points to, as tapping it in the shade would, or else its app. */
        fun open(context: Context, info: NotificationInfo) {
            val sent = info.contentIntent?.let { pending ->
                // The launcher is the visible app, so it lets the sender start its activity.
                val options = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                    .toBundle()
                try {
                    pending.send(context, 0, null, null, null, null, options)
                    true
                } catch (_: PendingIntent.CanceledException) {
                    false
                }
            } ?: false
            if (!sent) {
                context.packageManager.getLaunchIntentForPackage(info.packageName)?.let {
                    runCatching { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }
            if (sent && info.autoCancel) dismiss(info)
        }
    }
}
