package com.xuyuanlah.droidlauncher.ui.home

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xuyuanlah.droidlauncher.data.AppListLogic

const val FAVORITES_SYMBOL = '★'

/**
 * Vertical letter rail. Responds on first touch and while dragging; one haptic tick per new letter.
 * [onSymbol] gets [FAVORITES_SYMBOL] for the star, otherwise a letter from [AppListLogic.RAIL_LETTERS].
 */
@Composable
fun AzRail(
    selected: Char?,
    onSymbol: (Char) -> Unit,
    modifier: Modifier = Modifier,
) {
    val symbols = remember { listOf(FAVORITES_SYMBOL) + AppListLogic.RAIL_LETTERS }
    val view = LocalView.current
    val currentOnSymbol by rememberUpdatedState(onSymbol)
    var lastIndex by remember { mutableIntStateOf(-1) }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(28.dp)
            .semantics { contentDescription = "A to Z index" }
            .pointerInput(symbols) {
                awaitEachGesture {
                    fun pick(y: Float) {
                        val index = ((y / size.height) * symbols.size).toInt().coerceIn(0, symbols.lastIndex)
                        if (index != lastIndex) {
                            lastIndex = index
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            currentOnSymbol(symbols[index])
                        }
                    }
                    val down = awaitFirstDown()
                    down.consume()
                    pick(down.position.y)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        pick(change.position.y)
                    }
                    lastIndex = -1
                }
            }
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        symbols.forEach { symbol ->
            val isSelected = symbol == selected
            Text(
                text = symbol.toString(),
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) MaterialTheme.colorScheme.onBackground else Color.White.copy(alpha = 0.55f),
            )
        }
    }
}
