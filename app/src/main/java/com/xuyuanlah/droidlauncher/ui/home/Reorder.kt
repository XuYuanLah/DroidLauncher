package com.xuyuanlah.droidlauncher.ui.home

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.xuyuanlah.droidlauncher.data.AppListLogic
import kotlin.math.abs

/**
 * Drag to reorder for the favorites list. Hold a row, then drag it up or down: the other rows
 * make room as it passes them, and the new order is saved when the finger lifts.
 * [order] is the keys as shown, updated live while dragging.
 */
@Stable
class FavoritesReorder(
    private val listState: LazyListState,
    private val onCommit: (List<String>) -> Unit,
) {
    var draggingKey by mutableStateOf<String?>(null)
        private set

    /** How far the dragged row is drawn from its laid-out place. */
    var offsetY by mutableFloatStateOf(0f)
        private set

    var order by mutableStateOf<List<String>?>(null)
        private set

    private var base: List<String> = emptyList()
    private var heldKey: String? = null
    private var releasedKey: String? = null
    private var releasedAt = 0L

    /** The dragged row's offset before the last swap; no new swap until the list has laid out again. */
    private var staleOffset: Int? = null

    fun start(key: String, shown: List<String>) {
        base = shown
        order = shown
        heldKey = key
        draggingKey = key
        offsetY = 0f
        staleOffset = null
    }

    fun drag(dy: Float) {
        val key = draggingKey ?: return
        val keys = order ?: return
        offsetY += dy
        val visible = listState.layoutInfo.visibleItemsInfo
        val current = visible.firstOrNull { it.key == key } ?: return
        if (staleOffset != null) {
            if (current.offset == staleOffset) return
            staleOffset = null
        }
        val middle = current.offset + offsetY + current.size / 2f
        val target = visible.firstOrNull { it.key != key && it.key in keys && middle > it.offset && middle < it.offset + it.size }
            ?: return
        val from = keys.indexOf(key)
        val to = keys.indexOf(target.key)
        if (from < 0 || to < 0) return
        order = AppListLogic.moved(keys, from, to)
        // The row's slot moved to the target's place; keep it under the finger.
        offsetY += current.offset - target.offset
        staleOffset = current.offset
    }

    /** Ends the drag; returns true when the order changed. */
    fun end(): Boolean {
        val final = order
        val changed = final != null && final != base
        if (changed) onCommit(final!!)
        releasedKey = heldKey
        releasedAt = SystemClock.uptimeMillis()
        heldKey = null
        draggingKey = null
        offsetY = 0f
        // Keep showing the new order until the saved favorites catch up (see [settled]).
        if (!changed) order = null
        return changed
    }

    /**
     * True when a tap on [key] is really the end of a hold, so the row must not launch. The hold
     * and the tap see the same finger lift in either order, hence the short grace period.
     */
    fun skipClick(key: String): Boolean =
        heldKey == key || (releasedKey == key && SystemClock.uptimeMillis() - releasedAt < 400)

    /** Call when the saved favorites change, so the live order gives way to them. */
    fun settled() {
        if (draggingKey == null) order = null
    }
}

@Composable
fun rememberFavoritesReorder(listState: LazyListState, onCommit: (List<String>) -> Unit): FavoritesReorder {
    val commit by rememberUpdatedState(onCommit)
    return remember(listState) { FavoritesReorder(listState) { commit(it) } }
}

/**
 * Hold-then-drag on a favorite row. A hold released without moving runs [onHold] instead (the
 * row's menu), so the long press menu still works.
 */
@Composable
fun rememberReorderGesture(reorder: FavoritesReorder?, key: String, shown: List<String>, onHold: () -> Unit): Modifier {
    if (reorder == null) return Modifier
    val view = LocalView.current
    val slopPx = with(LocalDensity.current) { 10.dp.toPx() }
    val currentShown by rememberUpdatedState(shown)
    val currentOnHold by rememberUpdatedState(onHold)
    return Modifier.pointerInput(reorder, key) {
        var moved = 0f
        detectDragGesturesAfterLongPress(
            onDragStart = {
                moved = 0f
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                reorder.start(key, currentShown)
            },
            onDrag = { change, amount ->
                change.consume()
                moved += abs(amount.y)
                reorder.drag(amount.y)
            },
            onDragEnd = {
                val changed = reorder.end()
                if (!changed && moved < slopPx) currentOnHold()
            },
            onDragCancel = { reorder.end() },
        )
    }
}
