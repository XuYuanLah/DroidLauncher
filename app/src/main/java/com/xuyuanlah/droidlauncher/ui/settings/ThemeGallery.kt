package com.xuyuanlah.droidlauncher.ui.settings

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xuyuanlah.droidlauncher.data.BackgroundKind
import com.xuyuanlah.droidlauncher.data.BuiltInTheme
import com.xuyuanlah.droidlauncher.data.BuiltInThemes
import com.xuyuanlah.droidlauncher.data.ClockStyle
import com.xuyuanlah.droidlauncher.data.HomeSettings
import com.xuyuanlah.droidlauncher.data.IconShape
import com.xuyuanlah.droidlauncher.data.IconStyle
import com.xuyuanlah.droidlauncher.data.Style
import com.xuyuanlah.droidlauncher.ui.home.HomeViewModel
import com.xuyuanlah.droidlauncher.ui.theme.rememberLook
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** The built-in themes as a row of phone-shaped previews. Tapping one shows it larger, to apply or copy. */
@Composable
fun ThemeGallery(vm: HomeViewModel, settings: HomeSettings, onCopied: (String) -> Unit) {
    var open by remember { mutableStateOf<BuiltInTheme?>(null) }
    val scope = rememberCoroutineScope()

    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(BuiltInThemes.ALL, key = { it.id }) { theme ->
            val inUse = settings.activeTheme == theme.activeId
            Column(
                Modifier
                    .width(112.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { open = theme }
                    .semantics { contentDescription = "${theme.name} theme" + if (inUse) ", in use" else "" },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ThemePreview(
                    theme.style,
                    picture = null,
                    vm = vm,
                    modifier = Modifier
                        .size(112.dp, 200.dp)
                        .then(
                            if (inUse) {
                                Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp))
                            } else {
                                Modifier
                            },
                        ),
                )
                Text(
                    theme.name + if (inUse) "  ✓" else "",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                )
            }
        }
    }

    open?.let { theme ->
        AlertDialog(
            onDismissRequest = { open = null },
            title = { Text(theme.name) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    ThemePreview(theme.style, picture = null, vm = vm, modifier = Modifier.size(170.dp, 302.dp))
                    Text(theme.blurb, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 14.dp))
                    Subtitle("Your favorites, layout and gestures stay as they are.")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.applyBuiltIn(theme)
                    open = null
                }) { Text("Apply") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        open = null
                        scope.launch { onCopied(vm.copyBuiltIn(theme).name) }
                    }) { Text("Copy to edit") }
                    TextButton(onClick = { open = null }) { Text("Close") }
                }
            },
        )
    }
}

/**
 * A small home screen drawn from [style]: its background, clock, date and a few favorites in its
 * fonts, colors and icon look. Sizes follow the preview's width, as if the phone were 360 dp wide.
 * [picture] is the theme's own image for image backgrounds; the system wallpaper is suggested by a
 * soft gradient, since reading it needs a permission the launcher does not ask for.
 */
@Composable
fun ThemePreview(style: Style, picture: Bitmap?, vm: HomeViewModel, modifier: Modifier = Modifier) {
    val fontsVersion by vm.fontsVersion.collectAsStateWithLifecycle()
    val look = rememberLook(style, vm.fontRepository, fontsVersion)
    val density = LocalDensity.current
    val shape = RoundedCornerShape(18.dp)

    BoxWithConstraints(modifier.clip(shape)) {
        val scale = maxWidth.value / 360f
        val topGap = maxHeight * 0.06f
        fun TextStyle.scaled(size: Int) = with(density) {
            val px = (size * scale).dp.toSp()
            copy(fontSize = px, lineHeight = px * 1.1f)
        }

        // Background, as HomeBackground draws it.
        val fill = when (style.background) {
            BackgroundKind.Solid -> Modifier.background(Color(style.backgroundColor))
            BackgroundKind.Gradient -> Modifier.background(
                Brush.verticalGradient(listOf(Color(style.backgroundColor), Color(style.backgroundColor2))),
            )
            else -> Modifier.background(
                Brush.linearGradient(
                    if (look.dark) {
                        listOf(Color(0xFF55657A), Color(0xFF2A3340), Color(0xFF151A21))
                    } else {
                        listOf(Color(0xFFF4E9DC), Color(0xFFD5E0EA), Color(0xFFB9C8D6))
                    },
                ),
            )
        }
        Box(Modifier.fillMaxSize().then(fill))
        if (style.background == BackgroundKind.Image && picture != null) {
            Image(
                bitmap = picture.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (style.imageBlur > 0) Modifier.blur((style.imageBlur * scale).dp) else Modifier),
            )
        }
        if (style.background == BackgroundKind.Wallpaper || style.background == BackgroundKind.Image) {
            Box(Modifier.fillMaxSize().background((if (look.dark) Color.Black else Color.White).copy(alpha = style.dim / 100f)))
        }

        Column(Modifier.fillMaxSize().padding(horizontal = (28 * scale).dp, vertical = (36 * scale).dp)) {
            Spacer(Modifier.height(topGap))
            val time = if (style.clockSeconds) "12:45:30" else "12:45"
            Text(
                if (style.clockStyle == ClockStyle.Stacked) "12\n45" else time,
                style = look.clock.scaled(style.clockText.size).let {
                    if (style.clockStyle == ClockStyle.Stacked) it.copy(lineHeight = it.fontSize * 0.92f) else it
                },
                maxLines = 2,
                softWrap = false,
            )
            Text(
                remember(style.dateFormat) {
                    runCatching { LocalDate.now().format(DateTimeFormatter.ofPattern(style.dateFormat)) }.getOrDefault("")
                },
                style = look.info.scaled(style.infoText.size).copy(color = look.dimText),
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier.padding(top = (6 * scale).dp),
            )
            Spacer(Modifier.weight(1f))
            val iconShape: Shape = when (style.iconShape) {
                IconShape.Circle -> CircleShape
                IconShape.Rounded -> RoundedCornerShape(30)
                IconShape.Square -> RectangleShape
                IconShape.Original -> RoundedCornerShape(24)
            }
            PREVIEW_APPS.forEachIndexed { i, label ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = (8 * scale).dp),
                ) {
                    if (style.iconStyle != IconStyle.None) {
                        val color = if (style.iconStyle == IconStyle.Themed) look.accent.copy(alpha = 0.85f) else SWATCHES[i]
                        Box(
                            Modifier
                                .size((style.iconSize * scale).dp)
                                .clip(iconShape)
                                .background(color),
                        )
                        Spacer(Modifier.width((14 * scale).dp))
                    }
                    Text(label, style = look.label.scaled(style.labelText.size), maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

private val PREVIEW_APPS = listOf("Phone", "Messages", "Camera", "Music")

/** Stand-ins for colorful system icons. */
private val SWATCHES = listOf(Color(0xFF4CAF7D), Color(0xFF4A90E2), Color(0xFF8E8E93), Color(0xFFF25C54))
