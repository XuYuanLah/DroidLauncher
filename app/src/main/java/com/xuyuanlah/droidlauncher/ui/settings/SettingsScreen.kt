package com.xuyuanlah.droidlauncher.ui.settings

import android.appwidget.AppWidgetProviderInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ripple
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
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
enum class SettingsPage(val title: String, val glyph: String) {
    Themes("Themes", "✦"),
    Home("Home screen", "⌂"),
    Clock("Clock and date", "◷"),
    Weather("Weather", "☁"),
    Music("Music player", "♪"),
    CustomWidgets("Custom widgets", "◰"),
    Widget("App widget", "▢"),
    Notifications("Notification preview", "◔"),
    Fonts("Fonts", "Aa"),
    Colors("Colors and theme", "◐"),
    Background("Background", "▦"),
    Apps("Favorites and app list", "★"),
    Folders("Folders", "▤"),
    ScreenTime("Screen time nudges", "⧗"),
    Rail("A-Z rail", "Az"),
    Icons("App icons", "◉"),
    Gestures("Gestures", "↕"),
    Backup("Backup and restore", "⇅"),
}

/** The main settings list, in groups. Every [SettingsPage] appears in exactly one group. */
private val SETTINGS_GROUPS = listOf(
    "Personalize" to listOf(SettingsPage.Themes, SettingsPage.Fonts, SettingsPage.Colors, SettingsPage.Background, SettingsPage.Icons),
    "Home screen" to listOf(SettingsPage.Home, SettingsPage.Clock, SettingsPage.Weather, SettingsPage.Music, SettingsPage.CustomWidgets, SettingsPage.Widget, SettingsPage.Notifications),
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

    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                // Each page keeps its own scroll position, and a newly opened page starts at the top.
                .verticalScroll(key(page) { rememberScrollState() })
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (page != null) RoundButton("‹", "Back") { page = null }
                Text(
                    page?.title ?: "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                FilledTonalButton(onClick = onClose) { Text("Done") }
            }

            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    val forward = targetState != null
                    (
                        fadeIn(tween(220)) +
                            scaleIn(spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.94f) +
                            slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { w -> if (forward) w / 6 else -w / 6 }
                        ) togetherWith fadeOut(tween(120))
                },
                label = "settings page",
            ) { shown ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PageContent(shown, vm, isDefaultHome, onRequestDefaultHome, onPickWidget) { page = it }
                }
            }
        }
    }
}

@Composable
private fun PageContent(
    page: SettingsPage?,
    vm: HomeViewModel,
    isDefaultHome: Boolean,
    onRequestDefaultHome: () -> Unit,
    onPickWidget: (AppWidgetProviderInfo) -> Unit,
    open: (SettingsPage) -> Unit,
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val style = settings.style
    when (page) {
        null -> {
            if (!isDefaultHome) {
                Button(
                    onClick = onRequestDefaultHome,
                    // Grows with large text instead of clipping it.
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text("Set DroidLauncher as the default home app")
                }
            }
            val summaries = mapOf(
                SettingsPage.Themes to "Gallery, your own looks and theme files to share (${settings.themes.size} saved)",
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
                SettingsPage.CustomWidgets to when (val n = settings.customWidgets.size) {
                    0 -> "Design clock, weather, battery and calendar widgets"
                    1 -> "1 widget"
                    else -> "$n widgets"
                },
                SettingsPage.ScreenTime to if (settings.nudges) "On, ${settings.distracting.size} distracting apps" else "Off",
                SettingsPage.Notifications to if (settings.notificationContent) "Sender and message" else "App name only",
                SettingsPage.Fonts to listOf(style.clockText.font, style.infoText.font, style.labelText.font, style.lyricsText.font)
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
            SETTINGS_GROUPS.forEachIndexed { index, (group, pages) ->
                SectionTitle(group)
                MenuCard(pages, summaries, index, open)
            }
            val context = LocalContext.current
            val version = remember {
                runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
            }
            Text(
                "DroidLauncher ${version.orEmpty()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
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
        SettingsPage.CustomWidgets -> CustomWidgetsPage(vm, settings)
        SettingsPage.Rail -> RailPage(vm, settings)
        SettingsPage.Icons -> IconsPage(vm, settings)
        SettingsPage.Gestures -> GesturesPage(vm, settings)
        SettingsPage.Backup -> BackupPage(vm)
    }
}

/** Round tonal button with a single glyph, for Back. */
@Composable
private fun RoundButton(glyph: String, description: String, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val scale = rememberSquish(source, depth = 0.12f)
    Box(
        Modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .clickable(interactionSource = source, indication = ripple(), role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            glyph,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}

/**
 * One group of the main settings list: a big rounded card holding its pages, each with a little
 * colored glyph bubble. Each group gets its own tint so the list reads at a glance.
 */
@Composable
private fun MenuCard(
    pages: List<SettingsPage>,
    summaries: Map<SettingsPage, String>,
    groupIndex: Int,
    open: (SettingsPage) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val (tint, onTint) = when (groupIndex % 4) {
        0 -> scheme.primaryContainer to scheme.onPrimaryContainer
        1 -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        2 -> scheme.secondaryContainer to scheme.onSecondaryContainer
        else -> scheme.surfaceContainerHighest to scheme.onSurface
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(scheme.surfaceContainer)
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        pages.forEach { entry ->
            val source = remember { MutableInteractionSource() }
            val scale = rememberSquish(source)
            Row(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(interactionSource = source, indication = ripple(), role = Role.Button) { open(entry) }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(tint),
                    contentAlignment = Alignment.Center,
                ) {
                    // A picture, not words: screen readers skip it and read the title.
                    Text(
                        entry.glyph,
                        style = MaterialTheme.typography.titleMedium,
                        color = onTint,
                        modifier = Modifier.clearAndSetSemantics { },
                    )
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(entry.title, style = MaterialTheme.typography.bodyLarge)
                    summaries[entry]?.let { Subtitle(it) }
                }
                Chevron()
            }
        }
    }
}
