package com.xuyuanlah.droidlauncher.ui.home

import androidx.compose.ui.graphics.ImageBitmap
import com.xuyuanlah.droidlauncher.data.AppEntry

/** Everything an app row can do, passed down as one value instead of a callback per action. */
class AppActions(
    val loadIcon: suspend (AppEntry) -> ImageBitmap?,
    val isMainProfile: (AppEntry) -> Boolean,
    val launch: (AppEntry) -> Unit,
    val toggleFavorite: (AppEntry) -> Unit,
    /** Moves a favorite up (negative) or down (positive). */
    val moveFavorite: (AppEntry, Int) -> Unit,
    /** A blank or null label restores the app's own name. */
    val rename: (AppEntry, String?) -> Unit,
    val hide: (AppEntry) -> Unit,
    val appInfo: (AppEntry) -> Unit,
    /** Opens the photo picker to give the app its own icon. */
    val changeIcon: (AppEntry) -> Unit,
    val resetIcon: (AppEntry) -> Unit,
    val hasCustomIcon: (AppEntry) -> Boolean,
)
