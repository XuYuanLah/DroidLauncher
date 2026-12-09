package com.xuyuanlah.droidlauncher.ui.home

import android.content.Intent
import android.provider.AlarmClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xuyuanlah.droidlauncher.data.AppEntry
import com.xuyuanlah.droidlauncher.data.AppListLogic
import com.xuyuanlah.droidlauncher.data.HomeElement
import com.xuyuanlah.droidlauncher.data.HomeSettings
import com.xuyuanlah.droidlauncher.ui.theme.DroidLauncherTheme
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * The single home screen: info lines on top, then either the favorites or the full A-Z list,
 * with the letter rail on the right edge. The list swaps in place; there is no separate drawer.
 */
@Composable
fun HomeScreen(
    apps: List<AppEntry>,
    settings: HomeSettings,
    info: InfoLines,
    mode: ListMode,
    onModeChange: (ListMode) -> Unit,
    loadIcon: suspend (AppEntry) -> ImageBitmap?,
    isMainProfile: (AppEntry) -> Boolean,
    onLaunch: (AppEntry) -> Unit,
    onToggleFavorite: (AppEntry) -> Unit,
    onAppInfo: (AppEntry) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var railSelection by remember { mutableStateOf<Char?>(null) }

    val byKey = remember(apps) { apps.associateBy { it.key } }
    val favorites = remember(settings.favorites, byKey) { settings.favorites.mapNotNull { byKey[it] } }
    val sections = remember(apps) { apps.map { AppListLogic.sectionOf(it.label) } }
    val shown = if (mode == ListMode.AllApps) apps else favorites
    val canAddFavorite = settings.favorites.size < AppListLogic.MAX_FAVORITES

    BackHandler(enabled = mode == ListMode.AllApps) { onModeChange(ListMode.Favorites) }
    LaunchedEffect(mode) {
        if (mode == ListMode.Favorites) {
            railSelection = null
            listState.scrollToItem(0)
        }
    }
    // Runs after the list has swapped to all apps, so the index points into the right list.
    LaunchedEffect(railSelection, mode, sections) {
        val letter = railSelection ?: return@LaunchedEffect
        if (mode != ListMode.AllApps || letter == FAVORITES_SYMBOL) return@LaunchedEffect
        AppListLogic.indexForLetter(sections, letter)?.let { listState.scrollToItem(it) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .scrim()
            // Long press on empty space opens settings, as on most launchers.
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = onOpenSettings,
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 28.dp, end = 8.dp, top = 48.dp),
            ) {
                InfoHeader(
                    settings = settings,
                    info = info,
                    onClockClick = {
                        runCatching { context.startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS)) }
                    },
                )
                Spacer(Modifier.height(32.dp))

                val showList = mode == ListMode.AllApps || HomeElement.Favorites in settings.visible
                if (showList) {
                    if (shown.isEmpty() && mode == ListMode.Favorites) {
                        Text(
                            text = "Touch the letters on the right, then long press an app to add it here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.6f),
                        )
                    }
                    LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().weight(1f)) {
                        items(shown, key = { it.key }) { app ->
                            AppRow(
                                app = app,
                                isFavorite = app.key in settings.favorites,
                                canAddFavorite = canAddFavorite,
                                isMainProfile = isMainProfile(app),
                                loadIcon = loadIcon,
                                onLaunch = { onLaunch(app) },
                                onToggleFavorite = { onToggleFavorite(app) },
                                onAppInfo = { onAppInfo(app) },
                            )
                        }
                    }
                }
            }
            AzRail(
                selected = railSelection ?: if (mode == ListMode.Favorites) FAVORITES_SYMBOL else null,
                onSymbol = { symbol ->
                    railSelection = symbol
                    onModeChange(if (symbol == FAVORITES_SYMBOL) ListMode.Favorites else ListMode.AllApps)
                },
                modifier = Modifier.padding(end = 4.dp),
            )
        }
    }
}

/** A light scrim so white text stays readable on bright wallpapers. Becomes a setting with the background options. */
private fun Modifier.scrim(): Modifier = background(Color.Black.copy(alpha = 0.25f))

@Composable
private fun InfoHeader(settings: HomeSettings, info: InfoLines, onClockClick: () -> Unit) {
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            val current = LocalDateTime.now()
            value = current
            val nextMinute = current.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
            delay(ChronoUnit.MILLIS.between(current, nextMinute).coerceAtLeast(1))
        }
    }
    val visible = settings.visible
    val dim = Color.White.copy(alpha = 0.75f)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (HomeElement.Clock in visible) {
            Text(
                text = now.format(DateTimeFormatter.ofPattern(if (settings.use24Hour) "HH:mm" else "h:mm")),
                fontSize = 72.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier.clickable(onClick = onClockClick),
            )
        }

        val dateText = if (HomeElement.Date in visible) now.format(DateTimeFormatter.ofPattern("EEE, d MMM")) else null
        val weatherText = info.weather?.takeIf { HomeElement.Weather in visible }
            ?.let { "${it.condition} ${it.temperature}" }
        val dateLine = listOfNotNull(dateText, weatherText).joinToString("  ·  ")
        if (dateLine.isNotEmpty()) {
            Text(dateLine, style = MaterialTheme.typography.titleMedium, color = dim)
        }

        info.nextEvent?.takeIf { HomeElement.NextEvent in visible }?.let {
            Text("${it.title}  ·  ${it.time}", style = MaterialTheme.typography.titleMedium, color = dim)
        }

        info.notification?.takeIf { HomeElement.Notification in visible }?.let {
            Column(Modifier.padding(top = 12.dp)) {
                Text("${it.app}  ·  ${it.age}", style = MaterialTheme.typography.labelMedium, color = dim)
                Text(it.sender, style = MaterialTheme.typography.bodyLarge)
                Text(it.text, style = MaterialTheme.typography.bodyMedium, color = dim, maxLines = 1)
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF20262C, widthDp = 400, heightDp = 860)
@Composable
private fun HomeScreenPreview() {
    DroidLauncherTheme {
        InfoHeader(
            settings = HomeSettings(),
            info = InfoLines(
                weather = WeatherInfo("28°", "Sunny"),
                nextEvent = EventInfo("Movie night", "22:30"),
                notification = NotificationInfo("Signal", "1h", "Alex", "See you there"),
            ),
            onClockClick = {},
        )
    }
}
