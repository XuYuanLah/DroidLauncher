package com.xuyuanlah.droidlauncher.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xuyuanlah.droidlauncher.data.AppEntry
import com.xuyuanlah.droidlauncher.data.AppListLogic
import com.xuyuanlah.droidlauncher.data.HomeSettings
import com.xuyuanlah.droidlauncher.data.IconPack
import com.xuyuanlah.droidlauncher.ui.home.HomeViewModel

/**
 * Change one app's icon: from any installed icon pack (searchable grid), from a photo, or back to
 * the default. Saving a theme keeps these icons with it, and applying the theme brings them back.
 */
@Composable
fun AppIconEditor(vm: HomeViewModel, settings: HomeSettings) {
    val apps by vm.searchableApps.collectAsStateWithLifecycle()
    val iconVersion by vm.iconVersion.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var target by remember { mutableStateOf<AppEntry?>(null) }
    var photoTarget by remember { mutableStateOf<AppEntry?>(null) }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val app = photoTarget
        if (uri != null && app != null) vm.setCustomIcon(app, uri)
        photoTarget = null
    }
    val iconPx = with(LocalDensity.current) { 32.dp.roundToPx() }

    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text("Find an app") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    val shown = remember(apps, query) { if (query.isBlank()) apps else AppListLogic.search(apps, query) { it.label } }
    // A short list keeps the page fast; searching narrows it to the app you want.
    shown.take(40).forEach { app ->
        val icon by produceState<ImageBitmap?>(null, app.key, iconVersion, settings.style.iconStyle) {
            value = vm.appRepository.icons.icon(app, iconPx, settings.style.iconStyle, android.graphics.Color.GRAY, settings.style.iconPack)
                ?.asImageBitmap()
        }
        Row(
            Modifier.bubble(onClick = { target = app }),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(32.dp)) { icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(32.dp)) } }
            Spacer(Modifier.width(12.dp))
            Text(app.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (vm.appRepository.icons.hasCustom(app)) Hint("custom")
        }
    }
    if (shown.size > 40) Hint("Type to find more apps.")

    target?.let { app ->
        IconSourceDialog(
            vm = vm,
            app = app,
            onPhoto = {
                photoTarget = app
                target = null
                pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onDone = { target = null },
        )
    }
}

@Composable
private fun IconSourceDialog(vm: HomeViewModel, app: AppEntry, onPhoto: () -> Unit, onDone: () -> Unit) {
    val packs = remember { vm.installedIconPacks() }
    var pack by remember { mutableStateOf<IconPack?>(null) }

    val chosen = pack
    if (chosen != null) {
        PackIconGrid(vm, chosen, app, onPick = { name -> vm.setIconFromPack(app, chosen.packageName, name); onDone() }, onBack = { pack = null })
        return
    }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(app.label) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                DialogChoice("Choose from photos", onPhoto)
                packs.forEach { p -> DialogChoice("Choose from ${p.label}") { pack = p } }
                if (packs.isEmpty()) Hint("No icon packs installed. Packs made for Nova or ADW launchers work.")
                if (vm.appRepository.icons.hasCustom(app)) {
                    DialogChoice("Reset to default") { vm.resetIcon(app); onDone() }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("Cancel") } },
    )
}

/** Every icon in [pack], searchable by name, with the app's own name prefilled as the search. */
@Composable
private fun PackIconGrid(vm: HomeViewModel, pack: IconPack, app: AppEntry, onPick: (String) -> Unit, onBack: () -> Unit) {
    val names by produceState<List<String>?>(null, pack) { value = vm.packIconNames(pack.packageName) }
    var query by remember { mutableStateOf(app.label.lowercase().substringBefore(' ')) }
    val iconPx = with(LocalDensity.current) { 48.dp.roundToPx() }

    AlertDialog(
        onDismissRequest = onBack,
        title = { Text(pack.label) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search icons") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                val all = names
                if (all == null) {
                    Hint("Loading icons…")
                } else {
                    val q = AppListLogic.fold(query.trim()).replace(" ", "_")
                    val shown = if (q.isEmpty()) all else all.filter { q in AppListLogic.fold(it) }
                    if (shown.isEmpty()) Hint("No icons match. Clear the search to see all ${all.size}.")
                    LazyVerticalGrid(columns = GridCells.Adaptive(56.dp), modifier = Modifier.heightIn(max = 360.dp)) {
                        items(shown, key = { it }) { name ->
                            val icon by produceState<ImageBitmap?>(null, name) {
                                value = vm.packIcon(pack.packageName, name, iconPx)?.asImageBitmap()
                            }
                            Box(
                                Modifier.padding(4.dp).size(48.dp).clickable { onPick(name) },
                                contentAlignment = Alignment.Center,
                            ) {
                                icon?.let { Image(it, contentDescription = name, modifier = Modifier.size(48.dp)) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onBack) { Text("Back") } },
    )
}

@Composable
private fun DialogChoice(label: String, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
    )
}
