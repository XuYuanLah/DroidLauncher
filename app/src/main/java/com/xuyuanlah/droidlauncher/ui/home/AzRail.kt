package com.xuyuanlah.droidlauncher.ui.home

import android.media.AudioManager
import android.view.HapticFeedbackConstants
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.xuyuanlah.droidlauncher.data.AppListLogic
import com.xuyuanlah.droidlauncher.data.RailSide
import com.xuyuanlah.droidlauncher.data.RailWaveLogic
import com.xuyuanlah.droidlauncher.ui.theme.LocalLook
import kotlin.math.min
import kotlin.math.roundToInt

const val FAVORITES_SYMBOL = '★'

/** Gear under the letters; lifting the finger on it opens launcher settings. */
const val SETTINGS_SYMBOL = '⚙'

/** How far the letter under the finger bows out toward the screen. */
private val WAVE_SHIFT = 34.dp
private val BUBBLE_SIZE = 56.dp
private val BUBBLE_GAP = 14.dp
private val RAIL_PADDING = 8.dp

/**
 * The letters follow the system font size up to this much larger, no further: at the biggest
 * sizes 28 letters would no longer fit the height of the screen.
 */
private const val MAX_RAIL_FONT_SCALE = 1.3f

/**
 * Letters not under the finger are softened to this alpha. 0.65 keeps small letters at WCAG AA
 * (4.5:1) on the default light and dark backgrounds; 0.55 fell under it on light ones.
 */
private const val RAIL_LETTER_ALPHA = 0.65f

/** Line height of a rail letter, as a multiple of its size. */
private const val RAIL_LINE_HEIGHT = 1.3f

/** Quiet click per letter; this AudioManager call plays even when system touch sounds are off. */
private const val RAIL_CLICK_VOLUME = 0.2f

/**
 * Vertical letter rail. Responds on first touch and while dragging; one soft haptic tick (and, if turned on, a quiet click) per new letter.
 * [onSymbol] gets [FAVORITES_SYMBOL] for the star, otherwise a letter from [AppListLogic.RAIL_LETTERS].
 * The gear at the bottom only highlights while dragged over, and opens settings ([onSettings]) when the
 * finger lifts on it, so sliding past # to the end of the rail never opens settings by accident.
 *
 * With the wave on (Style.railWave), letters near the finger swell and bow out toward the screen in a
 * smooth bulge that follows the finger, and a round bubble beside it shows the current letter. The
 * shape comes from [RailWaveLogic]; it is drawn in graphics layers, so dragging never recomposes.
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
    val density = LocalDensity.current
    var touching by remember { mutableStateOf(false) }
    // With a screen reader on, the letters always show and each one is a button it can press.
    val screenReader = rememberScreenReaderOn()
    val lettersShown = showLetters || screenReader
    val lettersAlpha by animateFloatAsState(if (lettersShown || touching) 1f else 0f, label = "rail")
    val railScale = min(density.fontScale, MAX_RAIL_FONT_SCALE) / density.fontScale
    // Springs up under the finger and settles back with a little bounce on release.
    val wave by animateFloatAsState(
        targetValue = if (touching && style.railWave) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
        label = "wave",
    )
    val symbols = remember { listOf(FAVORITES_SYMBOL) + AppListLogic.RAIL_LETTERS + SETTINGS_SYMBOL }
    val view = LocalView.current
    val currentOnSymbol by rememberUpdatedState(onSymbol)
    val currentOnSettings by rememberUpdatedState(onSettings)
    var onGear by remember { mutableStateOf(false) }
    val haptics by rememberUpdatedState(style.railHaptics)
    val sound by rememberUpdatedState(style.railSound)
    val audio = remember(view) { view.context.getSystemService(AudioManager::class.java) }
    var lastIndex by remember { mutableIntStateOf(-1) }
    var fingerY by remember { mutableFloatStateOf(0f) }
    var bubble by remember { mutableStateOf<Char?>(null) }
    // Letter centres in the rail's own coordinates, filled in by layout and read while drawing.
    val centers = remember(symbols) { FloatArray(symbols.size) }

    val inward = if (style.railSide == RailSide.Right) -1f else 1f
    val railWidth = (style.railLetterSize * 2 + 6).dp
    val padPx = with(density) { RAIL_PADDING.toPx() }
    val shiftPx = with(density) { WAVE_SHIFT.toPx() }
    val bubblePx = with(density) { BUBBLE_SIZE.toPx() }
    val bubbleX = with(density) { (railWidth + WAVE_SHIFT + BUBBLE_GAP).toPx() }
    val bubbleText = if (look.accent.luminance() > 0.5f) Color.Black else Color.White

    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(railWidth)
            // Swelled letters and the bubble reach over the list, so draw the rail above it.
            .zIndex(1f)
            // The letters below are the screen reader's way in; the drag is for fingers.
            .semantics { isTraversalGroup = true }
            .pointerInput(symbols) {
                awaitEachGesture {
                    fun pick(y: Float) {
                        fingerY = y.coerceIn(0f, size.height.toFloat())
                        val index = ((y / size.height) * symbols.size).toInt().coerceIn(0, symbols.lastIndex)
                        if (index != lastIndex) {
                            lastIndex = index
                            bubble = symbols[index]
                            // The light, frequent tick made for sliders and scrubbing, softer than CLOCK_TICK.
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)
                            if (sound) audio?.playSoundEffect(AudioManager.FX_KEY_CLICK, RAIL_CLICK_VOLUME)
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
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = RAIL_PADDING)
                .graphicsLayer { alpha = lettersAlpha },
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            symbols.forEachIndexed { i, symbol ->
                val isSelected = if (symbol == SETTINGS_SYMBOL) onGear else symbol == selected
                Text(
                    // U+FE0E keeps the gear a monochrome text glyph instead of a color emoji.
                    text = if (symbol == SETTINGS_SYMBOL) "$symbol︎" else symbol.toString(),
                    fontSize = (style.railLetterSize * railScale).sp,
                    // Tight lines sized to the letter. Left to the theme's body text, each letter took a
                    // 24 sp line, and at 200% system text 28 of them ran past the bottom of the screen.
                    lineHeight = (style.railLetterSize * railScale * RAIL_LINE_HEIGHT).sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) look.accent else look.text.copy(alpha = RAIL_LETTER_ALPHA),
                    modifier = Modifier
                        .semantics {
                            if (!lettersShown) hideFromAccessibility()
                            role = Role.Button
                            symbolDescription(symbol)?.let { contentDescription = it }
                            // "this." because the rail's own parameter is also called selected.
                            this.selected = isSelected
                            onClick {
                                if (symbol == SETTINGS_SYMBOL) currentOnSettings() else currentOnSymbol(symbol)
                                true
                            }
                        }
                        .onPlaced { c -> centers[i] = padPx + c.positionInParent().y + c.size.height / 2f }
                        .graphicsLayer {
                            val k = wave
                            if (k != 0f && symbols.size > 1) {
                                val spacing = (centers[symbols.lastIndex] - centers[0]) / symbols.lastIndex
                                val d = centers[i] - fingerY
                                val w = RailWaveLogic.weight(d, spacing * RailWaveLogic.REACH_LETTERS) * k
                                val s = RailWaveLogic.scale(w)
                                scaleX = s
                                scaleY = s
                                translationX = inward * shiftPx * RailWaveLogic.shift(w)
                                translationY = RailWaveLogic.spread(d, w)
                            }
                        },
                )
            }
        }

        val current = bubble
        if (style.railWave && current != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(if (style.railSide == RailSide.Right) Alignment.TopEnd else Alignment.TopStart)
                    .offset { IntOffset((inward * bubbleX).roundToInt(), (fingerY - bubblePx / 2f).roundToInt()) }
                    .graphicsLayer {
                        val k = wave.coerceIn(0f, 1f)
                        alpha = k
                        scaleX = 0.5f + 0.5f * wave
                        scaleY = scaleX
                    }
                    .size(BUBBLE_SIZE)
                    .shadow(8.dp, CircleShape)
                    .background(look.accent, CircleShape),
            ) {
                Text(
                    text = if (current == SETTINGS_SYMBOL) "$current︎" else current.toString(),
                    fontSize = (26 * railScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = bubbleText,
                )
            }
        }
    }
}

/** What a screen reader says for a rail symbol; null reads the letter itself. */
fun symbolDescription(symbol: Char): String? = when (symbol) {
    FAVORITES_SYMBOL -> "Favorites"
    SETTINGS_SYMBOL -> "Settings"
    '#' -> "Numbers and symbols"
    else -> null
}

/** True while TalkBack (or another touch exploration service) is on; follows changes live. */
@Composable
fun rememberScreenReaderOn(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(AccessibilityManager::class.java) }
    var on by remember(manager) { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { on = it }
        manager?.addTouchExplorationStateChangeListener(listener)
        onDispose { manager?.removeTouchExplorationStateChangeListener(listener) }
    }
    return on
}
