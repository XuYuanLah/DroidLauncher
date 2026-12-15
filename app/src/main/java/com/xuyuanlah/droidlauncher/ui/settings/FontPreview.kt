package com.xuyuanlah.droidlauncher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xuyuanlah.droidlauncher.data.BackgroundKind
import com.xuyuanlah.droidlauncher.data.ClockStyle
import com.xuyuanlah.droidlauncher.ui.home.HomeBackground
import com.xuyuanlah.droidlauncher.ui.home.HomeViewModel
import com.xuyuanlah.droidlauncher.ui.home.toHorizontal
import com.xuyuanlah.droidlauncher.ui.home.toTextAlign
import com.xuyuanlah.droidlauncher.ui.theme.LocalLook
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** The preview draws the home screen at this share of its real size, so big clocks still fit. */
private const val PREVIEW_SCALE = 0.6f

private val SAMPLE_APPS = listOf("Messages", "Camera", "Music")

/**
 * A small copy of the home screen drawn with the current fonts, sizes, weights, colors, alignment
 * and background, so every change in the font step shows at once. Uses the first few favorites
 * (or sample names) and the real date; the time and weather are fixed samples.
 */
@Composable
fun FontPreview(vm: HomeViewModel, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val style = look.style
    val settings by vm.settings.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsStateWithLifecycle()
    val image by vm.backgroundImage.collectAsStateWithLifecycle()
    val shape = RoundedCornerShape(20.dp)

    val labels = remember(settings.favorites, apps) {
        val byKey = apps.associateBy { it.key }
        settings.favorites.mapNotNull { byKey[it]?.label }.take(3).ifEmpty { SAMPLE_APPS }
    }
    val date = remember(style.dateFormat) {
        runCatching { LocalDate.now().format(DateTimeFormatter.ofPattern(style.dateFormat)) }.getOrDefault("Mon, 15 Dec")
    }
    fun TextStyle.small() = copy(
        fontSize = fontSize * PREVIEW_SCALE,
        textAlign = style.align.toTextAlign(),
    )

    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 180.dp)
            .clip(shape)
            .border(1.dp, look.text.copy(alpha = 0.18f), shape),
    ) {
        // The system wallpaper does not show through settings, so stand in a soft gradient for it.
        if (style.background == BackgroundKind.Wallpaper) {
            val base = if (look.dark) Color(0xFF1E2630) else Color(0xFFDCE3EA)
            val tint = look.accent.copy(alpha = 0.35f)
            Box(Modifier.matchParentSize().background(Brush.linearGradient(listOf(base, tint))))
        }
        HomeBackground(image, Modifier.matchParentSize())
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = style.align.toHorizontal(),
        ) {
            val clock = look.clock.small()
            when (style.clockStyle) {
                ClockStyle.Line -> Text("12:45", style = clock, maxLines = 1)
                ClockStyle.Stacked -> {
                    val tight = clock.copy(lineHeight = clock.fontSize * 0.95f)
                    Text("12", style = tight)
                    Text("45", style = tight)
                }
            }
            Text(
                "$date · 28° Clear",
                style = look.info.small().copy(color = look.dimText),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(14.dp))
            labels.forEach { label ->
                Text(
                    label,
                    style = look.label.small(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 3.dp),
                )
            }
        }
    }
}
