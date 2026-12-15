package com.xuyuanlah.droidlauncher.ui.home

import android.content.Intent
import android.provider.AlarmClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.xuyuanlah.droidlauncher.data.AppEntry
import com.xuyuanlah.droidlauncher.data.AppListLogic
import com.xuyuanlah.droidlauncher.data.EventInfo
import com.xuyuanlah.droidlauncher.data.HomeElement
import com.xuyuanlah.droidlauncher.data.HomeSettings
import com.xuyuanlah.droidlauncher.data.InfoLines
import com.xuyuanlah.droidlauncher.data.NotificationInfo

/** Vertical swipes on the home screen, reported once each gesture passes a short distance. */
class HomeGestures(val onSwipeUp: () -> Unit, val onSwipeDown: () -> Unit)

/**
 * The single home screen: info lines on top, then the favorites, the full A-Z list or search
 * results, with the letter rail on the right edge. The list swaps in place; there is no separate drawer.
 */
@Composable
fun HomeScreen(
    apps: List<AppEntry>,
    settings: HomeSettings,
    info: InfoLines,
    mode: ListMode,
    query: String,
    actions: AppActions,
    gestures: HomeGestures,
    onModeChange: (ListMode) -> Unit,
    onQueryChange: (String) -> Unit,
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
    val results = remember(apps, query) { AppListLogic.search(apps, query) { it.label } }
    val shown = when (mode) {
        ListMode.Favorites -> favorites
        ListMode.AllApps -> apps
        ListMode.Search -> results
    }
    val canAddFavorite = settings.favorites.size < AppListLogic.MAX_FAVORITES

    BackHandler(enabled = mode != ListMode.Favorites) { onModeChange(ListMode.Favorites) }
    LaunchedEffect(mode) {
        if (mode != ListMode.AllApps) {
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

    // Swipes only count on the calm home view; in the lists they scroll.
    val swipesActive = mode == ListMode.Favorites
    val thresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
    val currentGestures by rememberUpdatedState(gestures)
    val currentSwipesActive by rememberUpdatedState(swipesActive)
    val overscroll = remember { SwipeTracker(thresholdPx) }
    // Drags the favorites list could not use (it is short) arrive here, so a swipe over the list works too.
    val nestedSwipe = remember(overscroll) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (currentSwipesActive && source == NestedScrollSource.UserInput) {
                    overscroll.add(available.y, currentGestures)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                overscroll.reset()
                return Velocity.Zero
            }
        }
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
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = { overscroll.reset() },
                    onDragCancel = { overscroll.reset() },
                ) { change, dragAmount ->
                    if (currentSwipesActive) {
                        change.consume()
                        overscroll.add(dragAmount, currentGestures)
                    }
                }
            }
            .nestedScroll(nestedSwipe)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 28.dp, end = 8.dp, top = if (mode == ListMode.Search) 16.dp else 48.dp),
            ) {
                if (mode != ListMode.Search) {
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
                } else {
                    SearchField(
                        query = query,
                        onQueryChange = onQueryChange,
                        onGo = { results.firstOrNull()?.let(actions.launch) },
                    )
                    Spacer(Modifier.height(8.dp))
                }

                val showList = mode != ListMode.Favorites || HomeElement.Favorites in settings.visible
                if (showList) {
                    if (shown.isEmpty() && mode == ListMode.Favorites) {
                        Text(
                            text = "Touch the letters on the right, then long press an app to add it here. " +
                                "Swipe up to search.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.6f),
                        )
                    }
                    if (shown.isEmpty() && mode == ListMode.Search && query.isNotBlank()) {
                        Text("No apps match.", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.6f))
                    }
                    LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().weight(1f)) {
                        itemsIndexed(shown, key = { _, app -> app.key }) { index, app ->
                            AppRow(
                                app = app,
                                actions = actions,
                                isFavorite = app.key in settings.favorites,
                                canAddFavorite = canAddFavorite,
                                favoriteIndex = if (mode == ListMode.Favorites) index else null,
                                favoriteCount = favorites.size,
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

/** Adds up vertical drag distance and fires one swipe per gesture once it passes [thresholdPx]. */
private class SwipeTracker(private val thresholdPx: Float) {
    private var total = 0f
    private var fired = false

    fun add(dy: Float, gestures: HomeGestures) {
        if (fired) return
        total += dy
        when {
            total < -thresholdPx -> { fired = true; gestures.onSwipeUp() }
            total > thresholdPx -> { fired = true; gestures.onSwipeDown() }
        }
    }

    fun reset() {
        total = 0f
        fired = false
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, onGo: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    TextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text("Search apps") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onGo() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
    )
}

/** A light scrim so white text stays readable on bright wallpapers. Becomes a setting with the background options. */
private fun Modifier.scrim(): Modifier = background(Color.Black.copy(alpha = 0.25f))
