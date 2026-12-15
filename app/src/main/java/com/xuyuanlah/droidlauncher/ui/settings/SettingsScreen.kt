package com.xuyuanlah.droidlauncher.ui.settings

import android.appwidget.AppWidgetProviderInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xuyuanlah.droidlauncher.data.FontIds
import com.xuyuanlah.droidlauncher.data.HomeElement
import com.xuyuanlah.droidlauncher.ui.home.HomeViewModel

/** The settings sections, each its own page so no page gets long. */
enum class SettingsPage(val title: String) {
    Themes("Themes"),
    Home("Home screen"),
    Clock("Clock and date"),
    Weather("Weather"),
    Music("Music player"),
    Widget("Widget"),
    Notifications("Notification preview"),
    Fonts("Fonts"),
    Colors("Colors and theme"),
    Background("Background"),
    Apps("Favorites and app list"),
    Folders("Folders"),
    ScreenTime("Screen time nudges"),
    Rail("A-Z rail"),
    Icons("App icons"),
    Gestures("Gestures"),
    Backup("Backup and restore"),
}

/** The main settings list, in groups. Every [SettingsPage] appears in exactly one group. */
private val SETTINGS_GROUPS = listOf(
    "Personalize" to listOf(SettingsPage.Themes, SettingsPage.Fonts, SettingsPage.Colors, SettingsPage.Background, SettingsPage.Icons),
    "Home screen" to listOf(SettingsPage.Home, SettingsPage.Clock, SettingsPage.Weather, SettingsPage.Music, SettingsPage.Widget, SettingsPage.Notifications),
    "Apps" to listOf(SettingsPage.Apps, SettingsPage.Folders, SettingsPage.ScreenTime, SettingsPage.Rail),
    "More" to listOf(SettingsPage.Gestures, SettingsPage.Backup),
)

/**
 * Settings: a list of sections and one page per section. Every change applies to the home screen
 * immediately, so the home screen behind is the preview.
 */
@Composable
fun SettingsScreen(
    vm: HomeViewModel,
    isDefaultHome: Boolean,
    onRequestDefaultHome: () -> Unit,
    onClose: () -> Unit,
    /** Binds and places the picked widget; only the activity can run that flow. */
    onPickWidget: (AppWidgetProviderInfo) -> Unit,
) {
    var page by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    BackHandler { if (page != null) page = null else onClose() }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val style = settings.style

    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                // Each page keeps its own scroll position, and a newly opened page starts at the top.
                .verticalScroll(key(page) { rememberScrollState() })
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    page?.title ?: "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f),
                )
                if (page != null) TextButton(onClick = { page = null }) { Text("Back") }
                TextButton(onClick = onClose) { Text("Done") }
            }

            when (page) {
                null -> {
                    if (!isDefaultHome) {
                        Button(onClick = onRequestDefaultHome, modifier = Modifier.fillMaxWidth()) {
                            Text("Set DroidLauncher as the default home app")
                        }
                    }
                    val summaries = mapOf(
                        SettingsPage.Themes to "Create, edit and apply saved looks (${settings.themes.size} saved)",
                        SettingsPage.Home to "Show, hide and order elements (incl. music controls); alignment and position",
                        SettingsPage.Clock to if (settings.use24Hour) "24-hour" else "12-hour",
                        SettingsPage.Weather to (settings.weatherCity?.name ?: "Current location") +
                            if (settings.weatherFahrenheit) ", °F" else ", °C",
                        SettingsPage.Music to if (HomeElement.Music !in settings.visible) {
                            "Off"
                        } else {
                            listOfNotNull(
                                "On",
                                "cover art".takeIf { style.musicArt },
                                "lyrics".takeIf { style.musicLyrics },
                            ).joinToString(", ")
                        },
                        SettingsPage.Widget to (settings.widgetId?.let { id -> vm.widgets.info(id)?.loadLabel(LocalContext.current.packageManager) } ?: "None"),
                        SettingsPage.ScreenTime to if (settings.nudges) "On, ${settings.distracting.size} distracting apps" else "Off",
                        SettingsPage.Notifications to if (settings.notificationContent) "Sender and message" else "App name only",
                        SettingsPage.Fonts to listOf(style.clockText.font, style.infoText.font, style.labelText.font)
                            .distinct().joinToString(", ") { FontIds.displayName(it) },
                        SettingsPage.Colors to style.themeMode.label,
                        SettingsPage.Background to style.background.label,
                        SettingsPage.Apps to "${style.favoriteSlots} favorite slots, ${settings.hidden.size} hidden",
                        SettingsPage.Folders to "${settings.folders.size} folders",
                        SettingsPage.Rail to "${style.railSide.label} side",
                        SettingsPage.Icons to style.iconStyle.label,
                        SettingsPage.Gestures to "Swipes and double tap",
                        SettingsPage.Backup to "Save or restore all settings as a file",
                    )
                    SETTINGS_GROUPS.forEach { (group, pages) ->
                        SectionTitle(group)
                        pages.forEach { entry -> NavRow(entry.title, summaries[entry]) { page = entry } }
                    }
                    val context = LocalContext.current
                    val version = remember {
                        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
                    }
                    Hint("DroidLauncher ${version.orEmpty()}")
                }
                SettingsPage.Themes -> ThemesPage(vm, settings)
                SettingsPage.Home -> HomePage(vm, settings)
                SettingsPage.Clock -> ClockPage(vm, settings)
                SettingsPage.Weather -> WeatherPage(vm, settings)
                SettingsPage.Music -> MusicPage(vm, settings)
                SettingsPage.Notifications -> NotificationsPage(vm, settings)
                SettingsPage.Fonts -> FontsPage(vm, settings)
                SettingsPage.Colors -> ColorsPage(vm, settings)
                SettingsPage.Background -> BackgroundPage(vm, settings)
                SettingsPage.Apps -> AppsPage(vm, settings)
                SettingsPage.Folders -> FoldersPage(vm, settings)
                SettingsPage.ScreenTime -> ScreenTimePage(vm, settings)
                SettingsPage.Widget -> WidgetPage(vm, settings, onPickWidget)
                SettingsPage.Rail -> RailPage(vm, settings)
                SettingsPage.Icons -> IconsPage(vm, settings)
                SettingsPage.Gestures -> GesturesPage(vm, settings)
                SettingsPage.Backup -> BackupPage(vm)
            }
        }
    }
}
