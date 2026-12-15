package com.xuyuanlah.droidlauncher.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.xuyuanlah.droidlauncher.data.AppListLogic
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
    // Hidden apps can be gesture targets too: hiding only keeps an app out of the A-Z list.
    val apps by vm.searchableApps.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Gesture?>(null) }
    val gestures = settings.style.gestures

    Gesture.entries.forEach { gesture ->
        NavRow(gesture.label, actionLabel(gestures[gesture] ?: GestureActions.NONE, apps)) { editing = gesture }
    }
    Hint("Swipe left or right anywhere on the home view, over your favorites too. Each can open the camera or any app.")

    val needsService = gestures.values.any { it == GestureActions.LOCK }
    if (needsService && !grants.gestures) {
        SectionGap()
        GrantRow(
            "Locking needs the DroidLauncher gestures accessibility service. It reads nothing on screen. " +
                "If Android says it is restricted, open App info, tap the menu and choose Allow restricted settings.",
            "Open",
        ) { LockService.openSettings(context) }
    }
    Hint("Swipe down uses the accessibility service too when it is on, and works without it on most phones.")

    editing?.let { gesture ->
        ActionDialog(
            title = gesture.label,
            current = gestures[gesture] ?: GestureActions.NONE,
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
private fun ActionDialog(
    title: String,
    current: String,
    apps: List<AppEntry>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var choosingApp by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (choosingApp) "Open which app?" else title) },
        text = {
            Column {
                if (choosingApp) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Find an app") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    )
                }
                Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                    if (!choosingApp) {
                        GestureActions.BUILT_IN.forEach { (action, label) ->
                            DialogRow(label, selected = action == current) { onPick(action) }
                        }
                        val chosenApp = GestureActions.appKey(current)?.let { key -> apps.firstOrNull { it.key == key } }
                        DialogRow(chosenApp?.let { "Open ${it.label}" } ?: "Open an app…", selected = chosenApp != null) {
                            choosingApp = true
                        }
                    } else {
                        val shown = remember(apps, query) {
                            if (query.isBlank()) apps else AppListLogic.search(apps, query) { it.label }
                        }
                        if (shown.isEmpty()) Hint("No apps match.")
                        shown.forEach { app ->
                            DialogRow(app.label, selected = GestureActions.app(app.key) == current) {
                                onPick(GestureActions.app(app.key))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (choosingApp) choosingApp = false else onDismiss() }) {
                Text(if (choosingApp) "Back" else "Cancel")
            }
        },
    )
}

@Composable
private fun DialogRow(label: String, selected: Boolean = false, onClick: () -> Unit) {
    Text(
        label + if (selected) "  ✓" else "",
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
    )
}
