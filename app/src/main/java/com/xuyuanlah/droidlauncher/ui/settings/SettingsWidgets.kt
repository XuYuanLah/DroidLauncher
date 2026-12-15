package com.xuyuanlah.droidlauncher.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xuyuanlah.droidlauncher.data.StyleCodec
import kotlin.math.roundToInt

/*
 * Small building blocks shared by the settings pages. Every row sits on its own soft, rounded
 * "bubble" that squishes a little when pressed and springs back, so settings feel light and
 * playful while staying as plain as the home screen.
 */

internal val BubbleShape = RoundedCornerShape(24.dp)

/** Press feedback for a bubble: a springy squish while held. */
@Composable
internal fun rememberSquish(source: MutableInteractionSource, depth: Float = 0.035f): Float {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 1f - depth else 1f,
        animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMediumLow),
        label = "squish",
    )
    return scale
}

/**
 * The bubble behind a settings row: rounded, softly tinted, with padding inside. With [onClick] it
 * is tappable and squishes on press.
 */
@Composable
fun Modifier.bubble(
    onClick: (() -> Unit)? = null,
    color: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
): Modifier {
    val source = remember { MutableInteractionSource() }
    val scale = rememberSquish(source)
    return this
        .fillMaxWidth()
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(BubbleShape)
        .background(color)
        .then(
            if (onClick != null) {
                Modifier.clickable(interactionSource = source, indication = ripple(), onClick = onClick)
            } else {
                Modifier
            },
        )
        .padding(horizontal = 18.dp, vertical = 12.dp)
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 12.dp, top = 18.dp, bottom = 2.dp),
    )
}

@Composable
fun Hint(text: String) {
    Subtitle(text, Modifier.padding(horizontal = 12.dp))
}

/** Breathing room between sections, where pages used to draw a divider line. */
@Composable
fun SectionGap() {
    Spacer(Modifier.height(8.dp))
}

/** A row's label, slightly heavier than body text so the subtitle under it reads as secondary. */
@Composable
fun RowTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), modifier = modifier)
}

@Composable
fun SwitchRow(label: String, checked: Boolean, subtitle: String? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.bubble(onClick = { onChange(!checked) }),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            RowTitle(label)
            subtitle?.let { Subtitle(it) }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** A missing permission under the switch that needs it, with the button that fixes it. */
@Composable
fun GrantRow(reason: String, action: String, onClick: () -> Unit) {
    Row(
        Modifier.bubble(color = MaterialTheme.colorScheme.tertiaryContainer),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            reason,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        FilledTonalButton(onClick = onClick) { Text(action) }
    }
}

/** A row that opens a sub-page or dialog, with the current value underneath. */
@Composable
fun NavRow(label: String, value: String? = null, onClick: () -> Unit) {
    Row(Modifier.bubble(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            RowTitle(label)
            value?.let { Subtitle(it) }
        }
        Chevron()
    }
}

/**
 * The secondary line under a row's label: smaller, softer and set tight under the title, so the pair
 * reads as a title with its subtitle rather than two lines of the same weight.
 */
@Composable
fun Subtitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(top = 2.dp),
    )
}

@Composable
internal fun Chevron() {
    Text(
        "›",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
        modifier = Modifier.padding(start = 8.dp),
    )
}

/**
 * Integer slider. It moves freely while dragged and saves once on release, so dragging does not
 * write settings on every frame.
 */
@Composable
fun SliderRow(
    label: String,
    value: Int,
    range: IntRange,
    step: Int = 1,
    suffix: String = "",
    subtitle: String? = null,
    onChange: (Int) -> Unit,
) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val shown = dragging?.roundToInt() ?: value
    Column(Modifier.bubble()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RowTitle(label, Modifier.weight(1f))
            Text(
                "$shown$suffix",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        subtitle?.let { Subtitle(it) }
        Slider(
            value = dragging ?: value.toFloat(),
            onValueChange = { dragging = (it / step).roundToInt() * step.toFloat() },
            onValueChangeFinished = {
                dragging?.let { onChange(it.roundToInt().coerceIn(range)) }
                dragging = null
            },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = ((range.last - range.first) / step - 1).coerceAtLeast(0),
        )
    }
}

/** One choice out of a few, as radio rows; the chosen one sits on a tinted pill. */
@Composable
fun <T> ChoiceRows(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(BubbleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { option ->
            val chosen = option == selected
            val tint by animateColorAsState(
                if (chosen) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                label = "choice",
            )
            val source = remember { MutableInteractionSource() }
            val scale = rememberSquish(source)
            Row(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(RoundedCornerShape(18.dp))
                    .background(tint)
                    .clickable(interactionSource = source, indication = ripple()) { onSelect(option) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = chosen, onClick = { onSelect(option) })
                Text(label(option), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

private val SWATCHES = listOf(
    0xFFFFFFFF, 0xFFE8E2D6, 0xFFB8C7D9, 0xFF9AD0C2, 0xFFF4C27A, 0xFFF08A7E,
    0xFFC9A7E8, 0xFF7FB2F0, 0xFF6BCB77, 0xFF15181B, 0xFF2F5B85, 0xFF8A3B2E,
)

/**
 * Color choice: swatches, a hex field for any other color and, when [allowAuto], an Auto option
 * that stores null.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorRow(label: String, value: Long?, allowAuto: Boolean, onChange: (Long?) -> Unit) {
    var hex by remember(value) { mutableStateOf(value?.let(StyleCodec::hex).orEmpty()) }
    Column(Modifier.bubble()) {
        RowTitle(label)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(vertical = 8.dp),
        ) {
            if (allowAuto) {
                TextButton(onClick = { onChange(null) }) { Text(if (value == null) "Auto ✓" else "Auto") }
            }
            SWATCHES.forEach { swatch ->
                val selected = value == swatch
                val grow by animateFloatAsState(
                    if (selected) 1.18f else 1f,
                    spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium),
                    label = "swatch",
                )
                Box(
                    Modifier
                        .size(32.dp)
                        .graphicsLayer {
                            scaleX = grow
                            scaleY = grow
                        }
                        .background(Color(swatch), CircleShape)
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray,
                            shape = CircleShape,
                        )
                        .clickable { onChange(swatch) },
                )
            }
        }
        OutlinedTextField(
            value = hex,
            onValueChange = { text ->
                hex = text
                StyleCodec.parseHex(text)?.let(onChange)
            },
            label = { Text("Hex, like #FFAA00") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
