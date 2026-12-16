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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xuyuanlah.droidlauncher.data.BackgroundKind
import com.xuyuanlah.droidlauncher.data.ContrastLogic
import com.xuyuanlah.droidlauncher.data.Style
import com.xuyuanlah.droidlauncher.data.StyleCodec
import com.xuyuanlah.droidlauncher.ui.theme.LocalLook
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
 * is tappable and squishes on press. With [toggled] the whole bubble is one switch for screen
 * readers ("on" or "off" read with the label), so the row and its Switch are not two stops.
 */
@Composable
fun Modifier.bubble(
    onClick: (() -> Unit)? = null,
    color: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    role: Role? = null,
    toggled: Boolean? = null,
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
            when {
                onClick == null -> Modifier
                toggled != null -> Modifier.toggleable(
                    value = toggled,
                    interactionSource = source,
                    indication = ripple(),
                    role = role ?: Role.Switch,
                    onValueChange = { onClick() },
                )
                else -> Modifier.clickable(interactionSource = source, indication = ripple(), role = role, onClick = onClick)
            },
        )
        // 48 dp is the smallest comfortable touch target; most rows are taller anyway.
        .heightIn(min = 48.dp)
        .padding(horizontal = 18.dp, vertical = 12.dp)
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        // Screen readers can jump between section titles.
        modifier = Modifier.padding(start = 12.dp, top = 18.dp, bottom = 2.dp).semantics { heading() },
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
        Modifier.bubble(onClick = { onChange(!checked) }, toggled = checked),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            RowTitle(label)
            subtitle?.let { Subtitle(it) }
        }
        // The bubble is the switch; this one only shows the state.
        Switch(checked = checked, onCheckedChange = null)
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
    Row(Modifier.bubble(onClick = onClick, role = Role.Button), verticalAlignment = Alignment.CenterVertically) {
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
        // Decoration: the row's role already says it opens something.
        modifier = Modifier.padding(start = 8.dp).clearAndSetSemantics { },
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
            // Read as "Icon size, 48 dp" instead of a bare percentage.
            modifier = Modifier.semantics {
                contentDescription = label
                stateDescription = "$shown$suffix"
            },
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
            .padding(6.dp)
            .selectableGroup(),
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
                    // One radio button per row for screen readers: "Dark, selected, 2 of 3".
                    .selectable(
                        selected = chosen,
                        interactionSource = source,
                        indication = ripple(),
                        role = Role.RadioButton,
                    ) { onSelect(option) }
                    .heightIn(min = 48.dp)
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = chosen, onClick = null, modifier = Modifier.padding(14.dp))
                Text(label(option), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** The quick color choices, with the names screen readers say for them. */
private val SWATCHES = listOf(
    0xFFFFFFFF to "White", 0xFFE8E2D6 to "Cream", 0xFFB8C7D9 to "Mist blue", 0xFF9AD0C2 to "Mint",
    0xFFF4C27A to "Amber", 0xFFF08A7E to "Coral", 0xFFC9A7E8 to "Lilac", 0xFF7FB2F0 to "Sky blue",
    0xFF6BCB77 to "Green", 0xFF15181B to "Near black", 0xFF2F5B85 to "Navy", 0xFF8A3B2E to "Brick",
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
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(vertical = 4.dp).selectableGroup(),
        ) {
            if (allowAuto) {
                TextButton(
                    onClick = { onChange(null) },
                    modifier = Modifier.semantics { selected = value == null },
                ) { Text(if (value == null) "Auto ✓" else "Auto") }
            }
            SWATCHES.forEach { (swatch, name) ->
                val selected = value == swatch
                val grow by animateFloatAsState(
                    if (selected) 1.18f else 1f,
                    spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium),
                    label = "swatch",
                )
                // A 32 dp dot inside a 48 dp touch target.
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .selectable(selected = selected, role = Role.RadioButton) { onChange(swatch) }
                        .semantics { contentDescription = name }
                        .padding(8.dp)
                        .graphicsLayer {
                            scaleX = grow
                            scaleY = grow
                        }
                        .background(Color(swatch), CircleShape)
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray,
                            shape = CircleShape,
                        ),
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

/**
 * One tappable line in a picker list or dialog, at least 48 dp tall. [selected] adds a check mark
 * and tells screen readers which line is chosen.
 */
@Composable
fun PickRow(
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = Color.Unspecified,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(
                if (selected != null) {
                    Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                } else {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                },
            )
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = style, color = color, modifier = Modifier.weight(1f, fill = false))
        // The check mark is drawn only; "selected" is already read out.
        if (selected == true) Text("  ✓", style = style, color = color, modifier = Modifier.clearAndSetSemantics { })
    }
}

/** A checkbox line in a dialog: the whole line is one checkbox for touch and for screen readers. */
@Composable
fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * How readable the home screen's text is on the chosen background, as a WCAG contrast ratio, with
 * a warning under 4.5:1. Over a wallpaper or photo the colors behind are unknown, so it gives advice.
 * Screen readers hear the new ratio as colors change.
 */
@Composable
fun ContrastNote(style: Style) {
    val look = LocalLook.current
    val backgrounds = when (style.background) {
        BackgroundKind.Solid -> listOf(style.backgroundColor)
        BackgroundKind.Gradient -> listOf(style.backgroundColor, style.backgroundColor2)
        BackgroundKind.Wallpaper, BackgroundKind.Image -> null
    }
    val polite = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    if (backgrounds == null) {
        Subtitle(
            "On a wallpaper or photo, how easy text is to read depends on the picture. " +
                "If it's hard, raise Dim under Background.",
            Modifier.padding(horizontal = 12.dp),
        )
        return
    }
    val text = look.text.toArgb().toLong() and 0xFFFFFFFFL
    val accent = look.accent.toArgb().toLong() and 0xFFFFFFFFL
    val textRatio = ContrastLogic.worstHomeText(text, backgrounds)
    val accentRatio = backgrounds.minOf { ContrastLogic.ratio(accent, it) }
    val low = textRatio < ContrastLogic.AA_TEXT
    val message = buildString {
        append("Home screen text contrast: ${ContrastLogic.format(textRatio)}, ${ContrastLogic.verdict(textRatio)}.")
        if (low) append(" Aim for at least 4.5:1 with a lighter or darker text color or background.")
        if (accentRatio < ContrastLogic.AA_LARGE) {
            append(" The accent color is hard to see on this background (${ContrastLogic.format(accentRatio)}).")
        }
    }
    Text(
        message,
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp),
        color = if (low || accentRatio < ContrastLogic.AA_LARGE) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = polite.padding(horizontal = 12.dp, vertical = 2.dp),
    )
}
