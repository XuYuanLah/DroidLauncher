package com.xuyuanlah.droidlauncher.ui.home

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xuyuanlah.droidlauncher.data.AppListLogic
import com.xuyuanlah.droidlauncher.ui.theme.LocalLook

const val FAVORITES_SYMBOL = '★'

/** Gear under the letters; lifting the finger on it opens launcher settings. */
const val SETTINGS_SYMBOL = '⚙'

/**
 * Vertical letter rail. Responds on first touch and while dragging; one haptic tick per new letter.
 * [onSymbol] gets [FAVORITES_SYMBOL] for the star, otherwise a letter from [AppListLogic.RAIL_LETTERS].
 * The gear at the bottom only highlights while dragged over, and opens settings ([onSettings]) when the
 * finger lifts on it, so sliding past # to the end of the rail never opens settings by accident.
 */
@Composable
fun AzRail(
    selected: Char?,
    onSymbol: (Char) -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    /** When false the letters fade in only while touched or while the A-Z list is open. */
    showLetters: Boolean = true,
) {
    val look = LocalLook.current
    val style = look.style
    var touching by remember { mutableStateOf(false) }
    val lettersAlpha by animateFloatAsState(if (showLetters || touching) 1f else 0f, label = "rail")
    val symbols = remember { listOf(FAVORITES_SYMBOL) + AppListLogic.RAIL_LETTERS + SETTINGS_SYMBOL }
    val view = LocalView.current
    val currentOnSymbol by rememberUpdatedState(onSymbol)
    val currentOnSettings by rememberUpdatedState(onSettings)
    var onGear by remember { mutableStateOf(false) }
    val haptics by rememberUpdatedState(style.railHaptics)
    var lastIndex by remember { mutableIntStateOf(-1) }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .width((style.railLetterSize * 2 + 6).dp)
            .semantics { contentDescription = "A to Z index, settings at the bottom" }
            .pointerInput(symbols) {
                awaitEachGesture {
                    fun pick(y: Float) {
                        val index = ((y / size.height) * symbols.size).toInt().coerceIn(0, symbols.lastIndex)
                        if (index != lastIndex) {
                            lastIndex = index
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onGear = symbols[index] == SETTINGS_SYMBOL
                            if (!onGear) currentOnSymbol(symbols[index])
                        }
                    }
                    val down = awaitFirstDown()
                    down.consume()
                    touching = true
                    pick(down.position.y)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        pick(change.position.y)
                    }
                    if (onGear) currentOnSettings()
                    onGear = false
                    lastIndex = -1
                    touching = false
                }
            }
            .padding(vertical = 8.dp)
            .graphicsLayer { alpha = lettersAlpha },
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        symbols.forEach { symbol ->
            val isSelected = if (symbol == SETTINGS_SYMBOL) onGear else symbol == selected
            Text(
                // U+FE0E keeps the gear a monochrome text glyph instead of a color emoji.
                text = if (symbol == SETTINGS_SYMBOL) "$symbol\uFE0E" else symbol.toString(),
                fontSize = style.railLetterSize.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) look.accent else look.text.copy(alpha = 0.55f),
            )
        }
    }
}
