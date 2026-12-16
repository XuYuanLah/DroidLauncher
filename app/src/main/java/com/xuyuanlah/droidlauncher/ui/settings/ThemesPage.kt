package com.xuyuanlah.droidlauncher.ui.settings

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.xuyuanlah.droidlauncher.data.ThemeArchive
import com.xuyuanlah.droidlauncher.data.ThemeFiles
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xuyuanlah.droidlauncher.data.ClockPresets
import com.xuyuanlah.droidlauncher.data.HomeSettings
import com.xuyuanlah.droidlauncher.data.SavedTheme
import com.xuyuanlah.droidlauncher.ui.home.HomeViewModel
import com.xuyuanlah.droidlauncher.ui.home.NameDialog
import com.xuyuanlah.droidlauncher.ui.theme.family
import kotlinx.coroutines.launch

/**
 * Themes: saved looks you can apply, edit, rename and delete, and the step-by-step editor that
 * makes them. The editor changes the live look as you go, so the home screen is the preview;
 * saving stores a snapshot of it.
 */
@Composable
fun ThemesPage(vm: HomeViewModel, settings: HomeSettings) {
    // Null: the list. Otherwise the editor, for a new theme ("") or an existing id.
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var renaming by remember { mutableStateOf<SavedTheme?>(null) }
    var deleting by remember { mutableStateOf<SavedTheme?>(null) }
    var exporting by remember { mutableStateOf<SavedTheme?>(null) }
    var imported by remember { mutableStateOf<ThemeFiles.Imported?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ThemeArchive.MIME)) { uri ->
        val theme = exporting
        exporting = null
        if (uri != null && theme != null) {
            scope.launch { status = if (vm.exportTheme(theme, uri)) "Saved ${theme.name}." else "Could not write that file." }
        }
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val result = vm.importTheme(uri)
                if (result == null) status = "That file isn't a DroidLauncher theme." else imported = result
            }
        }
    }

    editingId?.let { id ->
        ThemeEditor(
            vm = vm,
            settings = settings,
            existing = settings.themes.firstOrNull { it.id == id },
            onFinish = { editingId = null },
        )
        return
    }

    SectionTitle("Gallery")
    Hint("Ready-made looks. Tap one to see it larger, apply it, or copy it into your themes to change it.")
    ThemeGallery(vm, settings, onCopied = { status = "Copied to your themes as $it." })

    SectionGap()
    Button(onClick = {
        vm.keepActiveThemeIcons()
        editingId = ""
    }, modifier = Modifier.fillMaxWidth()) { Text("Create a theme") }
    Hint("Starts from your current look. Each step changes the home screen right away; save at the end.")

    SectionGap()
    SectionTitle("Your themes")
    OutlinedButton(onClick = { openFile.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
        Text("Import a theme file")
    }
    status?.let { Hint(it) }
    if (settings.themes.isEmpty()) Hint("None saved yet.")
    settings.themes.forEach { theme ->
        Column(Modifier.bubble()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val picture by produceState<Bitmap?>(null, theme.id, theme.style.background) {
                    value = vm.themePreviewPicture(theme)
                }
                ThemePreview(theme.style, picture, vm, Modifier.size(54.dp, 96.dp))
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    RowTitle(theme.name + if (theme.id == settings.activeTheme) "  ·  In use" else "")
                    val customIcons = remember(theme.id, settings.themes) { vm.themeIconCount(theme) }
                    Subtitle(
                        listOfNotNull(
                            theme.style.themeMode.label,
                            theme.style.background.label,
                            theme.style.iconStyle.label,
                            customIcons?.takeIf { it > 0 }?.let { if (it == 1) "1 custom icon" else "$it custom icons" },
                        ).joinToString(" · "),
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { vm.applyTheme(theme) }) { Text("Apply") }
                TextButton(onClick = {
                    vm.applyTheme(theme)
                    editingId = theme.id
                }) { Text("Edit") }
                TextButton(onClick = {
                    scope.launch {
                        val uri = vm.themeShareUri(theme)
                        if (uri == null) {
                            status = "Could not make a file for ${theme.name}."
                            return@launch
                        }
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = ThemeArchive.MIME
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_TITLE, ThemeArchive.fileName(theme.name))
                            clipData = ClipData.newRawUri(theme.name, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching { context.startActivity(Intent.createChooser(send, "Share ${theme.name}")) }
                    }
                }) { Text("Share") }
                Spacer(Modifier.weight(1f))
                ThemeMenu(
                    onRename = { renaming = theme },
                    onSaveFile = {
                        exporting = theme
                        saveFile.launch(ThemeArchive.fileName(theme.name))
                    },
                    onDelete = { deleting = theme },
                )
            }
        }
    }
    Hint(
        "Shared theme files carry the look, its picture, per-app icons and any imported or Google fonts it uses. " +
            "Your favorites, layout and gestures are never included.",
    )

    imported?.let { result ->
        AlertDialog(
            onDismissRequest = { imported = null },
            title = { Text("Added ${result.theme.name}") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    val picture by produceState<Bitmap?>(null, result.theme.id) { value = vm.themePreviewPicture(result.theme) }
                    ThemePreview(result.theme.style, picture, vm, Modifier.size(150.dp, 266.dp))
                    Text(
                        "It's in Your themes now.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    result.notes.forEach { Subtitle(it) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.applyTheme(result.theme)
                    imported = null
                }) { Text("Apply now") }
            },
            dismissButton = { TextButton(onClick = { imported = null }) { Text("Later") } },
        )
    }

    deleting?.let { theme ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${theme.name}?") },
            text = { Text("Its saved wallpaper and icons go too. Your current look stays as it is.") },
            confirmButton = { TextButton(onClick = { vm.deleteTheme(theme); deleting = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }

    renaming?.let { theme ->
        NameDialog("Rename theme", theme.name, onSave = { vm.renameTheme(theme, it); renaming = null }, onDismiss = { renaming = null })
    }
}

/** The less frequent actions for a saved theme, behind a "more" button. */
@Composable
private fun ThemeMenu(onRename: () -> Unit, onSaveFile: () -> Unit, onDelete: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }, modifier = Modifier.semantics { contentDescription = "More" }) {
            Text("⋯")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Rename") }, onClick = { expanded = false; onRename() })
            DropdownMenuItem(text = { Text("Save as a file") }, onClick = { expanded = false; onSaveFile() })
            DropdownMenuItem(text = { Text("Delete") }, onClick = { expanded = false; onDelete() })
        }
    }
}

private val STEPS = listOf("Wallpaper", "App icons", "Clock", "Font", "Colors", "Global", "Save")

@Composable
private fun ThemeEditor(vm: HomeViewModel, settings: HomeSettings, existing: SavedTheme?, onFinish: () -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    val scope = rememberCoroutineScope()
    val style = settings.style

    Text(
        "Step ${step + 1} of ${STEPS.size} · ${STEPS[step]}",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(bottom = 8.dp),
    )

    when (STEPS[step]) {
        "Wallpaper" -> {
            Hint("Pick a photo, keep the system wallpaper, or use a color.")
            BackgroundPage(vm, settings)
        }
        "App icons" -> {
            IconsPage(vm, settings)
            SectionGap()
            SectionTitle("Edit icons one by one")
            Hint("Icons you change here belong to this theme. Other themes keep their own.")
            AppIconEditor(vm, settings)
        }
        "Clock" -> {
            Hint("Presets set the clock's font, size, layout and date format. Fine-tune them under Font.")
            val current = ClockPresets.matching(style)
            ClockPresets.ALL.forEach { preset ->
                Row(
                    Modifier.bubble(
                        onClick = { vm.updateStyle { ClockPresets.apply(it, preset) } },
                        color = if (preset == current) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "12:45",
                        fontFamily = remember(preset) { family(preset.font, preset.weight, vm.fontRepository) },
                        fontWeight = FontWeight(preset.weight),
                        fontSize = 34.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(preset.name + if (preset == current) "  ✓" else "", style = MaterialTheme.typography.bodyLarge)
                }
            }
            SectionGap()
            ClockPage(vm, settings)
        }
        "Font" -> {
            FontsPage(vm, settings)
        }
        "Colors" -> ColorsPage(vm, settings)
        "Global" -> {
            SwitchRow(
                "Hide status bar",
                style.hideStatusBar,
                subtitle = "Swipe down from the top edge to see it for a moment.",
            ) { v -> vm.updateStyle { it.copy(hideStatusBar = v) } }
            SliderRow("Dim wallpaper", style.dim, 0..90, step = 5, suffix = "%") { v -> vm.updateStyle { it.copy(dim = v) } }
            GlossyDimRow(vm, style)
        }
        "Save" -> {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Theme name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Hint("Saves the wallpaper, icons (with any you changed one by one), clock, fonts, colors and global settings you see now.")
        }
    }

    SectionGap()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { if (step == 0) onFinish() else step-- }) { Text(if (step == 0) "Cancel" else "Back") }
        Text("", modifier = Modifier.weight(1f))
        if (step < STEPS.lastIndex) {
            Button(onClick = { step++ }) { Text("Next") }
        } else {
            Button(onClick = {
                scope.launch {
                    vm.saveTheme(name, existing?.id)
                    onFinish()
                }
            }) { Text("Save theme") }
        }
    }
}
