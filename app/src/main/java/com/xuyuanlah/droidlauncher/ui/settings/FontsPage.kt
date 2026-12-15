package com.xuyuanlah.droidlauncher.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.xuyuanlah.droidlauncher.ui.theme.LocalLook
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xuyuanlah.droidlauncher.data.FontIds
import com.xuyuanlah.droidlauncher.data.GoogleFontsLogic
import com.xuyuanlah.droidlauncher.data.HomeSettings
import com.xuyuanlah.droidlauncher.data.Style
import com.xuyuanlah.droidlauncher.data.TextSpec
import com.xuyuanlah.droidlauncher.ui.home.HomeViewModel
import com.xuyuanlah.droidlauncher.ui.theme.family
import kotlinx.coroutines.launch

/** Font, size and weight for the clock, the info lines, app labels and song lyrics, plus imported fonts. */
@Composable
fun FontsPage(vm: HomeViewModel, settings: HomeSettings) {
    val style = settings.style
    val imported by vm.importedFonts.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var importFailed by remember { mutableStateOf(false) }
    var browsing by remember { mutableStateOf(false) }
    val pickFont = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { importFailed = vm.importFont(uri) == null }
    }

    val look = LocalLook.current
    FontPreview(vm, Modifier.padding(bottom = 4.dp))
    Hint("Preview of your home screen. It changes as you edit below.")
    ColorRow("Text color", style.textColor, allowAuto = true) { c -> vm.updateStyle { it.copy(textColor = c) } }
    SectionGap()
    // Each section also shows a line in its own font, so the change is visible next to the sliders.
    TextSpecEditor(
        "Clock", style.clockText, vm, imported, sizes = 32..160,
        sample = "12:45", sampleStyle = look.clock.copy(fontSize = look.clock.fontSize * 0.6f),
    ) { spec -> { s: Style -> s.copy(clockText = spec) } }
    SectionGap()
    TextSpecEditor(
        "Info lines", style.infoText, vm, imported, sizes = 10..32,
        sample = "Mon, 15 Dec · 28° Clear", sampleStyle = look.info.copy(color = look.dimText),
    ) { spec -> { s: Style -> s.copy(infoText = spec) } }
    SectionGap()
    TextSpecEditor(
        "App labels", style.labelText, vm, imported, sizes = 10..32,
        sample = "Messages", sampleStyle = look.label,
    ) { spec -> { s: Style -> s.copy(labelText = spec) } }
    SectionGap()
    TextSpecEditor(
        "Song lyrics", style.lyricsText, vm, imported, sizes = 10..32,
        sample = "And the stars look very different today", sampleStyle = look.lyrics,
    ) { spec -> { s: Style -> s.copy(lyricsText = spec) } }

    SectionGap()
    SectionTitle("Your fonts")
    imported.forEach { name ->
        val id = FontIds.fileId(name)
        Row(Modifier.bubble(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    FontIds.displayName(id),
                    style = MaterialTheme.typography.bodyLarge,
                    fontFamily = remember(id) { family(id, 400, vm.fontRepository) },
                )
                Subtitle(if (name.endsWith(GoogleFontsLogic.FAMILY_SUFFIX)) "From Google Fonts" else "Imported file")
            }
            TextButton(onClick = { vm.deleteFont(id) }) { Text("Delete") }
        }
    }
    if (imported.isEmpty()) Hint("Fonts you download or import show up here and in every font list above.")
    TextButton(onClick = { browsing = true }) { Text("Browse Google Fonts") }
    // Font files come with many MIME types depending on the app that serves them.
    TextButton(onClick = { pickFont.launch(arrayOf("font/*", "application/x-font-ttf", "application/x-font-otf", "application/octet-stream")) }) {
        Text("Import a .ttf or .otf file")
    }
    if (importFailed) Hint("That file is not a font Android can read.")
    Hint("Bundled fonts are under the SIL Open Font License.")

    if (browsing) GoogleFontsBrowser(vm, onDismiss = { browsing = false })
}

@Composable
private fun TextSpecEditor(
    title: String,
    spec: TextSpec,
    vm: HomeViewModel,
    imported: List<String>,
    sizes: IntRange,
    sample: String,
    sampleStyle: TextStyle,
    change: (TextSpec) -> (Style) -> Style,
) {
    var choosing by remember { mutableStateOf(false) }
    SectionTitle(title)
    // Drawn on a soft card in the home text color, since that color may not read on the settings background.
    Text(
        sample,
        style = sampleStyle,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (LocalLook.current.dark) Color(0xFF1E2630) else Color(0xFFE6EBF0))
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
    NavRow("Font", FontIds.displayName(spec.font)) { choosing = true }
    SliderRow("Size", spec.size, sizes, suffix = " sp") { v -> vm.updateStyle(change(spec.copy(size = v))) }
    SliderRow("Weight", spec.weight, 100..900, step = 100) { v -> vm.updateStyle(change(spec.copy(weight = v))) }

    if (choosing) {
        FontDialog(
            selected = spec.font,
            weight = spec.weight,
            imported = imported,
            vm = vm,
            onPick = { id ->
                vm.updateStyle(change(spec.copy(font = id)))
                choosing = false
            },
            onDismiss = { choosing = false },
        )
    }
}

/** Every font, each name drawn in its own face. */
@Composable
private fun FontDialog(
    selected: String,
    weight: Int,
    imported: List<String>,
    vm: HomeViewModel,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val ids = FontIds.SYSTEM.keys.toList() + FontIds.BUNDLED.keys.toList() + imported.map(FontIds::fileId)
    var browsing by remember { mutableStateOf(false) }
    if (browsing) {
        // Picking a family here downloads it if needed and uses it right away.
        GoogleFontsBrowser(vm, onDismiss = { browsing = false }, onUse = { id -> browsing = false; onPick(id) })
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Font") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text(
                    "Get more from Google Fonts…",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { browsing = true }
                        .padding(vertical = 10.dp),
                )
                ids.forEach { id ->
                    Text(
                        text = FontIds.displayName(id) + if (id == selected) "  ✓" else "",
                        fontFamily = remember(id, weight) { family(id, weight, vm.fontRepository) },
                        fontWeight = FontWeight(weight),
                        fontSize = 20.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(id) }
                            .padding(vertical = 10.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
