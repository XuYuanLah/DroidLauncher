package com.xuyuanlah.droidlauncher.ui.home

import android.content.Intent
import android.provider.AlarmClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xuyuanlah.droidlauncher.data.AppEntry
import com.xuyuanlah.droidlauncher.data.EventInfo
import com.xuyuanlah.droidlauncher.data.InfoLines
import com.xuyuanlah.droidlauncher.data.NotificationInfo
import com.xuyuanlah.droidlauncher.data.AppListLogic
import com.xuyuanlah.droidlauncher.data.HomeElement
import com.xuyuanlah.droidlauncher.data.HomeSettings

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
    onOpenWeather: () -> Unit,
    onOpenEvent: (EventInfo) -> Unit,
    onOpenNotification: (NotificationInfo) -> Unit,
    onDismissNotification: (NotificationInfo) -> Unit,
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
                    onWeatherClick = onOpenWeather,
                    onEventClick = onOpenEvent,
                    onNotificationClick = onOpenNotification,
                    onNotificationDismiss = onDismissNotification,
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
