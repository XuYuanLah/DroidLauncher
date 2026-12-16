package com.xuyuanlah.droidlauncher.ui.home

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.xuyuanlah.droidlauncher.data.BackgroundKind
import com.xuyuanlah.droidlauncher.data.GlossLogic
import com.xuyuanlah.droidlauncher.data.Style
import com.xuyuanlah.droidlauncher.ui.theme.LocalLook

/**
 * Draws the chosen background behind the home screen. The system wallpaper shows through the
 * transparent window, so for it only the dim layer ([DimVeil]) is drawn. A picked image is center-cropped.
 */
@Composable
fun HomeBackground(image: Bitmap?, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val style = look.style

    Box(modifier.fillMaxSize()) {
        when (style.background) {
            BackgroundKind.Wallpaper -> Unit
            BackgroundKind.Solid -> Box(Modifier.fillMaxSize().background(Color(style.backgroundColor)))
            BackgroundKind.Gradient -> Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(style.backgroundColor), Color(style.backgroundColor2)))),
            )
            BackgroundKind.Image -> if (image != null) {
                Image(
                    bitmap = image.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (style.imageBlur > 0) Modifier.blur(style.imageBlur.dp) else Modifier),
                )
            }
        }
        if (style.background == BackgroundKind.Wallpaper || style.background == BackgroundKind.Image) {
            DimVeil(style, look.dark, Modifier.fillMaxSize())
        }
    }
}

/**
 * The dim over a wallpaper or picked image. Dark text on a light theme needs a light veil, white
 * text a dark one. Glossy (the default) draws it as a pane of glass with a sheen ([GlossLogic]);
 * text that is easy to read on the flat veil stays easy to read on it. Also drawn by theme previews.
 */
@Composable
fun DimVeil(style: Style, dark: Boolean, modifier: Modifier = Modifier) {
    if (style.dim <= 0) return
    val tint = if (dark) Color.Black else Color.White
    val brushes = remember(style.dim, style.glossyDim, dark) {
        if (!style.glossyDim) {
            listOf(SolidColor(tint.copy(alpha = GlossLogic.flat(style.dim))))
        } else {
            listOf(
                diagonal(GlossLogic.veilStops(style.dim, dark), tint),
                diagonal(GlossLogic.sheenStops(style.dim), Color.White),
            )
        }
    }
    Box(modifier.drawBehind { brushes.forEach { drawRect(it) } })
}

/** A gradient from the top-left corner to the bottom-right one of whatever it fills. */
private fun diagonal(stops: List<GlossLogic.Stop>, color: Color): Brush = Brush.linearGradient(
    *stops.map { it.at to color.copy(alpha = it.alpha) }.toTypedArray(),
    start = Offset.Zero,
    end = Offset.Infinite,
)
