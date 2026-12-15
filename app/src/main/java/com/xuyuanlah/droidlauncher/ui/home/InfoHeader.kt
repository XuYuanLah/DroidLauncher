package com.xuyuanlah.droidlauncher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xuyuanlah.droidlauncher.data.EventInfo
import com.xuyuanlah.droidlauncher.data.HomeElement
import com.xuyuanlah.droidlauncher.data.HomeSettings
import com.xuyuanlah.droidlauncher.data.InfoLines
import com.xuyuanlah.droidlauncher.data.InfoLogic
import com.xuyuanlah.droidlauncher.data.NotificationInfo
import com.xuyuanlah.droidlauncher.data.WeatherInfo
import com.xuyuanlah.droidlauncher.ui.theme.DroidLauncherTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/** Clock, date and weather, next event and notification preview, each drawn only when turned on and present. */
@Composable
fun InfoHeader(
    settings: HomeSettings,
    info: InfoLines,
    onClockClick: () -> Unit,
    onWeatherClick: () -> Unit,
    onEventClick: (EventInfo) -> Unit,
    onNotificationClick: (NotificationInfo) -> Unit,
    onNotificationDismiss: (NotificationInfo) -> Unit,
) {
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            val current = LocalDateTime.now()
            value = current
            val nextMinute = current.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
            delay(ChronoUnit.MILLIS.between(current, nextMinute).coerceAtLeast(1))
        }
    }
    val visible = settings.visible
    val dim = Color.White.copy(alpha = 0.75f)
    val timePattern = if (settings.use24Hour) "HH:mm" else "h:mm a"

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (HomeElement.Clock in visible) {
            Text(
                text = now.format(DateTimeFormatter.ofPattern(if (settings.use24Hour) "HH:mm" else "h:mm")),
                fontSize = 72.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier.clickable(onClick = onClockClick),
            )
        }

        val dateText = if (HomeElement.Date in visible) now.format(DateTimeFormatter.ofPattern("EEE, d MMM")) else null
        val weather = info.weather?.takeIf { HomeElement.Weather in visible }
        if (dateText != null || weather != null) {
            Row {
                dateText?.let { Text(it, style = MaterialTheme.typography.titleMedium, color = dim) }
                if (dateText != null && weather != null) {
                    Text("  ·  ", style = MaterialTheme.typography.titleMedium, color = dim)
                }
                weather?.let {
                    Text(
                        text = "${it.symbol} ${it.temperature}".trim(),
                        style = MaterialTheme.typography.titleMedium,
                        color = dim,
                        modifier = Modifier
                            .clickable(onClick = onWeatherClick)
                            .semantics { contentDescription = "${it.condition}, ${it.temperature}" },
                    )
                }
            }
        }

        info.nextEvent?.takeIf { HomeElement.NextEvent in visible }?.let { event ->
            val nowMillis = remember(now) { System.currentTimeMillis() }
            val time = if (event.begin <= nowMillis) {
                "now"
            } else {
                Instant.ofEpochMilli(event.begin).atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern(timePattern))
            }
            Text(
                text = "${event.title}  ·  $time",
                style = MaterialTheme.typography.titleMedium,
                color = dim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable { onEventClick(event) },
            )
        }

        info.notification?.takeIf { HomeElement.Notification in visible }?.let { note ->
            val nowMillis = remember(now) { System.currentTimeMillis() }
            NotificationPreview(
                note = note,
                age = InfoLogic.age(note.postTime, nowMillis),
                showContent = settings.notificationContent,
                onClick = { onNotificationClick(note) },
                onDismiss = { onNotificationDismiss(note) },
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

/** One notification: tap opens it, a horizontal swipe past a third of the width dismisses it. */
@Composable
private fun NotificationPreview(
    note: NotificationInfo,
    age: String,
    showContent: Boolean,
    onClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dim = Color.White.copy(alpha = 0.75f)
    val scope = rememberCoroutineScope()
    val offset = remember(note.key) { Animatable(0f) }
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    Column(
        modifier
            .fillMaxWidth()
            .offset { IntOffset(offset.value.roundToInt(), 0) }
            .graphicsLayer { alpha = 1f - (abs(offset.value) / size.width.coerceAtLeast(1f)).coerceIn(0f, 1f) }
            .pointerInput(note.key) {
                val threshold = size.width / 3f
                detectHorizontalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            if (abs(offset.value) > threshold) {
                                val target = if (offset.value > 0) size.width.toFloat() else -size.width.toFloat()
                                offset.animateTo(target)
                                currentOnDismiss()
                            } else {
                                offset.animateTo(0f)
                            }
                        }
                    },
                    onDragCancel = { scope.launch { offset.animateTo(0f) } },
                ) { change, dragAmount ->
                    change.consume()
                    scope.launch { offset.snapTo(offset.value + dragAmount) }
                }
            }
            .clickable(onClick = onClick),
    ) {
        Text("${note.app}  ·  $age", style = MaterialTheme.typography.labelMedium, color = dim)
        if (showContent) {
            if (note.sender.isNotEmpty()) {
                Text(note.sender, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (note.text.isNotEmpty()) {
                Text(
                    note.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = dim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF20262C, widthDp = 400, heightDp = 500)
@Composable
private fun InfoHeaderPreview() {
    DroidLauncherTheme {
        InfoHeader(
            settings = HomeSettings(),
            info = InfoLines(
                weather = WeatherInfo("28°", "Clear", "☀\uFE0E"),
                nextEvent = EventInfo(1, "Movie night", System.currentTimeMillis() + 3_600_000, 0),
                notification = NotificationInfo("k", "org.example", "Signal", System.currentTimeMillis() - 3_600_000, "Alex", "See you there"),
            ),
            onClockClick = {},
            onWeatherClick = {},
            onEventClick = {},
            onNotificationClick = {},
            onNotificationDismiss = {},
        )
    }
}
