package com.xuyuanlah.droidlauncher.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import android.net.Uri
import com.xuyuanlah.droidlauncher.ui.home.HomeViewModel
import kotlinx.coroutines.launch

/** Save every setting to a text file, or restore them from one. */
@Composable
fun BackupPage(vm: HomeViewModel) {
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var pendingRestore by remember { mutableStateOf<Uri?>(null) }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) scope.launch { status = if (vm.backup(uri)) "Settings saved." else "Could not write that file." }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingRestore = uri
    }

    TextButton(onClick = { save.launch("droidlauncher-settings.txt") }) { Text("Save settings to a file") }
    TextButton(onClick = { open.launch(arrayOf("text/*", "application/octet-stream")) }) { Text("Restore from a file") }
    status?.let { Hint(it) }
    Hint(
        "The file holds favorites, renames, hidden apps, the look and every other setting. Imported fonts, " +
            "the background picture and custom icons stay on the phone; restoring elsewhere falls back to defaults for them.",
    )

    pendingRestore?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("Replace all settings?") },
            text = { Text("Your current settings will be replaced by the ones in the file.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestore = null
                    scope.launch {
                        status = if (vm.restore(uri)) "Settings restored." else "That file is not a DroidLauncher backup."
                    }
                }) { Text("Replace") }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("Cancel") } },
        )
    }
}
