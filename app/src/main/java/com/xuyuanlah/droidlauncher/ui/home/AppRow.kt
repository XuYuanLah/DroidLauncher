package com.xuyuanlah.droidlauncher.ui.home

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xuyuanlah.droidlauncher.data.AppEntry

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
    iconSize: Dp = 32.dp,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, app.key) { value = actions.loadIcon(app) }

    Box(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = { actions.launch(app) }, onLongClick = { menuOpen = true })
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val bitmap = icon
            if (bitmap != null) {
                Image(bitmap = bitmap, contentDescription = null, modifier = Modifier.size(iconSize))
            } else {
                Spacer(Modifier.size(iconSize))
            }
            Spacer(Modifier.width(16.dp))
            Text(
                text = app.label,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
            DropdownMenuItem(text = { Text("Hide") }, onClick = { menuOpen = false; actions.hide(app) })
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
