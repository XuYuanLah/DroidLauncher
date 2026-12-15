package com.xuyuanlah.droidlauncher.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xuyuanlah.droidlauncher.data.AppEntry
import com.xuyuanlah.droidlauncher.data.Gesture
import com.xuyuanlah.droidlauncher.data.GestureActions
import com.xuyuanlah.droidlauncher.data.HomeSettings
import com.xuyuanlah.droidlauncher.system.LockService
import com.xuyuanlah.droidlauncher.ui.home.HomeViewModel

/** What each home screen gesture does. Gestures work on the home view, not while a list is open. */
@Composable
fun GesturesPage(vm: HomeViewModel, settings: HomeSettings) {
    val context = LocalContext.current
    val grants by vm.grants.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Gesture?>(null) }
    val gestures = settings.style.gestures

    Gesture.entries.forEach { gesture ->
        NavRow(gesture.label, actionLabel(gestures[gesture] ?: GestureActions.NONE, apps)) { editing = gesture }
    }

    val needsService = gestures.values.any { it == GestureActions.LOCK }
    if (needsService && !grants.gestures) {
        HorizontalDivider(Modifier.padding(vertical = 12.dp))
        GrantRow(
            "Locking needs the DroidLauncher gestures accessibility service. It reads nothing on screen. " +
                "If Android says it is restricted, open App info, tap the menu and choose Allow restricted settings.",
            "Open",
        ) { LockService.openSettings(context) }
    }
    Hint("Swipe down uses the accessibility service too when it is on, and works without it on most phones.")

    editing?.let { gesture ->
        ActionDialog(
            apps = apps,
            onPick = { action ->
                vm.updateStyle { it.copy(gestures = it.gestures + (gesture to action)) }
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

private fun actionLabel(action: String, apps: List<AppEntry>): String =
    GestureActions.BUILT_IN[action]
        ?: GestureActions.appKey(action)?.let { key -> "Open " + (apps.firstOrNull { it.key == key }?.label ?: "an app that is gone") }
        ?: "Nothing"

@Composable
private fun ActionDialog(apps: List<AppEntry>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var choosingApp by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (choosingApp) "Open which app?" else "Action") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                if (!choosingApp) {
                    GestureActions.BUILT_IN.forEach { (action, label) -> DialogRow(label) { onPick(action) } }
                    DialogRow("Open an app…") { choosingApp = true }
                } else {
                    apps.forEach { app -> DialogRow(app.label) { onPick(GestureActions.app(app.key)) } }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun DialogRow(label: String, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
    )
}
