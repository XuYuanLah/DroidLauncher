package com.xuyuanlah.droidlauncher.ui.settings

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xuyuanlah.droidlauncher.data.Align
import com.xuyuanlah.droidlauncher.data.AppListLogic
import com.xuyuanlah.droidlauncher.data.AppSort
import com.xuyuanlah.droidlauncher.data.BackgroundKind
import com.xuyuanlah.droidlauncher.data.City
import com.xuyuanlah.droidlauncher.data.ClockStyle
import com.xuyuanlah.droidlauncher.data.Folder
import com.xuyuanlah.droidlauncher.data.FolderLogic
import com.xuyuanlah.droidlauncher.data.HomeElement
import com.xuyuanlah.droidlauncher.data.HomeSettings
import com.xuyuanlah.droidlauncher.data.IconShape
import com.xuyuanlah.droidlauncher.data.IconStyle
import com.xuyuanlah.droidlauncher.data.RailSide
import com.xuyuanlah.droidlauncher.data.Style
import com.xuyuanlah.droidlauncher.data.ThemeMode
import com.xuyuanlah.droidlauncher.data.moveElement
import com.xuyuanlah.droidlauncher.notifications.NotificationPreviewService
import com.xuyuanlah.droidlauncher.ui.home.HomeViewModel
import com.xuyuanlah.droidlauncher.ui.home.NameDialog
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Asks for a runtime permission and re-reads grants when the dialog closes. */
@Composable
private fun rememberPermissionRequest(vm: HomeViewModel): (String) -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refresh() }
    return { permission -> launcher.launch(permission) }
}

@Composable
fun HomePage(vm: HomeViewModel, settings: HomeSettings) {
    val context = LocalContext.current
    val grants by vm.grants.collectAsStateWithLifecycle()
    val request = rememberPermissionRequest(vm)
    val style = settings.style

    SectionTitle("Show")
    HomeElement.entries.forEach { element ->
        val on = element in settings.visible
        SwitchRow(element.label, on) { visible ->
            vm.setVisible(element, visible)
            // Ask for a line's permission only when the user turns that line on.
            if (visible) {
                when {
                    element == HomeElement.Weather && settings.weatherCity == null && !grants.location ->
                        request(Manifest.permission.ACCESS_COARSE_LOCATION)
                    element == HomeElement.NextEvent && !grants.calendar -> request(Manifest.permission.READ_CALENDAR)
                    (element == HomeElement.Notification || element == HomeElement.Music) && !grants.notifications ->
                        NotificationPreviewService.openAccessSettings(context)
                }
            }
        }
        if (on && element == HomeElement.Weather && settings.weatherCity == null && !grants.location) {
            GrantRow("Needs approximate location, or pick a city under Weather.", "Allow") {
                request(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        }
        if (on && element == HomeElement.NextEvent && !grants.calendar) {
            GrantRow("Needs calendar access to show today's next event.", "Allow") {
                request(Manifest.permission.READ_CALENDAR)
            }
        }
        if (on && element == HomeElement.Notification && !grants.notifications) {
            NotificationGrantRow()
        }
        if (on && element == HomeElement.Music && !grants.notifications) {
            NotificationGrantRow("Music controls read what's playing through Notification access.")
        }
    }

    HorizontalDivider(Modifier.padding(vertical = 12.dp))
    SectionTitle("Order")
    Hint("Weather shares the date's line. Favorites always come last.")
    style.order.forEachIndexed { index, element ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (element == HomeElement.Date) "Date and weather" else element.label,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            TextButton(enabled = index > 0, onClick = { vm.updateStyle { it.copy(order = moveElement(it.order, element, -1)) } }) {
                Text("Up")
            }
            TextButton(
                enabled = index < style.order.lastIndex,
                onClick = { vm.updateStyle { it.copy(order = moveElement(it.order, element, 1)) } },
            ) { Text("Down") }
        }
    }

    HorizontalDivider(Modifier.padding(vertical = 12.dp))
    SectionTitle("Layout")
    ChoiceRows(Align.entries, style.align, { it.label }) { a -> vm.updateStyle { it.copy(align = a) } }
    SliderRow("Distance from top", style.verticalPosition, 0..60, suffix = "%") { v ->
        vm.updateStyle { it.copy(verticalPosition = v) }
    }
    SliderRow("Space between rows", style.spacing, 0..32, suffix = " dp") { v -> vm.updateStyle { it.copy(spacing = v) } }
}

@Composable
internal fun NotificationGrantRow(lead: String = "Needs Notification access.") {
    val context = LocalContext.current
    GrantRow(
        "$lead If Android says the setting is restricted, open App info, " +
            "tap the menu and choose Allow restricted settings, then try again.",
        "Open",
    ) { NotificationPreviewService.openAccessSettings(context) }
}

@Composable
fun ClockPage(vm: HomeViewModel, settings: HomeSettings) {
    val style = settings.style
    SwitchRow("24-hour time", settings.use24Hour, vm::setUse24Hour)
    SwitchRow("Show seconds", style.clockSeconds) { v -> vm.updateStyle { it.copy(clockSeconds = v) } }
    SectionTitle("Clock style")
    ChoiceRows(ClockStyle.entries, style.clockStyle, { it.label }) { c -> vm.updateStyle { it.copy(clockStyle = c) } }
    SectionTitle("Date format")
    val now = remember { LocalDateTime.now() }
    ChoiceRows(Style.DATE_FORMATS, style.dateFormat, { now.format(DateTimeFormatter.ofPattern(it)) }) { f ->
        vm.updateStyle { it.copy(dateFormat = f) }
    }
    Hint("Tap the clock on the home screen to open your alarms.")
}

@Composable
fun WeatherPage(vm: HomeViewModel, settings: HomeSettings) {
    SwitchRow("Fahrenheit (°F)", settings.weatherFahrenheit, vm::setWeatherFahrenheit)
    CityPicker(settings.weatherCity, vm::setWeatherCity, vm::searchCity)
    WeatherAppRow(vm, settings)
    Hint("Weather comes from Open-Meteo, the launcher's only network request. Location is rounded to about 1 km.")
}

@Composable
fun NotificationsPage(vm: HomeViewModel, settings: HomeSettings) {
    val grants by vm.grants.collectAsStateWithLifecycle()
    SwitchRow("Show sender and message", settings.notificationContent, vm::setNotificationContent)
    Hint("Off shows only the app name and time. Tap the preview to open it, swipe it sideways to dismiss it.")
    if (!grants.notifications) NotificationGrantRow()

    HorizontalDivider(Modifier.padding(vertical = 12.dp))
    SectionTitle("Apps that may show a preview")
    val apps by vm.apps.collectAsStateWithLifecycle()
    // One switch per app package; an app with several launcher entries appears once.
    val packages = remember(apps) { apps.distinctBy { it.component.packageName } }
    packages.forEach { app ->
        val pkg = app.component.packageName
        SwitchRow(app.label, pkg !in settings.notificationBlocked) { allowed -> vm.setNotificationBlocked(pkg, !allowed) }
    }
}

@Composable
fun ColorsPage(vm: HomeViewModel, settings: HomeSettings) {
    val style = settings.style
    SectionTitle("Theme")
    ChoiceRows(ThemeMode.entries, style.themeMode, { it.label }) { m -> vm.updateStyle { it.copy(themeMode = m) } }
    HorizontalDivider(Modifier.padding(vertical = 12.dp))
    ColorRow("Text color", style.textColor, allowAuto = true) { c -> vm.updateStyle { it.copy(textColor = c) } }
    ColorRow("Accent color", style.accentColor, allowAuto = true) { c -> vm.updateStyle { it.copy(accentColor = c) } }
    SwitchRow("Accent from wallpaper (Material You)", style.wallpaperColors) { v ->
        vm.updateStyle { it.copy(wallpaperColors = v) }
    }
    Hint("Auto text is white on dark and near-black on light. A chosen accent wins over the wallpaper's.")
}

@Composable
fun BackgroundPage(vm: HomeViewModel, settings: HomeSettings) {
    val style = settings.style
    val scope = rememberCoroutineScope()
    var failed by remember { mutableStateOf(false) }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { failed = !vm.setBackgroundImage(uri) }
    }

    ChoiceRows(BackgroundKind.entries, style.background, { it.label }) { kind ->
        if (kind == BackgroundKind.Image && vm.backgroundImage.value == null) {
            pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } else {
            vm.updateStyle { it.copy(background = kind) }
        }
    }
    when (style.background) {
        BackgroundKind.Image -> {
            TextButton(onClick = {
                pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { Text("Pick another image") }
            if (failed) Hint("That image could not be read.")
            SliderRow("Blur", style.imageBlur, 0..25, suffix = " dp") { v -> vm.updateStyle { it.copy(imageBlur = v) } }
            SliderRow("Dim", style.dim, 0..90, step = 5, suffix = "%") { v -> vm.updateStyle { it.copy(dim = v) } }
            Hint("The image is cropped to fill the screen from its center.")
        }
        BackgroundKind.Wallpaper ->
            SliderRow("Dim", style.dim, 0..90, step = 5, suffix = "%") { v -> vm.updateStyle { it.copy(dim = v) } }
        BackgroundKind.Solid ->
            ColorRow("Color", style.backgroundColor, allowAuto = false) { c ->
                c?.let { vm.updateStyle { s -> s.copy(backgroundColor = it) } }
            }
        BackgroundKind.Gradient -> {
            ColorRow("Top color", style.backgroundColor, allowAuto = false) { c ->
                c?.let { vm.updateStyle { s -> s.copy(backgroundColor = it) } }
            }
            ColorRow("Bottom color", style.backgroundColor2, allowAuto = false) { c ->
                c?.let { vm.updateStyle { s -> s.copy(backgroundColor2 = it) } }
            }
        }
    }
}

@Composable
fun AppsPage(vm: HomeViewModel, settings: HomeSettings) {
    val style = settings.style
    val hiddenApps by vm.hiddenApps.collectAsStateWithLifecycle()
    SectionTitle("Favorites")
    SliderRow("Slots", style.favoriteSlots, 1..9) { v -> vm.updateStyle { it.copy(favoriteSlots = v) } }
    SwitchRow("Show labels", style.favoriteLabels) { v -> vm.updateStyle { it.copy(favoriteLabels = v) } }
    SwitchRow("Show icons", style.favoriteIcons) { v -> vm.updateStyle { it.copy(favoriteIcons = v) } }
    Hint("Long press a favorite to move it up or down.")

    HorizontalDivider(Modifier.padding(vertical = 12.dp))
    SectionTitle("A-Z list order")
    ChoiceRows(AppSort.entries, style.appSort, { it.label }) { sort -> vm.updateStyle { it.copy(appSort = sort) } }
    Hint("Most used counts launches from this launcher. The letters still jump to the first app under each letter.")

    HorizontalDivider(Modifier.padding(vertical = 12.dp))
    SectionTitle("Search")
    SwitchRow("Quick actions", style.quickActions) { v -> vm.updateStyle { it.copy(quickActions = v) } }
    Hint("Type a phone number to call it, a sum like 12*3 to see the result, \"timer 5m\" to start a timer, or anything to search the web.")

    HorizontalDivider(Modifier.padding(vertical = 12.dp))
    SectionTitle("Hidden apps")
    if (hiddenApps.isEmpty()) {
        Hint("None. Long press an app and choose Hide to keep it out of the A-Z list.")
    } else {
        Hint("Hidden apps stay out of the A-Z list but still come up in search. Tap one here to open it.")
    }
    hiddenApps.forEach { app ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                app.label,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .weight(1f)
                    .clickable { vm.launch(app) }
                    .padding(vertical = 10.dp),
            )
            TextButton(onClick = { vm.setHidden(app, false) }) { Text("Unhide") }
        }
    }
}

@Composable
fun RailPage(vm: HomeViewModel, settings: HomeSettings) {
    val style = settings.style
    SectionTitle("Side")
    ChoiceRows(RailSide.entries, style.railSide, { it.label }) { side -> vm.updateStyle { it.copy(railSide = side) } }
    SliderRow("Letter size", style.railLetterSize, 8..20, suffix = " sp") { v -> vm.updateStyle { it.copy(railLetterSize = v) } }
    SwitchRow("Wave effect", style.railWave) { v -> vm.updateStyle { it.copy(railWave = v) } }
    Hint("Letters near your finger swell and bow out, and a large bubble shows the current letter.")
    SwitchRow("Haptic tick per letter", style.railHaptics) { v -> vm.updateStyle { it.copy(railHaptics = v) } }
    SwitchRow("Sound per letter", style.railSound) { v -> vm.updateStyle { it.copy(railSound = v) } }
    Hint("A soft tick as each letter passes under your finger. The sound is a quiet click, even with touch sounds off.")
    SwitchRow("Always show letters", style.railAlwaysVisible) { v -> vm.updateStyle { it.copy(railAlwaysVisible = v) } }
    Hint("When off, the letters appear while you touch the edge or browse the A-Z list.")
}

@Composable
fun IconsPage(vm: HomeViewModel, settings: HomeSettings) {
    val style = settings.style
    val packs = remember { vm.installedIconPacks() }
    ChoiceRows(IconStyle.entries, style.iconStyle, { it.label }) { s ->
        vm.updateStyle { it.copy(iconStyle = s, iconPack = it.iconPack ?: packs.firstOrNull()?.packageName) }
    }
    if (style.iconStyle == IconStyle.Pack) {
        SectionTitle("Icon pack")
        if (packs.isEmpty()) {
            Hint("No icon packs installed. Any pack made for Nova or ADW launchers works.")
        } else {
            var packQuery by remember { mutableStateOf("") }
            if (packs.size > 5) {
                OutlinedTextField(
                    value = packQuery,
                    onValueChange = { packQuery = it },
                    label = { Text("Search installed packs") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            val shownPacks = AppListLogic.search(packs, packQuery) { it.label }
            ChoiceRows(shownPacks.map { it.packageName }, style.iconPack ?: "", { pkg -> packs.first { it.packageName == pkg }.label }) {
                pkg -> vm.updateStyle { it.copy(iconPack = pkg) }
            }
            Hint("Apps the pack does not cover keep their own icon.")
        }
    }
    if (style.iconStyle == IconStyle.Themed) {
        Hint("Uses each app's monochrome icon in your text color. Apps without one are shown in grey.")
    }
    HorizontalDivider(Modifier.padding(vertical = 12.dp))
    SliderRow("Icon size", style.iconSize, 16..64, step = 2, suffix = " dp") { v -> vm.updateStyle { it.copy(iconSize = v) } }
    SectionTitle("Shape")
    ChoiceRows(IconShape.entries, style.iconShape, { it.label }) { shape -> vm.updateStyle { it.copy(iconShape = shape) } }
    Hint("To change one app's icon, long press it and choose Change icon, or use Themes, App icons step.")
}

@Composable
fun FoldersPage(vm: HomeViewModel, settings: HomeSettings) {
    val all by vm.searchableApps.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Folder?>(null) }
    var editing by remember { mutableStateOf<String?>(null) }

    if (settings.folders.isEmpty()) Hint("No folders yet. Folders show at the top of the A-Z list and can be added to favorites.")
    settings.folders.forEach { folder ->
        val favorite = FolderLogic.favoriteKey(folder.id) in settings.favorites
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Text(folder.name, style = MaterialTheme.typography.bodyLarge)
            Hint("${folder.apps.size} apps" + if (favorite) ", in favorites" else "")
            Row {
                TextButton(onClick = { editing = folder.id }) { Text("Apps") }
                TextButton(onClick = { renaming = folder }) { Text("Rename") }
                TextButton(onClick = { vm.toggleFolderFavorite(folder.id) }) { Text(if (favorite) "Unfavorite" else "Favorite") }
                TextButton(onClick = { vm.deleteFolder(folder.id) }) { Text("Delete") }
            }
        }
    }
    TextButton(onClick = { creating = true }) { Text("New folder") }
    Hint("You can also long press any app and choose Add to folder.")

    if (creating) {
        NameDialog("New folder", "", onSave = { name -> editing = vm.createFolder(name); creating = false }, onDismiss = { creating = false })
    }
    renaming?.let { folder ->
        NameDialog("Rename folder", folder.name, onSave = { vm.renameFolder(folder.id, it); renaming = null }, onDismiss = { renaming = null })
    }
    editing?.let { id ->
        val members = settings.folders.firstOrNull { it.id == id }?.apps.orEmpty()
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Apps in folder") },
            text = {
                Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                    all.forEach { app ->
                        val inside = app.key in members
                        Row(
                            Modifier.fillMaxWidth().clickable { vm.setInFolder(id, app, !inside) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = inside, onCheckedChange = { vm.setInFolder(id, app, it) })
                            Text(app.label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { editing = null }) { Text("Done") } },
        )
    }
}

/** Current location or a fixed city, found by name through Open-Meteo geocoding. */
@Composable
private fun CityPicker(city: City?, onSetCity: (City?) -> Unit, onSearch: suspend (String) -> List<City>) {
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<City>?>(null) }
    var searching by remember { mutableStateOf(false) }

    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "Location: ${city?.name ?: "current location"}",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        if (city != null) TextButton(onClick = { onSetCity(null) }) { Text("Use current") }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Fixed city") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            enabled = query.isNotBlank() && !searching,
            onClick = {
                searching = true
                scope.launch {
                    results = onSearch(query)
                    searching = false
                }
            },
        ) { Text("Search") }
    }
    results?.let { found ->
        if (found.isEmpty()) Hint("No places found, or no connection.")
        Column {
            found.forEach { place ->
                Text(
                    place.name,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSetCity(place)
                            results = null
                            query = ""
                        }
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                )
            }
        }
    }
}

@Composable
fun MusicPage(vm: HomeViewModel, settings: HomeSettings) {
    val style = settings.style
    val grants by vm.grants.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val on = HomeElement.Music in settings.visible
    SwitchRow("Show the player on the home screen", on) { v ->
        vm.setVisible(HomeElement.Music, v)
        if (v && !grants.notifications) NotificationPreviewService.openAccessSettings(context)
    }
    if (on && !grants.notifications) {
        NotificationGrantRow("The player reads what's playing through Notification access.")
    }
    HorizontalDivider(Modifier.padding(vertical = 12.dp))
    SwitchRow("Cover art background", style.musicArt) { v -> vm.updateStyle { it.copy(musicArt = v) } }
    Hint("Blurs the album cover behind the player, with white text on top.")
    SwitchRow("Progress bar", style.musicProgress) { v -> vm.updateStyle { it.copy(musicProgress = v) } }
    Hint("Shows elapsed and total time. Tap the bar to jump, when the music app allows it.")
    SwitchRow("Lyrics", style.musicLyrics) { v -> vm.updateStyle { it.copy(musicLyrics = v) } }
    Hint(
        "Synced lyrics come from LRCLIB (lrclib.net), a free community library: the song's title, artist, " +
            "album and length are sent to look them up. Popular songs are usually there, but less known or " +
            "very new songs often are not. Tap the lyrics to read them all and jump to a line.",
    )
}
