package com.xuyuanlah.droidlauncher.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.xuyuanlah.droidlauncher.data.UsageLogic
import com.xuyuanlah.droidlauncher.ui.theme.LocalLook
import kotlin.math.ceil

/**
 * The pause before a distracting app opens: a slowly breathing circle, the app's time today, and
 * two choices. "Go back" is always ready; "Open" waits until [seconds] have passed.
 */
@Composable
fun NudgeScreen(nudge: Nudge, seconds: Int, onOpen: () -> Unit, onBack: () -> Unit) {
    val look = LocalLook.current
    BackHandler(onBack = onBack)

    // Counts down once per app; a new nudge starts a new pause.
    val wait = remember(nudge.app.key) { Animatable(1f) }
    LaunchedEffect(nudge.app.key, seconds) {
        wait.snapTo(1f)
        wait.animateTo(0f, tween(durationMillis = seconds * 1000, easing = LinearEasing))
    }
    val ready = wait.value <= 0f
    val left = ceil(wait.value * seconds).toInt()

    val breath = rememberInfiniteTransition(label = "breath")
    val swell by breath.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4000), RepeatMode.Reverse),
        label = "swell",
    )
    val veil = if (look.dark) Color(0xF20E1114) else Color(0xF2F4F2EE)

    Box(
        Modifier
            .fillMaxSize()
            .background(veil)
            // Swallows taps so nothing behind the pause reacts, without making the whole page a button.
            .pointerInput(Unit) { detectTapGestures { } }
            // Screen readers announce the pause when it appears.
            .semantics { paneTitle = "Pause before opening ${nudge.app.label}" }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(160.dp)) {
                Box(
                    Modifier
                        .size(160.dp)
                        .graphicsLayer {
                            scaleX = swell
                            scaleY = swell
                        }
                        .background(look.accent.copy(alpha = 0.16f), CircleShape),
                )
                Box(
                    Modifier
                        .size(72.dp)
                        .graphicsLayer {
                            scaleX = swell
                            scaleY = swell
                        }
                        .background(look.accent.copy(alpha = 0.32f), CircleShape),
                )
            }
            Spacer(Modifier.height(32.dp))
            Text("Take a breath", style = look.info.copy(color = look.dimText))
            Spacer(Modifier.height(8.dp))
            Text(
                nudge.app.label,
                style = look.clock.copy(fontSize = look.clock.fontSize * 0.5f, textAlign = TextAlign.Center),
            )
            Spacer(Modifier.height(12.dp))
            val usageLine = when {
                !nudge.usageLoaded -> " "
                nudge.usage == null -> "Allow Usage access in settings to see today's time."
                else -> UsageLogic.describe(nudge.usage)
            }
            Text(usageLine, style = look.info.copy(color = look.dimText, textAlign = TextAlign.Center))
            Spacer(Modifier.height(48.dp))

            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(look.accent)
                    .clickable(role = Role.Button, onClick = onBack)
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                val onAccent = if (look.accent.red * 0.299f + look.accent.green * 0.587f + look.accent.blue * 0.114f > 0.5f) {
                    Color.Black
                } else {
                    Color.White
                }
                Text("Go back", style = look.label.copy(color = onAccent))
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onOpen, enabled = ready) {
                Text(
                    if (ready) "Open ${nudge.app.label}" else "Open in $left",
                    style = look.label.copy(color = if (ready) look.text else look.dimText.copy(alpha = 0.5f)),
                )
            }
        }
    }
}
