package com.xuyuanlah.droidlauncher.ui.home

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.animateIntSizeAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.xuyuanlah.droidlauncher.data.CustomWidget
import com.xuyuanlah.droidlauncher.data.CustomWidgetLogic
import com.xuyuanlah.droidlauncher.ui.theme.LocalLook
import kotlin.math.roundToInt

/** Callbacks for the custom widget grid. */
class WidgetBoardActions(
    /** A tap on a widget, outside arranging. */
    val open: (CustomWidget) -> Unit = {},
    /** A tap on a widget while arranging: opens its design. */
    val design: (CustomWidget) -> Unit = {},
    val setArranging: (Boolean) -> Unit = {},
    val place: (id: String, col: Int, row: Int, width: Int, height: Int) -> Unit = { _, _, _, _, _ -> },
    val add: () -> Unit = {},
)

/** A widget being dragged (moved) or resized, in pixels from where it started. */
private data class BoardDrag(val id: String, val resize: Boolean, val dx: Float = 0f, val dy: Float = 0f)

/**
 * The custom widgets on a grid of square cells, [CustomWidgetLogic.COLUMNS] across the width.
 * Long press a widget to arrange: drag a widget to move it, pull its corner dot to resize it, tap
 * it to change its design. Widgets in the way slide down, live, while dragging.
 */
@Composable
fun WidgetBoard(
    widgets: List<CustomWidget>,
    data: WidgetData,
    arranging: Boolean,
    actions: WidgetBoardActions,
    modifier: Modifier = Modifier,
) {
    if (widgets.isEmpty() && !arranging) return
    BackHandler(enabled = arranging) { actions.setArranging(false) }
    val look = LocalLook.current
    val view = LocalView.current
    val density = LocalDensity.current

    Column(modifier.fillMaxWidth()) {
        if (arranging) ArrangeBar(actions, empty = widgets.isEmpty())
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cell = maxWidth / CustomWidgetLogic.COLUMNS
            val cellPx = with(density) { cell.toPx() }
            var drag by remember { mutableStateOf<BoardDrag?>(null) }
            // After a drop, the new layout is shown until the saved one arrives, so nothing jumps back.
            var pending by remember { mutableStateOf<List<CustomWidget>?>(null) }
            LaunchedEffect(widgets) { pending = null }
            val base = pending ?: widgets
            // Gesture handlers outlive a composition; they read the latest list and callbacks through these.
            val latestBase by rememberUpdatedState(base)
            val latestActions by rememberUpdatedState(actions)

            // Where the widget being dragged would land, and how the others would move for it.
            val target = drag?.let { d -> base.firstOrNull { it.id == d.id }?.let { snapped(it, d, cellPx) } }
            val layout = target?.let { CustomWidgetLogic.place(base, it.id, it.col, it.row, it.width, it.height) } ?: base
            val rows = (CustomWidgetLogic.rows(layout) + if (arranging) 1 else 0).coerceAtLeast(if (arranging) 1 else 0)
            val gridColor = look.text.copy(alpha = 0.07f)
            val slotColor = look.accent.copy(alpha = 0.22f)

            Box(
                Modifier
                    .fillMaxWidth()
                    .height(cell * rows)
                    .drawBehind {
                        if (!arranging) return@drawBehind
                        val inset = 4.dp.toPx()
                        val radius = CornerRadius(14.dp.toPx())
                        for (r in 0 until rows) for (c in 0 until CustomWidgetLogic.COLUMNS) {
                            drawRoundRect(
                                gridColor,
                                topLeft = Offset(c * cellPx + inset, r * cellPx + inset),
                                size = Size(cellPx - 2 * inset, cellPx - 2 * inset),
                                cornerRadius = radius,
                            )
                        }
                        target?.let { t ->
                            drawRoundRect(
                                slotColor,
                                topLeft = Offset(t.col * cellPx + inset, t.row * cellPx + inset),
                                size = Size(t.width * cellPx - 2 * inset, t.height * cellPx - 2 * inset),
                                cornerRadius = CornerRadius(20.dp.toPx()),
                            )
                        }
                    },
            ) {
                widgets.forEach { widget ->
                    key(widget.id) {
                        val placed = layout.firstOrNull { it.id == widget.id } ?: widget
                        val current by rememberUpdatedState(base.firstOrNull { it.id == widget.id } ?: widget)
                        val d = drag?.takeIf { it.id == widget.id }
                        val home = IntOffset((placed.col * cellPx).roundToInt(), (placed.row * cellPx).roundToInt())
                        val homeSize = IntSize((placed.width * cellPx).roundToInt(), (placed.height * cellPx).roundToInt())
                        val springy = spring<IntOffset>(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
                        val animatedPos by animateIntOffsetAsState(home, springy, label = "widget place")
                        val animatedSize by animateIntSizeAsState(
                            homeSize,
                            spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                            label = "widget size",
                        )
                        val minPx = cellPx * 0.75f
                        val (pos, boxSize) = when {
                            d == null -> animatedPos to animatedSize
                            d.resize -> IntOffset((current.col * cellPx).roundToInt(), (current.row * cellPx).roundToInt()) to IntSize(
                                (current.width * cellPx + d.dx).coerceAtLeast(minPx).roundToInt(),
                                (current.height * cellPx + d.dy).coerceAtLeast(minPx).roundToInt(),
                            )
                            else -> IntOffset((current.col * cellPx + d.dx).roundToInt(), (current.row * cellPx + d.dy).roundToInt()) to
                                IntSize((current.width * cellPx).roundToInt(), (current.height * cellPx).roundToInt())
                        }
                        fun drop() {
                            val dd = drag ?: return
                            val t = snapped(current, dd, cellPx)
                            pending = CustomWidgetLogic.place(latestBase, t.id, t.col, t.row, t.width, t.height)
                            latestActions.place(t.id, t.col, t.row, t.width, t.height)
                            drag = null
                            view.performHapticFeedback(HapticFeedbackConstants.GESTURE_END)
                        }
                        val sizeDp = with(density) { androidx.compose.ui.unit.DpSize(boxSize.width.toDp(), boxSize.height.toDp()) }
                        Box(
                            Modifier
                                .offset { pos }
                                .size(sizeDp)
                                .zIndex(if (d != null) 1f else 0f)
                                .graphicsLayer {
                                    val lift = if (d != null && !d.resize) 1.03f else 1f
                                    scaleX = lift
                                    scaleY = lift
                                    alpha = if (d != null) 0.92f else 1f
                                }
                                .padding(4.dp)
                                .then(
                                    if (arranging) {
                                        Modifier
                                            .border(1.dp, look.accent.copy(alpha = 0.6f), RoundedCornerShape(widget.corner.dp + 2.dp))
                                            .pointerInput(widget.id, cellPx) {
                                                detectDragGestures(
                                                    onDragStart = {
                                                        drag = BoardDrag(widget.id, resize = false)
                                                        view.performHapticFeedback(HapticFeedbackConstants.GESTURE_START)
                                                    },
                                                    onDragEnd = { drop() },
                                                    onDragCancel = { drag = null },
                                                ) { change, amount ->
                                                    change.consume()
                                                    drag = drag?.let { it.copy(dx = it.dx + amount.x, dy = it.dy + amount.y) }
                                                }
                                            }
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                            ) { actions.design(current) }
                                            .semantics { contentDescription = "${widget.kind.label} widget, tap to design" }
                                    } else {
                                        rememberPressClick(
                                            onClick = { actions.open(current) },
                                            onLongClick = {
                                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                                actions.setArranging(true)
                                            },
                                        )
                                    },
                                ),
                        ) {
                            CustomWidgetView(widget, data, Modifier.fillMaxSize())
                            if (arranging) {
                                ResizeHandle(
                                    Modifier
                                        .align(Alignment.BottomEnd)
                                        .pointerInput(widget.id, cellPx) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    drag = BoardDrag(widget.id, resize = true)
                                                    view.performHapticFeedback(HapticFeedbackConstants.GESTURE_START)
                                                },
                                                onDragEnd = { drop() },
                                                onDragCancel = { drag = null },
                                            ) { change, amount ->
                                                change.consume()
                                                drag = drag?.let { it.copy(dx = it.dx + amount.x, dy = it.dy + amount.y) }
                                            }
                                        },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Where a drag ends up once snapped to the grid. */
private fun snapped(w: CustomWidget, d: BoardDrag, cellPx: Float): CustomWidget = CustomWidgetLogic.clamp(
    if (d.resize) {
        w.copy(
            width = w.width + CustomWidgetLogic.cells(d.dx, cellPx),
            height = w.height + CustomWidgetLogic.cells(d.dy, cellPx),
        )
    } else {
        w.copy(col = w.col + CustomWidgetLogic.cells(d.dx, cellPx), row = w.row + CustomWidgetLogic.cells(d.dy, cellPx))
    },
)

/** The dot in a widget's corner that resizes it; the touch area is larger than the dot. */
@Composable
private fun ResizeHandle(modifier: Modifier) {
    val look = LocalLook.current
    Box(
        modifier
            .size(36.dp)
            .semantics { contentDescription = "Resize" },
        contentAlignment = Alignment.BottomEnd,
    ) {
        Box(
            Modifier
                .padding(2.dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(look.accent)
                .border(2.dp, look.text.copy(alpha = 0.8f), CircleShape),
        )
    }
}

/** Shown above the grid while arranging: what to do, Add and Done. */
@Composable
private fun ArrangeBar(actions: WidgetBoardActions, empty: Boolean) {
    val look = LocalLook.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(look.text.copy(alpha = 0.08f))
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (empty) "Add a widget to start." else "Drag to move, pull the dot to resize, tap to design.",
            style = look.info.copy(color = look.dimText, fontSize = look.info.fontSize * 0.85f),
            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
        )
        TextButton(onClick = actions.add) { Text("Add", color = look.accent) }
        TextButton(onClick = { actions.setArranging(false) }) { Text("Done", color = look.accent) }
    }
}
