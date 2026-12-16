package com.xuyuanlah.droidlauncher.ui.home

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xuyuanlah.droidlauncher.data.Align
import com.xuyuanlah.droidlauncher.data.AppEntry
import com.xuyuanlah.droidlauncher.data.Folder
import com.xuyuanlah.droidlauncher.data.IconShape
import com.xuyuanlah.droidlauncher.data.IconStyle
import com.xuyuanlah.droidlauncher.ui.theme.LocalLook

/**
 * Icon plus label. Tap launches; long press opens the app actions menu.
 * [favoriteIndex] is the app's place among the favorites when they are shown, for the move items.
 */
@Composable
fun AppRow(
    app: AppEntry,
    actions: AppActions,
    isFavorite: Boolean,
    canAddFavorite: Boolean,
    modifier: Modifier = Modifier,
    favoriteIndex: Int? = null,
    favoriteCount: Int = 0,
    showIcon: Boolean = true,
    showLabel: Boolean = true,
    /** Folders the app can be added to from its menu. */
    folders: List<Folder> = emptyList(),
    /** The folder this row is shown inside, for the "Remove from folder" item. */
    inFolder: String? = null,
    /** Called after the app is launched, so a folder popup can close. */
    onLaunched: () -> Unit = {},
    /** Set on the home favorites: hold and drag to reorder; [reorderKeys] are the favorites as shown. */
    reorder: FavoritesReorder? = null,
    reorderKeys: List<String> = emptyList(),
) {
    var pickingFolder by remember { mutableStateOf(false) }
    val look = LocalLook.current
    val iconSize = look.style.iconSize.dp
    var menuOpen by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    val context = LocalContext.current
    // A new AppActions arrives whenever the icon style, size, color or a custom icon changes.
    val icon by produceState<ImageBitmap?>(null, app.key, actions) { value = actions.loadIcon(app) }
    val shape = iconShapeOf(look.style.iconShape)
    // "No icons" is text only, with no space kept for an icon.
    val drawIcon = showIcon && look.style.iconStyle != IconStyle.None

    Box(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    rememberPressClick(
                        onClick = {
                            if (reorder?.skipClick(app.key) != true) {
                                actions.launch(app)
                                onLaunched()
                            }
                        },
                        // While reorderable, the hold is the drag gesture's; a hold without moving opens the menu.
                        onLongClick = if (reorder == null) ({ menuOpen = true }) else null,
                        onClickLabel = "Open",
                        onLongClickLabel = "More options",
                    ),
                )
                .then(rememberReorderGesture(reorder, app.key, reorderKeys) { menuOpen = true })
                .semantics {
                    // Screen readers can't drag, so the menu (with Move up and Move down) stays one action away.
                    if (reorder != null) {
                        onLongClick("More options") {
                            menuOpen = true
                            true
                        }
                    }
                    // Icon-only favorites still have a name to read.
                    if (!showLabel) contentDescription = app.label
                }
                .heightIn(min = 48.dp)
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = when (look.style.align) {
                Align.Start -> Arrangement.Start
                Align.Center -> Arrangement.Center
                Align.End -> Arrangement.End
            },
        ) {
            if (drawIcon) {
                val bitmap = icon
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        // The row carries the name.
                        contentDescription = null,
                        modifier = Modifier.size(iconSize).then(if (shape != null) Modifier.clip(shape) else Modifier),
                    )
                } else {
                    Spacer(Modifier.size(iconSize))
                }
            }
            if (drawIcon && showLabel) Spacer(Modifier.width(16.dp))
            if (showLabel || !drawIcon) {
                Text(
                    text = app.label,
                    style = look.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            if (isFavorite || canAddFavorite) {
                DropdownMenuItem(
                    text = { Text(if (isFavorite) "Remove from favorites" else "Add to favorites") },
                    onClick = { menuOpen = false; actions.toggleFavorite(app) },
                )
            }
            if (favoriteIndex != null && favoriteIndex > 0) {
                DropdownMenuItem(text = { Text("Move up") }, onClick = { menuOpen = false; actions.moveFavorite(app, -1) })
            }
            if (favoriteIndex != null && favoriteIndex < favoriteCount - 1) {
                DropdownMenuItem(text = { Text("Move down") }, onClick = { menuOpen = false; actions.moveFavorite(app, 1) })
            }
            DropdownMenuItem(text = { Text("Rename") }, onClick = { menuOpen = false; renaming = true })
            if (inFolder != null) {
                DropdownMenuItem(
                    text = { Text("Remove from folder") },
                    onClick = { menuOpen = false; actions.removeFromFolder(app, inFolder) },
                )
            } else {
                DropdownMenuItem(text = { Text("Add to folder") }, onClick = { menuOpen = false; pickingFolder = true })
            }
            DropdownMenuItem(text = { Text("Change icon") }, onClick = { menuOpen = false; actions.changeIcon(app) })
            if (actions.hasCustomIcon(app)) {
                DropdownMenuItem(text = { Text("Reset icon") }, onClick = { menuOpen = false; actions.resetIcon(app) })
            }
            if (actions.isHidden(app)) {
                DropdownMenuItem(text = { Text("Unhide") }, onClick = { menuOpen = false; actions.unhide(app) })
            } else {
                DropdownMenuItem(text = { Text("Hide from A-Z list") }, onClick = { menuOpen = false; actions.hide(app) })
            }
            actions.isDistracting?.let { check ->
                val marked = check(app)
                DropdownMenuItem(
                    text = { Text(if (marked) "Not distracting" else "Mark as distracting") },
                    onClick = { menuOpen = false; actions.setDistracting(app, !marked) },
                )
            }
            DropdownMenuItem(text = { Text("App info") }, onClick = { menuOpen = false; actions.appInfo(app) })
            if (actions.isMainProfile(app)) {
                DropdownMenuItem(
                    text = { Text("Uninstall") },
                    onClick = {
                        menuOpen = false
                        context.startActivity(
                            Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.component.packageName, null)),
                        )
                    },
                )
            }
        }
    }

    if (pickingFolder) {
        FolderPickDialog(
            folders = folders,
            onPick = { id -> actions.addToFolder(app, id); pickingFolder = false },
            onCreate = { name -> actions.newFolderWith(app, name); pickingFolder = false },
            onDismiss = { pickingFolder = false },
        )
    }

    if (renaming) {
        RenameDialog(
            app = app,
            onSave = { actions.rename(app, it); renaming = false },
            onDismiss = { renaming = false },
        )
    }
}

@Composable
private fun RenameDialog(app: AppEntry, onSave: (String?) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(app.label) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                placeholder = { Text(app.originalLabel) },
            )
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("Save") } },
        dismissButton = {
            Row {
                if (app.label != app.originalLabel) {
                    TextButton(onClick = { onSave(null) }) { Text("Reset") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

/** The clip for the icon shape setting; null keeps each icon's own outline. Folders use it too. */
fun iconShapeOf(shape: IconShape): Shape? = when (shape) {
    IconShape.Original -> null
    IconShape.Circle -> CircleShape
    IconShape.Rounded -> RoundedCornerShape(percent = 22)
    IconShape.Square -> RectangleShape
}
