package com.xuyuanlah.droidlauncher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.xuyuanlah.droidlauncher.data.Align
import com.xuyuanlah.droidlauncher.data.ClockStyle
import com.xuyuanlah.droidlauncher.data.EventInfo
import com.xuyuanlah.droidlauncher.data.HomeElement
import com.xuyuanlah.droidlauncher.data.HomeSettings
import com.xuyuanlah.droidlauncher.data.InfoLines
import com.xuyuanlah.droidlauncher.data.InfoLogic
import com.xuyuanlah.droidlauncher.data.MusicInfo
import com.xuyuanlah.droidlauncher.data.NotificationInfo
import com.xuyuanlah.droidlauncher.data.WeatherInfo
import com.xuyuanlah.droidlauncher.ui.theme.DroidLauncherTheme
import com.xuyuanlah.droidlauncher.ui.theme.LocalLook
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Clock, date and weather, next event and notification preview, in the user's order and alignment.
 * Each is drawn only when turned on and present.
 */
@Composable
fun InfoHeader(
    settings: HomeSettings,
    info: InfoLines,
    onClockClick: () -> Unit,
    onWeatherClick: () -> Unit,
    onEventClick: (EventInfo) -> Unit,
    onNotificationClick: (NotificationInfo) -> Unit,
    onNotificationDismiss: (NotificationInfo) -> Unit,
    musicControls: MusicControls = MusicControls(),
    modifier: Modifier = Modifier,
    /** The custom widgets grid, drawn where Custom widgets sits in the order. */
    widgetBoard: (@Composable () -> Unit)? = null,
) {
    val look = LocalLook.current
    val style = look.style
    val withSeconds = style.clockSeconds && HomeElement.Clock in settings.visible
    val now by produceState(LocalDateTime.now(), withSeconds) {
        val unit = if (withSeconds) ChronoUnit.SECONDS else ChronoUnit.MINUTES
        while (true) {
            val current = LocalDateTime.now()
            value = current
            val next = current.truncatedTo(unit).plus(1, unit)
            delay(ChronoUnit.MILLIS.between(current, next).coerceAtLeast(1))
        }
    }
    val visible = settings.visible
    val timePattern = if (settings.use24Hour) "HH:mm" else "h:mm a"
    val horizontal = style.align.toHorizontal()
    val textAlign = style.align.toTextAlign()
    val info16 = look.info.copy(color = look.dimText, textAlign = textAlign)

    Column(
        verticalArrangement = Arrangement.spacedBy(style.spacing.dp),
        horizontalAlignment = horizontal,
        modifier = modifier.fillMaxWidth(),
    ) {
        style.order.forEach { element ->
            when (element) {
                HomeElement.Clock -> if (HomeElement.Clock in visible) {
                    Clock(now, settings.use24Hour, onClockClick)
                }

                HomeElement.Date -> {
                    val dateText = if (HomeElement.Date in visible) {
                        now.format(DateTimeFormatter.ofPattern(style.dateFormat))
                    } else {
                        null
                    }
                    val weather = info.weather?.takeIf { HomeElement.Weather in visible }
                    if (dateText != null || weather != null) {
                        Row {
                            dateText?.let { Text(it, style = info16) }
                            // The forecast arrives a moment after the date; it fades in beside it instead of popping.
                            Presence(weather, enter = fadeIn(tween(400)) + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
                                Row {
                                    if (dateText != null) Text("  ·  ", style = info16)
                                    Text(
                                        text = "${it.symbol} ${it.temperature}".trim(),
                                        style = info16,
                                        modifier = rememberPressClick(onWeatherClick, onClickLabel = "Open weather")
                                            .semantics { contentDescription = "${it.condition}, ${it.temperature}" },
                                    )
                                }
                            }
                        }
                    }
                }

                HomeElement.NextEvent -> Presence(info.nextEvent?.takeIf { HomeElement.NextEvent in visible }) { event ->
                    val nowMillis = remember(now) { System.currentTimeMillis() }
                    val time = if (event.begin <= nowMillis) {
                        "now"
                    } else {
                        Instant.ofEpochMilli(event.begin).atZone(ZoneId.systemDefault())
                            .format(DateTimeFormatter.ofPattern(timePattern))
                    }
                    Text(
                        text = "${event.title}  ·  $time",
                        style = info16,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = rememberPressClick({ onEventClick(event) }, onClickLabel = "Open in calendar"),
                    )
                }

                HomeElement.Notification -> Presence(info.notification?.takeIf { HomeElement.Notification in visible }) { note ->
                    val nowMillis = remember(now) { System.currentTimeMillis() }
                    NotificationPreview(
                        note = note,
                        age = InfoLogic.age(note.postTime, nowMillis),
                        showContent = settings.notificationContent,
                        onClick = { onNotificationClick(note) },
                        onDismiss = { onNotificationDismiss(note) },
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }

                HomeElement.Music -> Presence(info.music?.takeIf { HomeElement.Music in visible }) { track ->
                    MusicCard(track, info.lyrics, musicControls, Modifier.padding(top = 4.dp))
                }

                HomeElement.Widgets -> if (HomeElement.Widgets in visible) widgetBoard?.invoke()

                else -> Unit
            }
        }
    }
}

/** Callbacks for the music player's buttons; tapping the title opens the player. */
class MusicControls(
    val onPlayPause: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onPrevious: () -> Unit = {},
    val onOpen: () -> Unit = {},
    val onSeek: (Long) -> Unit = {},
)

/** The clock as one line ("09:41") or stacked hours over minutes. Tap opens the alarm app. */
@Composable
private fun Clock(now: LocalDateTime, use24Hour: Boolean, onClick: () -> Unit) {
    val look = LocalLook.current
    val style = look.style
    val hours = now.format(DateTimeFormatter.ofPattern(if (use24Hour) "HH" else "h"))
    val minutes = now.format(DateTimeFormatter.ofPattern("mm"))
    val seconds = if (style.clockSeconds) now.format(DateTimeFormatter.ofPattern("ss")) else null
    val textStyle = look.clock.copy(textAlign = style.align.toTextAlign())
    // Read as one time ("9:41") even when drawn as stacked hours and minutes.
    val spoken = now.format(DateTimeFormatter.ofPattern(if (use24Hour) "H:mm" else "h:mm a"))
    val modifier = rememberPressClick(onClick, onClickLabel = "Open alarms")
        .clearAndSetSemantics { contentDescription = spoken }
    when (style.clockStyle) {
        ClockStyle.Line -> TickText(listOfNotNull(hours, minutes, seconds).joinToString(":"), textStyle, modifier)
        ClockStyle.Stacked -> Column(modifier, horizontalAlignment = style.align.toHorizontal()) {
            val tight = textStyle.copy(lineHeight = textStyle.fontSize * 0.95f)
            TickText(hours, tight)
            TickText(minutes, tight)
            seconds?.let { Text(it, style = look.info.copy(color = look.dimText)) }
        }
    }
}

/** Clock digits that cross-fade when they change, instead of jumping. */
@Composable
private fun TickText(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (fadeIn(tween(260, delayMillis = 80)) togetherWith fadeOut(tween(120))) using SizeTransform(clip = false)
        },
        modifier = modifier,
        label = "clock",
    ) { value -> Text(value, style = style) }
}

/**
 * Shows [content] while [value] is present, growing and fading in when it arrives and out when it
 * goes (a notification, an event, music starting). What was shown last stays drawn while it leaves.
 */
@Composable
private fun <T : Any> Presence(
    value: T?,
    enter: EnterTransition = fadeIn(tween(350)) + expandVertically(tween(350)),
    exit: ExitTransition = fadeOut(tween(250)) + shrinkVertically(tween(300)),
    content: @Composable (T) -> Unit,
) {
    val kept = remember { Kept(value) }
    if (value != null) kept.value = value
    AnimatedVisibility(visible = value != null, enter = enter, exit = exit) {
        kept.value?.let { content(it) }
    }
}

private class Kept<T>(var value: T?)

fun Align.toHorizontal(): Alignment.Horizontal = when (this) {
    Align.Start -> Alignment.Start
    Align.Center -> Alignment.CenterHorizontally
    Align.End -> Alignment.End
}

fun Align.toTextAlign(): TextAlign = when (this) {
    Align.Start -> TextAlign.Start
    Align.Center -> TextAlign.Center
    Align.End -> TextAlign.End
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
    val look = LocalLook.current
    val textAlign = look.style.align.toTextAlign()
    val scope = rememberCoroutineScope()
    val offset = remember(note.key) { Animatable(0f) }
    // If a dismissed notification is still here a moment later (the app re-posted it, or access
    // dropped), slide it back rather than leave an empty gap.
    LaunchedEffect(note.key, offset.isRunning) {
        if (offset.value != 0f && !offset.isRunning) {
            delay(1_500)
            offset.animateTo(0f)
        }
    }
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
            .then(rememberPressClick(onClick, onClickLabel = "Open notification"))
            // Swiping is the only way to dismiss by touch; screen readers get it as an action.
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction("Dismiss") {
                        currentOnDismiss()
                        true
                    },
                )
            },
    ) {
        val small = look.info.copy(fontSize = look.info.fontSize * 0.8f, color = look.dimText, textAlign = textAlign)
        Text("${note.app}  ·  $age", style = small, modifier = Modifier.fillMaxWidth())
        if (showContent) {
            if (note.sender.isNotEmpty()) {
                Text(
                    note.sender,
                    style = look.info.copy(textAlign = textAlign),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (note.text.isNotEmpty()) {
                Text(
                    note.text,
                    style = look.info.copy(fontSize = look.info.fontSize * 0.9f, color = look.dimText, textAlign = textAlign),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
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
