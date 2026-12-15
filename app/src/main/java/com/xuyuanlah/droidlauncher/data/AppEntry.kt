package com.xuyuanlah.droidlauncher.data

import android.content.ComponentName
import android.os.UserHandle

/** One launchable activity, from any user profile on the device. */
data class AppEntry(
    /** Stable id: "<package>/<activity>#<user serial>". Used for favorites and, later, renames and hiding. */
    val key: String,
    val label: String,
    val component: ComponentName,
    val user: UserHandle,
    /** The app's own label, kept when the user renames it. */
    val originalLabel: String = label,
)
