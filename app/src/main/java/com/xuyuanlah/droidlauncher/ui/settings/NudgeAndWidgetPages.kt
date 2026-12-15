package com.xuyuanlah.droidlauncher.ui.settings

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xuyuanlah.droidlauncher.data.HomeSettings
import com.xuyuanlah.droidlauncher.data.WidgetChoice
import com.xuyuanlah.droidlauncher.ui.home.HomeViewModel

/** Screen time nudges: the switch, Usage access, pause length and the distracting apps. */
@Composable
fun ScreenTimePage(vm: HomeViewModel, settings: HomeSettings) {
    val grants by vm.grants.collectAsStateWithLifecycle()
    val all by vm.searchableApps.collectAsStateWithLifecycle()
    var choosing by remember { mutableStateOf(false) }

    SwitchRow("Pause before distracting apps", settings.nudges) { on ->
        vm.setNudges(on)
        // Today's time needs Usage access; take the user straight to the switch.
        if (on && !grants.usage) vm.usageRepository.openAccessSettings()
    }
    Hint("Opening an app you mark as distracting shows a short pause with your time in it today. Then go back, or open it anyway.")
    if (settings.nudges && !grants.usage) {
        GrantRow("Needs Usage access to show today's time. The pause still works without it.", "Open") {
            vm.usageRepository.openAccessSettings()
        }
    }
    SliderRow("Pause length", settings.nudgeSeconds, HomeSettings.NUDGE_SECONDS, suffix = " s") { vm.setNudgeSeconds(it) }

    HorizontalDivider(Modifier.padding(vertical = 12.dp))
    SectionTitle("Distracting apps")
    val marked = all.filter { it.key in settings.distracting }
    if (marked.isEmpty()) Hint("None yet. Choose them here, or long press any app and pick Mark as distracting.")
    marked.forEach { app ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(app.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = { vm.setDistracting(app, false) }) { Text("Remove") }
        }
    }
    TextButton(onClick = { choosing = true }) { Text("Choose apps") }

    if (choosing) {
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text("Distracting apps") },
            text = {
                Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                    all.forEach { app ->
                        val on = app.key in settings.distracting
                        Row(
                            Modifier.fillMaxWidth().clickable { vm.setDistracting(app, !on) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = on, onCheckedChange = { vm.setDistracting(app, it) })
                            Text(app.label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosing = false }) { Text("Done") } },
        )
    }
}

/** The home screen's one widget: pick, change or remove it, and set its height. */
@Composable
fun WidgetPage(vm: HomeViewModel, settings: HomeSettings, onPick: (AppWidgetProviderInfo) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val current = settings.widgetId?.let { vm.widgets.info(it) }
    val context = LocalContext.current

    Hint("One widget, such as a calendar or to-do list, shown under your favorites.")
    NavRow("Widget", current?.loadLabel(context.packageManager) ?: "None") { picking = true }
    Row {
        TextButton(onClick = { picking = true }) { Text(if (current == null) "Choose a widget" else "Change") }
        if (settings.widgetId != null) TextButton(onClick = vm::removeWidget) { Text("Remove") }
    }
    if (current != null) {
        SliderRow("Height", settings.widgetHeight, HomeSettings.WIDGET_HEIGHTS, step = 10, suffix = " dp") { vm.setWidgetHeight(it) }
    }

    if (picking) {
        val choices = remember { vm.widgets.choices() }
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("Choose a widget") },
            text = {
                Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                    if (choices.isEmpty()) Hint("No installed app offers a home screen widget.")
                    var lastApp: String? = null
                    choices.forEach { choice: WidgetChoice ->
                        if (choice.appLabel != lastApp) {
                            SectionTitle(choice.appLabel)
                            lastApp = choice.appLabel
                        }
                        Text(
                            choice.label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    picking = false
                                    onPick(choice.info)
                                }
                                .padding(vertical = 10.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
        )
    }
}
