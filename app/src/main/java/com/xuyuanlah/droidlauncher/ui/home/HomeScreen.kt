package com.xuyuanlah.droidlauncher.ui.home

import android.content.Intent
import android.view.HapticFeedbackConstants
import android.graphics.Bitmap
import android.provider.AlarmClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.zIndex
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.xuyuanlah.droidlauncher.data.AppEntry
import com.xuyuanlah.droidlauncher.data.AppListLogic
import com.xuyuanlah.droidlauncher.data.EventInfo
import com.xuyuanlah.droidlauncher.data.QuickAction
import com.xuyuanlah.droidlauncher.data.QuickActionLogic
import com.xuyuanlah.droidlauncher.data.Folder
import com.xuyuanlah.droidlauncher.data.FolderLogic
import com.xuyuanlah.droidlauncher.data.Gesture
import com.xuyuanlah.droidlauncher.data.GestureActions
import com.xuyuanlah.droidlauncher.data.HomeElement
import com.xuyuanlah.droidlauncher.data.HomeSettings
import com.xuyuanlah.droidlauncher.data.InfoLines
import com.xuyuanlah.droidlauncher.data.NotificationInfo
import com.xuyuanlah.droidlauncher.data.RailSide
import com.xuyuanlah.droidlauncher.ui.theme.LocalLook
import kotlin.math.abs


/** One row of the list area: an app or a folder. [key] is unique across both. */
sealed interface HomeItem {
    val key: String

    data class AppItem(val app: AppEntry) : HomeItem {
        override val key: String get() = app.key
    }

    data class FolderItem(val folder: Folder, val apps: List<AppEntry>) : HomeItem {
        override val key: String get() = FolderLogic.favoriteKey(folder.id)
    }
}

/**
 * The single home screen: info lines on top, then the favorites, the full A-Z list or search
 * results, with the letter rail on the right edge. The list swaps in place; there is no separate drawer.
 */
@Composable
fun HomeScreen(
    apps: List<AppEntry>,
    /** Every app including hidden ones; search and folders use it. */
    searchableApps: List<AppEntry>,
    folderActions: FolderActions,
    settings: HomeSettings,
    info: InfoLines,
    mode: ListMode,
    query: String,
    actions: AppActions,
    onGesture: (Gesture) -> Unit,
    backgroundImage: Bitmap?,
    showWelcome: Boolean,
    isDefaultHome: Boolean,
    onRequestDefaultHome: () -> Unit,
    onDismissWelcome: () -> Unit,
    onModeChange: (ListMode) -> Unit,
    onQueryChange: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWeather: () -> Unit,
    onOpenEvent: (EventInfo) -> Unit,
    onOpenNotification: (NotificationInfo) -> Unit,
    onDismissNotification: (NotificationInfo) -> Unit,
    musicControls: MusicControls,
    modifier: Modifier = Modifier,
    /** Saves the favorites order after a drag (keys as shown, apps and folders). */
    onReorderFavorites: (List<String>) -> Unit = {},
    /** Runs a search quick action: call, copy a result, start a timer, search the web. */
    onQuickAction: (QuickAction) -> Unit = {},
    /** The optional widget, drawn under the favorites on the home view only. */
    widgetSlot: (@Composable () -> Unit)? = null,
    /** The custom widgets grid, placed with the info lines. */
    widgetBoard: (@Composable () -> Unit)? = null,
    /** While custom widgets are being arranged, swipes and double tap are off so drags only move widgets. */
    arrangingWidgets: Boolean = false,
) {
    val context = LocalContext.current
    val look = LocalLook.current
    val style = look.style
    val listState = rememberLazyListState()
    var railSelection by remember { mutableStateOf<Char?>(null) }

    val byKey = remember(searchableApps) { searchableApps.associateBy { it.key } }
    val folderItems = remember(settings.folders, byKey) {
        settings.folders.map { f -> HomeItem.FolderItem(f, f.apps.mapNotNull { byKey[it] }) }
    }
    val savedFavorites = remember(settings.favorites, byKey, folderItems, style.favoriteSlots) {
        settings.favorites.mapNotNull { key ->
            FolderLogic.idFromFavorite(key)?.let { id -> folderItems.firstOrNull { it.folder.id == id } }
                ?: byKey[key]?.let { HomeItem.AppItem(it) }
        }.take(style.favoriteSlots)
    }
    // Hold and drag to reorder: while dragging (and until the new order is saved) the list follows
    // the live order instead of the saved one.
    val reorder = rememberFavoritesReorder(listState, onReorderFavorites)
    LaunchedEffect(settings.favorites) { reorder.settled() }
    val favorites = reorder.order?.let { live ->
        val byItemKey = savedFavorites.associateBy { it.key }
        live.mapNotNull { byItemKey[it] }
    } ?: savedFavorites
    val favoriteKeys = favorites.map { it.key }
    // Folders sit above the A-Z apps; the rail's letter jumps skip past them.
    val allItems = remember(apps, folderItems) { folderItems + apps.map { HomeItem.AppItem(it) } }
    val sections = remember(apps) { apps.map { AppListLogic.sectionOf(it.label) } }
    // Search covers hidden apps too: hiding only keeps an app out of the A-Z list.
    val results = remember(searchableApps, query) {
        AppListLogic.search(searchableApps, query) { it.label }.map { HomeItem.AppItem(it) }
    }
    // Quick actions: call, result and timer above the apps; the web search after them.
    val quick = remember(query, style.quickActions) {
        if (style.quickActions) QuickActionLogic.parse(query) else emptyList()
    }
    val quickTop = if (mode == ListMode.Search) quick.filter { it !is QuickAction.WebSearch } else emptyList()
    val quickBottom = if (mode == ListMode.Search) quick.filterIsInstance<QuickAction.WebSearch>() else emptyList()
    val shown: List<HomeItem> = when (mode) {
        ListMode.Favorites -> favorites
        ListMode.AllApps -> allItems
        ListMode.Search -> results
    }
    val canAddFavorite = settings.favorites.size < style.favoriteSlots
    val entrance = rememberHomeEntrance()
    val risePx = with(LocalDensity.current) { 18.dp.toPx() }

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
        // Works for A-Z and most-used order alike: jump to the first app under that letter or the next one.
        AppListLogic.indexForLetterAnyOrder(sections, letter)?.let { listState.scrollToItem(it + folderItems.size) }
    }

    // Swipes only count on the calm home view; in the lists they scroll.
    val swipesActive = mode == ListMode.Favorites && !arrangingWidgets
    val thresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
    val view = LocalView.current
    // A light tick when a swipe that does something fires, so it is felt before the app opens.
    val currentOnGesture by rememberUpdatedState<(Gesture) -> Unit> { gesture ->
        if ((style.gestures[gesture] ?: GestureActions.NONE) != GestureActions.NONE) {
            view.performHapticFeedback(HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE)
        }
        onGesture(gesture)
    }
    val currentSwipesActive by rememberUpdatedState(swipesActive)
    val currentOnOpenSettings by rememberUpdatedState(onOpenSettings)
    val haptics = LocalHapticFeedback.current
    val overscroll = remember { SwipeTracker(thresholdPx) }
    // Drags the favorites list could not use (it is short) arrive here, so a swipe over the list works too.
    val nestedSwipe = remember(overscroll) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (currentSwipesActive && source == NestedScrollSource.UserInput) {
                    overscroll.add(0f, available.y, currentOnGesture)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                overscroll.reset()
                return Velocity.Zero
            }
        }
    }

    Box(modifier.fillMaxSize()) {
        HomeBackground(backgroundImage)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                // Long press on empty space opens settings, as on most launchers. A plain gesture
                // detector, not a clickable: a clickable this size would fold the whole screen into one
                // button for screen readers, which reach settings through the rail's gear instead.
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { if (currentSwipesActive) currentOnGesture(Gesture.DoubleTap) },
                        onLongPress = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentOnOpenSettings()
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = { overscroll.reset() },
                        onDragCancel = { overscroll.reset() },
                    ) { change, dragAmount ->
                        if (currentSwipesActive) {
                            change.consume()
                            overscroll.add(dragAmount.x, dragAmount.y, currentOnGesture)
                        }
                    }
                }
                .nestedScroll(nestedSwipe)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            val top = if (mode == ListMode.Search) 16.dp else maxHeight * (style.verticalPosition / 100f)
            val rail = @Composable {
                AzRail(
                    selected = railSelection ?: if (mode == ListMode.Favorites) FAVORITES_SYMBOL else null,
                    onSymbol = { symbol ->
                        railSelection = symbol
                        onModeChange(if (symbol == FAVORITES_SYMBOL) ListMode.Favorites else ListMode.AllApps)
                    },
                    onSettings = onOpenSettings,
                    showLetters = style.railAlwaysVisible || mode == ListMode.AllApps,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            Row(Modifier.fillMaxSize()) {
                if (style.railSide == RailSide.Left) rail()
                Column(
                    Modifier
                        .weight(1f)
                        .padding(
                            start = if (style.railSide == RailSide.Left) 12.dp else 28.dp,
                            end = if (style.railSide == RailSide.Left) 28.dp else 12.dp,
                            top = top,
                        ),
                    horizontalAlignment = style.align.toHorizontal(),
                ) {
                    if (mode != ListMode.Search) {
                        InfoHeader(
                            // Fades and rises into place each time the home screen comes back.
                            modifier = Modifier.graphicsLayer {
                                val p = staggered(entrance.value, 0)
                                alpha = p
                                translationY = (1f - p) * risePx
                            },
                            settings = settings,
                            info = info,
                            onClockClick = {
                                runCatching { context.startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS)) }
                            },
                            onWeatherClick = onOpenWeather,
                            onEventClick = onOpenEvent,
                            onNotificationClick = onOpenNotification,
                            onNotificationDismiss = onDismissNotification,
                            musicControls = musicControls,
                            widgetBoard = widgetBoard,
                        )
                        Spacer(Modifier.height(32.dp))
                    } else {
                        SearchField(
                            query = query,
                            onQueryChange = onQueryChange,
                            // Go opens the first app; with none, it calls, starts the timer or searches the web (not after a sum).
                            onGo = {
                                val first = results.firstOrNull()
                                if (first != null) {
                                    actions.launch(first.app)
                                } else {
                                    QuickActionLogic.onGo(quick)?.let(onQuickAction)
                                }
                            },
                            placeholder = if (style.quickActions) "Search apps or the web" else "Search apps",
                        )
                        Spacer(Modifier.height(8.dp))
                    }

                    // First run: how to get around, and the offer to become the home app. Shown until dismissed.
                    AnimatedVisibility(
                        visible = showWelcome && mode == ListMode.Favorites,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Welcome(isDefaultHome, onRequestDefaultHome, onDismissWelcome)
                    }

                    val showList = mode != ListMode.Favorites || HomeElement.Favorites in settings.visible
                    val showWidget = mode == ListMode.Favorites && widgetSlot != null
                    if (showList) {
                        if (shown.isEmpty() && mode == ListMode.Favorites) {
                            Text(
                                text = "Touch the letters on the " +
                                    (if (style.railSide == RailSide.Left) "left" else "right") +
                                    ", then long press an app to add it here. Swipe up to search.",
                                style = look.info.copy(color = look.dimText, textAlign = style.align.toTextAlign()),
                            )
                        }
                        if (shown.isEmpty() && quick.isEmpty() && mode == ListMode.Search && query.isNotBlank()) {
                            Text("No apps match.", style = look.info.copy(color = look.dimText))
                        }
                        LazyColumn(
                            state = listState,
                            // With a widget, the favorites take only the room they need so it sits right under them.
                            modifier = Modifier.fillMaxWidth().weight(1f, fill = !showWidget).fadingEdges(listState),
                        ) {
                            items(quickTop, key = { "quick:" + it.kind }) { action ->
                                QuickActionRow(action, onQuickAction, Modifier.animateItem())
                            }
                            itemsIndexed(shown, key = { _, item -> item.key }) { index, item ->
                                // Rows fade and slide into place when the list changes (favorites added, sort, search).
                                // On the home view, favorites also follow the header in, one after another.
                                // The row being dragged follows the finger, lifted above the others.
                                val dragging = mode == ListMode.Favorites && reorder.draggingKey == item.key
                                val rowModifier = Modifier
                                    .animateItem(placementSpec = if (dragging) null else spring<IntOffset>(stiffness = Spring.StiffnessMediumLow))
                                    .then(
                                        if (mode == ListMode.Favorites) {
                                            Modifier
                                                .zIndex(if (dragging) 1f else 0f)
                                                .graphicsLayer {
                                                    val p = staggered(entrance.value, index + 1)
                                                    alpha = if (dragging) 0.92f else p
                                                    translationY = if (dragging) reorder.offsetY else (1f - p) * risePx
                                                    val lift = if (dragging) 1.04f else 1f
                                                    scaleX = lift
                                                    scaleY = lift
                                                }
                                        } else {
                                            Modifier
                                        },
                                    )
                                val reorderHere = if (mode == ListMode.Favorites) reorder else null
                                when (item) {
                                    is HomeItem.AppItem -> AppRow(
                                        modifier = rowModifier,
                                        app = item.app,
                                        actions = actions,
                                        isFavorite = item.key in settings.favorites,
                                        canAddFavorite = canAddFavorite,
                                        favoriteIndex = if (mode == ListMode.Favorites) index else null,
                                        favoriteCount = favorites.size,
                                        showIcon = mode != ListMode.Favorites || style.favoriteIcons,
                                        showLabel = mode != ListMode.Favorites || style.favoriteLabels,
                                        folders = settings.folders,
                                        reorder = reorderHere,
                                        reorderKeys = favoriteKeys,
                                    )
                                    is HomeItem.FolderItem -> FolderRow(
                                        modifier = rowModifier,
                                        folder = item.folder,
                                        apps = item.apps,
                                        actions = actions,
                                        folderActions = folderActions,
                                        isFavorite = item.key in settings.favorites,
                                        canAddFavorite = canAddFavorite,
                                        allFolders = settings.folders,
                                        showLabel = mode != ListMode.Favorites || style.favoriteLabels,
                                        reorder = reorderHere,
                                        reorderKeys = favoriteKeys,
                                    )
                                }
                            }
                            items(quickBottom, key = { "quick:" + it.kind }) { action ->
                                QuickActionRow(action, onQuickAction, Modifier.animateItem())
                            }
                        }
                    }
                    if (showWidget && widgetSlot != null) {
                        Spacer(Modifier.height(16.dp))
                        Box(
                            Modifier.graphicsLayer {
                                val p = staggered(entrance.value, favorites.size + 1)
                                alpha = p
                                translationY = (1f - p) * risePx
                            },
                        ) { widgetSlot() }
                    }
                }
                if (style.railSide == RailSide.Right) rail()
            }
        }
    }
}

/** Adds up drag distance and fires one swipe per gesture once either axis passes [thresholdPx]. */
private class SwipeTracker(private val thresholdPx: Float) {
    private var totalX = 0f
    private var totalY = 0f
    private var fired = false

    fun add(dx: Float, dy: Float, onGesture: (Gesture) -> Unit) {
        if (fired) return
        totalX += dx
        totalY += dy
        val gesture = when {
            abs(totalY) >= abs(totalX) && totalY < -thresholdPx -> Gesture.SwipeUp
            abs(totalY) >= abs(totalX) && totalY > thresholdPx -> Gesture.SwipeDown
            abs(totalX) > abs(totalY) && totalX < -thresholdPx -> Gesture.SwipeLeft
            abs(totalX) > abs(totalY) && totalX > thresholdPx -> Gesture.SwipeRight
            else -> return
        }
        fired = true
        onGesture(gesture)
    }

    fun reset() {
        totalX = 0f
        totalY = 0f
        fired = false
    }
}

/** First-run card: how to reach settings and search, and the offer to become the default home app. */
@Composable
private fun Welcome(isDefaultHome: Boolean, onRequestDefaultHome: () -> Unit, onDismiss: () -> Unit) {
    val look = LocalLook.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 20.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(look.text.copy(alpha = 0.07f))
            .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 4.dp),
    ) {
        Text("Welcome to DroidLauncher", style = look.info)
        Text(
            "Long press empty space for settings. Swipe up to search. Touch the letters to see every app.",
            style = look.info.copy(color = look.dimText, fontSize = look.info.fontSize * 0.9f),
            modifier = Modifier.padding(top = 4.dp, end = 10.dp),
        )
        Row(Modifier.align(Alignment.End)) {
            if (!isDefaultHome) {
                TextButton(onClick = onRequestDefaultHome) { Text("Make it my home app", color = look.accent) }
            }
            TextButton(onClick = onDismiss) { Text("Got it", color = look.accent) }
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, onGo: () -> Unit, placeholder: String) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val look = LocalLook.current
    TextField(
        value = query,
        onValueChange = onQueryChange,
        textStyle = look.label,
        placeholder = { Text(placeholder, style = look.label.copy(color = look.dimText)) },
        singleLine = true,
        trailingIcon = if (query.isNotEmpty()) {
            { TextButton(onClick = { onQueryChange("") }) { Text("Clear", color = look.accent) } }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onGo() }),
        shape = RoundedCornerShape(28.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = look.text.copy(alpha = 0.08f),
            unfocusedContainerColor = look.text.copy(alpha = 0.06f),
            cursorColor = look.accent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        // The placeholder goes away once typing starts; the field keeps its name for screen readers.
        modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = placeholder },
    )
}
