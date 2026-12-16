package com.xuyuanlah.droidlauncher.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate

/*
 * Vector transport icons for the music card, drawn on a canvas so they need no icon library and take
 * any color. Shapes are filled and then stroked with round joins in the same color, which softens
 * every corner to match the launcher's rounded look. Coordinates are fractions of the icon's box.
 */

// Play is a triangle cut down the middle into two four-point pieces; pause is two bars. Each piece's
// corners are listed top-left, top-right, bottom-right, bottom-left, so the morph moves each corner
// of the triangle half straight to the matching corner of its bar.
private val PLAY_LEFT = floatArrayOf(0.30f, 0.21f, 0.55f, 0.355f, 0.55f, 0.645f, 0.30f, 0.79f)
private val PLAY_RIGHT = floatArrayOf(0.55f, 0.355f, 0.80f, 0.50f, 0.80f, 0.50f, 0.55f, 0.645f)
private val PAUSE_LEFT = floatArrayOf(0.27f, 0.23f, 0.43f, 0.23f, 0.43f, 0.77f, 0.27f, 0.77f)
private val PAUSE_RIGHT = floatArrayOf(0.57f, 0.23f, 0.73f, 0.23f, 0.73f, 0.77f, 0.57f, 0.77f)

/** Corner softening, as a fraction of the icon's size. */
private const val ROUND = 0.09f

/**
 * Play when [playing] is false, pause when it is true, morphing smoothly between the two. Purely
 * visual: the button around it carries the label.
 */
@Composable
fun PlayPauseIcon(playing: Boolean, color: Color, modifier: Modifier = Modifier) {
    val toPause by animateFloatAsState(
        targetValue = if (playing) 1f else 0f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "playPause",
    )
    val path = remember { Path() }
    Canvas(modifier) {
        path.reset()
        path.addMorph(PLAY_LEFT, PAUSE_LEFT, toPause, size.width, size.height)
        path.addMorph(PLAY_RIGHT, PAUSE_RIGHT, toPause, size.width, size.height)
        drawSoft(path, color)
    }
}

/**
 * Skip to the next track (a triangle and a bar), or to the previous one when [forward] is false.
 * [nudge] slides the icon a little the way it points, from 0 (rest) to 1 (furthest), so a tap feels
 * like it pushed the track along.
 */
@Composable
fun SkipIcon(forward: Boolean, color: Color, modifier: Modifier = Modifier, nudge: Float = 0f) {
    val path = remember { Path() }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        path.reset()
        path.moveTo(0.22f * w, 0.25f * h)
        path.lineTo(0.62f * w, 0.50f * h)
        path.lineTo(0.22f * w, 0.75f * h)
        path.close()
        path.moveTo(0.70f * w, 0.25f * h)
        path.lineTo(0.79f * w, 0.25f * h)
        path.lineTo(0.79f * w, 0.75f * h)
        path.lineTo(0.70f * w, 0.75f * h)
        path.close()
        val shift = 0.12f * w * nudge
        if (forward) {
            translate(left = shift) { drawSoft(path, color) }
        } else {
            // Previous is next mirrored.
            translate(left = -shift) {
                scale(scaleX = -1f, scaleY = 1f, pivot = Offset(w / 2f, h / 2f)) { drawSoft(path, color) }
            }
        }
    }
}

private fun Path.addMorph(from: FloatArray, to: FloatArray, t: Float, w: Float, h: Float) {
    fun x(i: Int) = (from[i] + (to[i] - from[i]) * t) * w
    fun y(i: Int) = (from[i + 1] + (to[i + 1] - from[i + 1]) * t) * h
    moveTo(x(0), y(0))
    lineTo(x(2), y(2))
    lineTo(x(4), y(4))
    lineTo(x(6), y(6))
    close()
}

private fun DrawScope.drawSoft(path: Path, color: Color) {
    drawPath(path, color)
    drawPath(
        path,
        color,
        style = Stroke(width = size.minDimension * ROUND, join = StrokeJoin.Round, cap = StrokeCap.Round),
    )
}
