package com.xuyuanlah.droidlauncher.ui.home

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.xuyuanlah.droidlauncher.data.BackgroundKind
import com.xuyuanlah.droidlauncher.ui.theme.LocalLook

/**
 * Draws the chosen background behind the home screen. The system wallpaper shows through the
 * transparent window, so for it only the dim layer is drawn. A picked image is center-cropped.
 */
@Composable
fun HomeBackground(image: Bitmap?, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val style = look.style
    // Dark text on a light theme needs a light veil, white text a dark one.
    val veil = (if (look.dark) Color.Black else Color.White).copy(alpha = style.dim / 100f)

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
            Box(Modifier.fillMaxSize().background(veil))
        }
    }
}
