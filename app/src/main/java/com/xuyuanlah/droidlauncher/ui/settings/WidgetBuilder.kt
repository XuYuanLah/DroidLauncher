package com.xuyuanlah.droidlauncher.ui.settings

import android.Manifest
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xuyuanlah.droidlauncher.data.Align
import com.xuyuanlah.droidlauncher.data.CustomWidget
import com.xuyuanlah.droidlauncher.data.CustomWidgetLogic
import com.xuyuanlah.droidlauncher.data.HomeElement
import com.xuyuanlah.droidlauncher.data.HomeSettings
import com.xuyuanlah.droidlauncher.data.WidgetFont
import com.xuyuanlah.droidlauncher.data.WidgetKind
import com.xuyuanlah.droidlauncher.data.WidgetSurface
import com.xuyuanlah.droidlauncher.data.WidgetTint
import com.xuyuanlah.droidlauncher.ui.home.CustomWidgetView
import com.xuyuanlah.droidlauncher.ui.home.HomeViewModel
import com.xuyuanlah.droidlauncher.ui.home.WidgetData
import com.xuyuanlah.droidlauncher.ui.home.WidgetSheet
import com.xuyuanlah.droidlauncher.ui.theme.LocalLook

/** What custom widgets show right now: the same data the home screen draws them with. */
@Composable
fun rememberWidgetData(vm: HomeViewModel, settings: HomeSettings): WidgetData {
    val info by vm.info.collectAsStateWithLifecycle()
    val battery by vm.battery.collectAsStateWithLifecycle()
    val agenda by vm.agenda.collectAsStateWithLifecycle()
    return WidgetData(weather = info.weather, battery = battery, events = agenda, use24Hour = settings.use24Hour)
}

/** The custom widget dialogs (choose a kind, design one), shown over home or settings. */
@Composable
fun WidgetSheets(vm: HomeViewModel) {
    val sheet by vm.widgetSheet.collectAsStateWithLifecycle()
    when (val s = sheet) {
        null -> Unit
        WidgetSheet.Add -> AddWidgetDialog(onPick = vm::addCustomWidget, onDismiss = { vm.showWidgetSheet(null) })
        is WidgetSheet.Design -> {
            val settings by vm.settings.collectAsStateWithLifecycle()
            // Right after adding, the widget is still being saved; the designer opens a moment later.
            settings.customWidgets.firstOrNull { it.id == s.id }?.let { widget ->
                WidgetDesigner(vm, settings, widget, onClose = { vm.showWidgetSheet(null) })
            }
        }
    }
}

@Composable
private fun AddWidgetDialog(onPick: (WidgetKind) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a widget") },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                WidgetKind.entries.forEach { kind ->
                    NavRow(kind.label, kind.description) { onPick(kind) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** The home look behind previews, so a widget is judged on something like the wallpaper. */
@Composable
private fun PreviewBackdrop(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val look = LocalLook.current
    val colors = if (look.dark) listOf(Color(0xFF2A3138), Color(0xFF14181C)) else listOf(Color(0xFFE9EEF2), Color(0xFFCAD3DB))
    Box(
        modifier
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/**
 * The designer: a live preview on top, every choice below. Changes save as they are made, so the
 * home screen behind already shows them.
 */
@Composable
private fun WidgetDesigner(vm: HomeViewModel, settings: HomeSettings, widget: CustomWidget, onClose: () -> Unit) {
    val data = rememberWidgetData(vm, settings)
    val grants by vm.grants.collectAsStateWithLifecycle()
    val request = rememberPermissionRequest(vm)
    var confirmDelete by remember { mutableStateOf(false) }
    fun update(change: (CustomWidget) -> CustomWidget) = vm.updateCustomWidget(widget.id, change)

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 24.dp, vertical = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
                    Text("${widget.kind.label} widget", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                    FilledTonalButton(onClick = onClose) { Text("Done") }
                }
                // The preview: the grid's real cell size, so text sizes match the home screen.
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val cell = maxWidth / CustomWidgetLogic.COLUMNS
                    val tall = cell * widget.height
                    val shownHeight = tall.coerceAtMost(cell * 3)
                    val ratio = shownHeight / tall
                    PreviewBackdrop(Modifier.fillMaxWidth().height(shownHeight + 24.dp)) {
                        CustomWidgetView(
                            widget,
                            data,
                            Modifier
                                .width(cell * widget.width * ratio - 8.dp)
                                .height(shownHeight - 8.dp),
                        )
                    }
                }
                Column(
                    Modifier.padding(top = 12.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (widget.kind) {
                        WidgetKind.Weather -> if (settings.weatherCity == null && !grants.location) {
                            GrantRow("Weather needs approximate location, or pick a city in Settings > Weather.", "Allow") {
                                request(Manifest.permission.ACCESS_COARSE_LOCATION)
                            }
                        }
                        WidgetKind.Calendar -> if (!grants.calendar) {
                            GrantRow("Needs calendar access to show your events.", "Allow") { request(Manifest.permission.READ_CALENDAR) }
                        }
                        else -> Unit
                    }
                    if (HomeElement.Widgets !in settings.visible) {
                        GrantRow("Custom widgets are hidden on the home screen.", "Show") { vm.setVisible(HomeElement.Widgets, true) }
                    }

                    if (widget.kind.variants.size > 1) {
                        SectionTitle("Style")
                        ChoiceRows(widget.kind.variants.indices.toList(), widget.variant, { widget.kind.variants[it] }) { v ->
                            update { it.copy(variant = v) }
                        }
                    }
                    widget.kind.detailLabel?.let { label ->
                        SwitchRow(label, widget.detail) { on -> update { it.copy(detail = on) } }
                    }
                    if (widget.kind == WidgetKind.Note) {
                        var text by remember(widget.id) { mutableStateOf(widget.text) }
                        OutlinedTextField(
                            value = text,
                            onValueChange = { value ->
                                text = value.take(MAX_NOTE)
                                update { it.copy(text = text) }
                            },
                            label = { Text("Note") },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    SectionGap()
                    SectionTitle("Size")
                    SliderRow("Width", widget.width, 1..CustomWidgetLogic.COLUMNS, suffix = if (widget.width == 1) " cell" else " cells") { v ->
                        update { it.copy(width = v) }
                    }
                    SliderRow(
                        "Height",
                        widget.height,
                        1..CustomWidgetLogic.MAX_HEIGHT,
                        suffix = if (widget.height == 1) " cell" else " cells",
                        subtitle = "Or long press it on the home screen and pull the corner dot.",
                    ) { v -> update { it.copy(height = v) } }

                    SectionGap()
                    SectionTitle("Text")
                    ChoiceRows(WidgetFont.entries, widget.font, { it.label }) { f -> update { it.copy(font = f) } }
                    SliderRow("Text size", widget.scale, CustomWidgetLogic.SCALE, step = 5, suffix = "%") { v -> update { it.copy(scale = v) } }
                    ChoiceRows(Align.entries, widget.align, { it.label }) { a -> update { it.copy(align = a) } }

                    SectionGap()
                    SectionTitle("Color")
                    ChoiceRows(WidgetTint.entries, widget.tint, { it.label }) { t -> update { it.copy(tint = t) } }
                    if (widget.tint == WidgetTint.Custom) {
                        ColorRow("Custom color", widget.color, allowAuto = false) { c -> c?.let { color -> update { it.copy(color = color) } } }
                    }

                    SectionGap()
                    SectionTitle("Background")
                    ChoiceRows(WidgetSurface.entries, widget.surface, { it.label }) { b -> update { it.copy(surface = b) } }
                    if (widget.surface != WidgetSurface.None) {
                        SliderRow("Strength", widget.opacity, CustomWidgetLogic.OPACITY, suffix = "%") { v -> update { it.copy(opacity = v) } }
                        SliderRow("Corners", widget.corner, CustomWidgetLogic.CORNER, step = 2, suffix = " dp") { v -> update { it.copy(corner = v) } }
                    }

                    SectionGap()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            onClose()
                            vm.setArrangingWidgets(true)
                        }) { Text("Arrange") }
                        OutlinedButton(onClick = { vm.duplicateCustomWidget(widget.id) }) { Text("Duplicate") }
                        TextButton(onClick = { confirmDelete = true }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    }
                    Box(Modifier.height(24.dp))
                }
            }
        }
        if (confirmDelete) {
            AlertDialog(
                onDismissRequest = { confirmDelete = false },
                title = { Text("Delete this widget?") },
                confirmButton = {
                    TextButton(onClick = {
                        confirmDelete = false
                        vm.deleteCustomWidget(widget.id)
                    }) { Text("Delete") }
                },
                dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Keep") } },
            )
        }
    }
}

private const val MAX_NOTE = 200

/** Settings > Custom widgets: the list of designed widgets, Add, and Arrange on the home screen. */
@Composable
fun CustomWidgetsPage(vm: HomeViewModel, settings: HomeSettings) {
    val data = rememberWidgetData(vm, settings)
    Hint(
        "Design your own clock, weather, battery, calendar and note widgets. They sit together on a grid " +
            "where Custom widgets is in Home screen > Order. Long press one on the home screen to move or resize it.",
    )
    if (HomeElement.Widgets !in settings.visible) {
        SwitchRow("Show on the home screen", false) { vm.setVisible(HomeElement.Widgets, it) }
    }
    if (settings.customWidgets.isEmpty()) Hint("No widgets yet.")
    settings.customWidgets
        .sortedWith(compareBy<CustomWidget> { it.row }.thenBy { it.col })
        .forEach { widget ->
            Row(
                Modifier.bubble(onClick = { vm.showWidgetSheet(WidgetSheet.Design(widget.id)) }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val cell: Dp = 30.dp
                PreviewBackdrop(Modifier.size(cell * CustomWidgetLogic.COLUMNS + 8.dp, cell * 2 + 8.dp)) {
                    val scale = minOf(1f, 2f / widget.height)
                    CustomWidgetView(widget, data, Modifier.size(cell * widget.width * scale, cell * widget.height * scale))
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    RowTitle(widget.kind.label)
                    Subtitle("${widget.variantName}, ${widget.width} × ${widget.height}")
                }
                Chevron()
            }
        }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = { vm.showWidgetSheet(WidgetSheet.Add) }) { Text("Add a widget") }
        if (settings.customWidgets.isNotEmpty()) {
            OutlinedButton(onClick = { vm.setArrangingWidgets(true) }) { Text("Arrange on home screen") }
        }
    }
    SectionGap()
    Hint("Widgets from other apps go in the App widget slot, under the favorites.")
}
