package com.xuyuanlah.droidlauncher.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.xuyuanlah.droidlauncher.data.FolderLogic
import com.xuyuanlah.droidlauncher.data.IconStyle
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.xuyuanlah.droidlauncher.data.AppEntry
import com.xuyuanlah.droidlauncher.data.Align
import com.xuyuanlah.droidlauncher.data.Folder
import com.xuyuanlah.droidlauncher.ui.settings.PickRow
import com.xuyuanlah.droidlauncher.ui.theme.LocalLook

/** What a folder row can do besides opening. */
class FolderActions(
    val toggleFavorite: (Folder) -> Unit = {},
    val rename: (Folder, String) -> Unit = { _, _ -> },
    val delete: (Folder) -> Unit = {},
)

/**
 * A folder in a list: up to four member icons in a small grid, then its name. Tap opens it as a
 * popup; long press offers favorites, rename and delete.
 */
@Composable
fun FolderRow(
    folder: Folder,
    apps: List<AppEntry>,
    actions: AppActions,
    folderActions: FolderActions,
    isFavorite: Boolean,
    canAddFavorite: Boolean,
    allFolders: List<Folder>,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
    /** Set on the home favorites: hold and drag to reorder; [reorderKeys] are the favorites as shown. */
    reorder: FavoritesReorder? = null,
    reorderKeys: List<String> = emptyList(),
) {
    val look = LocalLook.current
    val iconSize = look.style.iconSize.dp
    val folderKey = FolderLogic.favoriteKey(folder.id)
    var open by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }

    Box(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    rememberPressClick(
                        onClick = { if (reorder?.skipClick(folderKey) != true) open = true },
                        onLongClick = if (reorder == null) ({ menuOpen = true }) else null,
                        onClickLabel = "Open folder",
                        onLongClickLabel = "More options",
                    ),
                )
                .then(rememberReorderGesture(reorder, folderKey, reorderKeys) { menuOpen = true })
                .semantics {
                    if (reorder != null) {
                        onLongClick("More options") {
                            menuOpen = true
                            true
                        }
                    }
                    if (!showLabel) contentDescription = folder.name
                    stateDescription = if (apps.size == 1) "Folder, 1 app" else "Folder, ${apps.size} apps"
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
            // Same rule as app rows: "No icons" shows the folder as its name only.
            val drawIcon = look.style.iconStyle != IconStyle.None
            if (drawIcon) MiniGrid(apps.take(4), actions, iconSize)
            if (showLabel || !drawIcon) {
                if (drawIcon) Spacer(Modifier.width(16.dp))
                Text(folder.name, style = look.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            if (isFavorite || canAddFavorite) {
                DropdownMenuItem(
                    text = { Text(if (isFavorite) "Remove from favorites" else "Add to favorites") },
                    onClick = { menuOpen = false; folderActions.toggleFavorite(folder) },
                )
            }
            DropdownMenuItem(text = { Text("Rename") }, onClick = { menuOpen = false; renaming = true })
            DropdownMenuItem(text = { Text("Delete folder") }, onClick = { menuOpen = false; folderActions.delete(folder) })
        }
    }

    if (open) {
        FolderPopup(folder, apps, actions, allFolders, onDismiss = { open = false })
    }
    if (renaming) {
        NameDialog(
            title = "Rename folder",
            initial = folder.name,
            onSave = { folderActions.rename(folder, it); renaming = false },
            onDismiss = { renaming = false },
        )
    }
}

/**
 * Up to four app icons in a 2 by 2 grid, the size of one icon. The icons come from the same style,
 * pack, tint and custom icons as everywhere else, and the folder tile and each small icon take the
 * chosen icon shape (a soft rounded tile when icons keep their own outline).
 */
@Composable
private fun MiniGrid(apps: List<AppEntry>, actions: AppActions, size: androidx.compose.ui.unit.Dp) {
    val look = LocalLook.current
    val shape = iconShapeOf(look.style.iconShape)
    val tileShape = shape ?: RoundedCornerShape(percent = 26)
    val inset = size * 0.1f
    val gap = size * 0.04f
    val cell = (size - inset * 2 - gap) / 2
    Box(
        Modifier
            .size(size)
            .clip(tileShape)
            .background(look.text.copy(alpha = 0.14f)),
    ) {
        apps.forEachIndexed { i, app ->
            val icon by produceState<ImageBitmap?>(null, app.key, actions) { value = actions.loadIcon(app) }
            icon?.let {
                Image(
                    bitmap = it,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(start = inset + (cell + gap) * (i % 2), top = inset + (cell + gap) * (i / 2))
                        .size(cell)
                        .then(if (shape != null) Modifier.clip(shape) else Modifier),
                )
            }
        }
    }
}

/** The folder's apps in a popup over the home screen. Launching an app closes it. */
@Composable
private fun FolderPopup(
    folder: Folder,
    apps: List<AppEntry>,
    actions: AppActions,
    allFolders: List<Folder>,
    onDismiss: () -> Unit,
) {
    val look = LocalLook.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = if (look.dark) Color(0xF0181B1F) else Color(0xF0F6F7F8),
        ) {
            Column(Modifier.padding(24.dp)) {
                Text(folder.name, style = look.info.copy(color = look.dimText))
                Spacer(Modifier.size(8.dp))
                if (apps.isEmpty()) {
                    Text(
                        "Empty. Long press an app and choose Add to folder.",
                        style = look.info.copy(color = look.dimText),
                    )
                }
                Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                    apps.forEach { app ->
                        AppRow(
                            app = app,
                            actions = actions,
                            isFavorite = false,
                            canAddFavorite = false,
                            folders = allFolders,
                            inFolder = folder.id,
                            onLaunched = onDismiss,
                        )
                    }
                }
            }
        }
    }
}

/** Choose a folder for an app, or make a new one. */
@Composable
fun FolderPickDialog(folders: List<Folder>, onPick: (String) -> Unit, onCreate: (String) -> Unit, onDismiss: () -> Unit) {
    var creating by remember { mutableStateOf(folders.isEmpty()) }
    if (creating) {
        NameDialog("New folder", "", onSave = onCreate, onDismiss = onDismiss)
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to folder") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                folders.forEach { folder ->
                    PickRow(folder.name) { onPick(folder.id) }
                }
                PickRow("New folder…") { creating = true }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun NameDialog(title: String, initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true, placeholder = { Text("Name") })
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
