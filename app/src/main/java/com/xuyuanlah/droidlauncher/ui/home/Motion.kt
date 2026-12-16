package com.xuyuanlah.droidlauncher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect

/**
 * Click and long press with a soft press-in instead of a rectangular ripple, which looks out of
 * place over a wallpaper. The row shrinks slightly and dims while held, then springs back.
 * The labels are what screen readers announce for the two actions ("Double tap to open").
 */
@Composable
fun rememberPressClick(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    onLongClickLabel: String? = null,
): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    return Modifier
        .graphicsLayer {
            val s = 1f - 0.04f * press
            scaleX = s
            scaleY = s
            alpha = 1f - 0.3f * press.coerceIn(0f, 1f)
        }
        .combinedClickable(
            interactionSource = source,
            indication = null,
            onClickLabel = onClickLabel,
            onLongClickLabel = onLongClickLabel,
            onLongClick = onLongClick,
            onClick = onClick,
        )
}

/**
 * Progress from 0 to 1 that replays each time the home screen comes back into view (returning from
 * an app, turning the screen on). The header and favorites use it to fade and rise into place.
 */
@Composable
fun rememberHomeEntrance(): Animatable<Float, AnimationVector1D> {
    val progress = remember { Animatable(0f) }
    var visits by remember { mutableIntStateOf(0) }
    LifecycleStartEffect(Unit) {
        visits++
        onStopOrDispose { }
    }
    LaunchedEffect(visits) {
        if (visits == 0) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 650, easing = FastOutSlowInEasing))
    }
    return progress
}

/** Entrance for the [index]th element: each one starts a little after the one above it. */
fun staggered(progress: Float, index: Int, step: Float = 0.07f): Float {
    val span = 1f - step * 6
    return ((progress - step * index.coerceAtMost(6)) / span).coerceIn(0f, 1f)
}

/** Fades the list into the background at an edge whenever there is more to scroll that way. */
fun Modifier.fadingEdges(state: LazyListState, edge: Dp = 28.dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val px = edge.toPx().coerceAtMost(size.height / 3f)
        if (state.canScrollBackward) {
            drawRect(
                brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = 0f, endY = px),
                size = Size(size.width, px),
                blendMode = BlendMode.DstIn,
            )
        }
        if (state.canScrollForward) {
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color.Black, Color.Transparent),
                    startY = size.height - px,
                    endY = size.height,
                ),
                topLeft = Offset(0f, size.height - px),
                size = Size(size.width, px),
                blendMode = BlendMode.DstIn,
            )
        }
    }
