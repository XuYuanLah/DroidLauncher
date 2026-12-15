package com.xuyuanlah.droidlauncher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.xuyuanlah.droidlauncher.data.StyleCodec
import kotlin.math.roundToInt

/* Small building blocks shared by the settings pages. */

@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
}

@Composable
fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** A missing permission under the switch that needs it, with the button that fixes it. */
@Composable
fun GrantRow(reason: String, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            reason,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onClick) { Text(action) }
    }
}

/** A row that opens a sub-page or dialog, with the current value underneath. */
@Composable
fun NavRow(label: String, value: String? = null, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        value?.let { Hint(it) }
    }
}

/**
 * Integer slider. It moves freely while dragged and saves once on release, so dragging does not
 * write settings on every frame.
 */
@Composable
fun SliderRow(label: String, value: Int, range: IntRange, step: Int = 1, suffix: String = "", onChange: (Int) -> Unit) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val shown = dragging?.roundToInt() ?: value
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text("$shown$suffix", style = MaterialTheme.typography.bodyMedium)
        }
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

/** One choice out of a few, as radio rows. */
@Composable
fun <T> ChoiceRows(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Column {
        options.forEach { option ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(option) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = option == selected, onClick = { onSelect(option) })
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
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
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
                Box(
                    Modifier
                        .size(32.dp)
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
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
