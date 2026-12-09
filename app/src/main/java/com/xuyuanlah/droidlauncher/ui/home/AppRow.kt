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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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

/** Icon plus label. Tap launches; long press opens the app actions menu. */
@Composable
fun AppRow(
    app: AppEntry,
    isFavorite: Boolean,
    canAddFavorite: Boolean,
    isMainProfile: Boolean,
    loadIcon: suspend (AppEntry) -> ImageBitmap?,
    onLaunch: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAppInfo: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 32.dp,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, app.key) { value = loadIcon(app) }

    Box(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onLaunch, onLongClick = { menuOpen = true })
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
                    onClick = { menuOpen = false; onToggleFavorite() },
                )
            }
            DropdownMenuItem(text = { Text("App info") }, onClick = { menuOpen = false; onAppInfo() })
            if (isMainProfile) {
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
}
