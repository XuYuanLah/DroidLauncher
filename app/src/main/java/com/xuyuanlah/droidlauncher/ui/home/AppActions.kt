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
    val unhide: (AppEntry) -> Unit = {},
    /** True for apps kept out of the A-Z list (they still show in search). */
    val isHidden: (AppEntry) -> Boolean = { false },
    val appInfo: (AppEntry) -> Unit,
    /** Opens the photo picker to give the app its own icon. */
    val changeIcon: (AppEntry) -> Unit,
    val resetIcon: (AppEntry) -> Unit,
    val hasCustomIcon: (AppEntry) -> Boolean,
    val addToFolder: (AppEntry, String) -> Unit = { _, _ -> },
    /** Creates a folder named by the user with this app in it. */
    val newFolderWith: (AppEntry, String) -> Unit = { _, _ -> },
    val removeFromFolder: (AppEntry, String) -> Unit = { _, _ -> },
    /** Null while screen time nudges are off, which hides the menu item. */
    val isDistracting: ((AppEntry) -> Boolean)? = null,
    val setDistracting: (AppEntry, Boolean) -> Unit = { _, _ -> },
)
