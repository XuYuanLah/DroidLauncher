package com.xuyuanlah.droidlauncher.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xuyuanlah.droidlauncher.data.Align
import com.xuyuanlah.droidlauncher.data.BatteryInfo
import com.xuyuanlah.droidlauncher.data.CustomWidget
import com.xuyuanlah.droidlauncher.data.CustomWidgetLogic
import com.xuyuanlah.droidlauncher.data.EventInfo
import com.xuyuanlah.droidlauncher.data.WeatherInfo
import com.xuyuanlah.droidlauncher.data.WidgetFont
import com.xuyuanlah.droidlauncher.data.WidgetKind
import com.xuyuanlah.droidlauncher.data.WidgetSurface
import com.xuyuanlah.droidlauncher.data.WidgetTint
import com.xuyuanlah.droidlauncher.ui.theme.LocalLook
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as DayNameStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** What custom widgets show; each part is null or empty until its source has data. */
@Immutable
data class WidgetData(
    val weather: WeatherInfo? = null,
    val battery: BatteryInfo? = null,
    val events: List<EventInfo> = emptyList(),
    val use24Hour: Boolean = true,
)

private val LowBattery = Color(0xFFF08A7E)

/** One custom widget, drawn to fill the space it is given, in its own colors, font and background. */
@Composable
fun CustomWidgetView(widget: CustomWidget, data: WidgetData, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val color = when (widget.tint) {
        WidgetTint.Text -> look.text
        WidgetTint.Accent -> look.accent
        WidgetTint.Soft -> look.dimText
        WidgetTint.Custom -> Color(widget.color)
    }
    val base = when (widget.font) {
        WidgetFont.Clock -> look.clock
        WidgetFont.Info -> look.info
        WidgetFont.Label -> look.label
    }
    val s = WidgetText(
        style = base.copy(color = color, textAlign = widget.align.toTextAlign(), shadow = null),
        soft = color.copy(alpha = color.alpha * 0.72f),
        scale = widget.scale / 100f,
        horizontal = widget.align.toHorizontal(),
    )
    val shape = RoundedCornerShape(widget.corner.dp)
    val strength = widget.opacity / 100f
    val surface = when (widget.surface) {
        WidgetSurface.None -> Modifier
        WidgetSurface.Card -> Modifier.clip(shape).background(look.text.copy(alpha = strength))
        WidgetSurface.Outline -> Modifier.clip(shape).border(1.5.dp, look.text.copy(alpha = (strength * 2f + 0.1f).coerceAtMost(1f)), shape)
    }
    Box(
        modifier
            .then(surface)
            .padding(if (widget.surface == WidgetSurface.None) 4.dp else 12.dp),
        contentAlignment = when (widget.align) {
            Align.Start -> Alignment.CenterStart
            Align.Center -> Alignment.Center
            Align.End -> Alignment.CenterEnd
        },
    ) {
        when (widget.kind) {
            WidgetKind.Clock -> ClockWidget(widget, data, s)
            WidgetKind.Weather -> WeatherWidget(widget, data.weather, s)
            WidgetKind.Battery -> BatteryWidget(widget, data.battery, s, color)
            WidgetKind.Calendar -> CalendarWidget(widget, data, s, color)
            WidgetKind.Note -> NoteWidget(widget, s)
        }
    }
}

/** Resolved text settings for one widget. */
private class WidgetText(
    val style: TextStyle,
    val soft: Color,
    val scale: Float,
    val horizontal: Alignment.Horizontal,
)

/** The time now, updated on the minute (or second). */
@Composable
private fun rememberNow(seconds: Boolean = false): LocalDateTime {
    val now by produceState(LocalDateTime.now(), seconds) {
        val unit = if (seconds) ChronoUnit.SECONDS else ChronoUnit.MINUTES
        while (true) {
            val current = LocalDateTime.now()
            value = current
            delay(ChronoUnit.MILLIS.between(current, current.truncatedTo(unit).plus(1, unit)).coerceAtLeast(1))
        }
    }
    return now
}

/** Text that grows to fill its box, up to [max] (times the widget's scale), on [lines] lines at most. */
@Composable
private fun FitText(
    text: String,
    style: TextStyle,
    max: TextUnit,
    modifier: Modifier = Modifier,
    lines: Int = 1,
    min: TextUnit = 8.sp,
) {
    val top = if (max.value < min.value) min else max
    BasicText(
        text = text,
        style = style,
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = min, maxFontSize = top, stepSize = 1.sp),
        modifier = modifier,
    )
}

/** Font size for text that should fill about [fraction] of [height]. */
@Composable
private fun sizeFor(height: Dp, fraction: Float, scale: Float): TextUnit =
    with(LocalDensity.current) { (height * fraction * scale).toSp() }

@Composable
private fun ColumnScope.Line(text: String, s: WidgetText, weight: Float, max: TextUnit, soft: Boolean = false, lines: Int = 1) {
    FitText(
        text = text,
        style = if (soft) s.style.copy(color = s.soft, fontWeight = FontWeight.Normal) else s.style,
        max = max,
        lines = lines,
        modifier = Modifier.fillMaxWidth().weight(weight),
    )
}

@Composable
private fun ClockWidget(widget: CustomWidget, data: WidgetData, s: WidgetText) {
    val now = rememberNow()
    val date = now.format(DateTimeFormatter.ofPattern("EEE, d MMM"))
    val hours = now.format(DateTimeFormatter.ofPattern(if (data.use24Hour) "HH" else "h"))
    val minutes = now.format(DateTimeFormatter.ofPattern("mm"))
    BoxWithConstraints(Modifier.fillMaxSize().semantics { contentDescription = "$hours:$minutes, $date" }) {
        val h = maxHeight
        when (widget.variantName) {
            "Analog" -> Column(Modifier.fillMaxSize(), horizontalAlignment = s.horizontal, verticalArrangement = Arrangement.Center) {
                AnalogFace(now, s.style.color, Modifier.weight(1f).aspectRatio(1f, matchHeightConstraintsFirst = true))
                if (widget.detail) {
                    FitText(date, s.style.copy(color = s.soft), sizeFor(h, 0.16f, s.scale), Modifier.fillMaxWidth().padding(top = 4.dp))
                }
            }
            "Stacked" -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                val big = sizeFor(h, if (widget.detail) 0.42f else 0.5f, s.scale)
                val tight = s.style.copy(lineHeight = big * 0.95f)
                FitText(hours, tight, big, Modifier.fillMaxWidth().weight(1f))
                FitText(minutes, tight, big, Modifier.fillMaxWidth().weight(1f))
                if (widget.detail) Line(date, s, 0.4f, sizeFor(h, 0.14f, s.scale), soft = true)
            }
            else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                Line("$hours:$minutes", s, 1f, sizeFor(h, if (widget.detail) 0.62f else 0.85f, s.scale))
                if (widget.detail) Line(date, s, 0.32f, sizeFor(h, 0.2f, s.scale), soft = true)
            }
        }
    }
}

/** A plain analog face: twelve ticks, hour and minute hands. */
@Composable
private fun AnalogFace(now: LocalDateTime, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val r = min(size.width, size.height) / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        val stroke = r * 0.06f
        drawCircle(color.copy(alpha = 0.25f), radius = r - stroke / 2, center = c, style = Stroke(stroke * 0.6f))
        for (i in 0 until 12) {
            val a = i * PI / 6
            val outer = r * 0.86f
            val inner = if (i % 3 == 0) r * 0.70f else r * 0.78f
            drawLine(
                color.copy(alpha = if (i % 3 == 0) 0.9f else 0.5f),
                Offset(c.x + (sin(a) * inner).toFloat(), c.y - (cos(a) * inner).toFloat()),
                Offset(c.x + (sin(a) * outer).toFloat(), c.y - (cos(a) * outer).toFloat()),
                strokeWidth = stroke * 0.5f,
                cap = StrokeCap.Round,
            )
        }
        fun hand(turns: Double, length: Float, width: Float) {
            val a = turns * 2 * PI
            drawLine(
                color,
                c,
                Offset(c.x + (sin(a) * length).toFloat(), c.y - (cos(a) * length).toFloat()),
                strokeWidth = width,
                cap = StrokeCap.Round,
            )
        }
        hand(((now.hour % 12) + now.minute / 60.0) / 12.0, r * 0.48f, stroke * 1.2f)
        hand(now.minute / 60.0, r * 0.72f, stroke * 0.8f)
        drawCircle(color, radius = stroke, center = c)
    }
}

@Composable
private fun WeatherWidget(widget: CustomWidget, weather: WeatherInfo?, s: WidgetText) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = maxHeight
        val temp = weather?.temperature ?: "--°"
        val symbol = weather?.symbol.orEmpty()
        val condition = weather?.condition ?: "No weather yet"
        Column(
            Modifier.fillMaxSize().semantics { contentDescription = "$condition, $temp" },
            verticalArrangement = Arrangement.Center,
        ) {
            if (widget.variantName == "Large") {
                if (symbol.isNotEmpty()) Line(symbol, s, 0.5f, sizeFor(h, 0.28f, s.scale))
                Line(temp, s, 1f, sizeFor(h, 0.5f, s.scale))
                if (widget.detail || weather == null) Line(condition, s, 0.35f, sizeFor(h, 0.16f, s.scale), soft = true)
            } else {
                Line("$symbol $temp".trim(), s, 1f, sizeFor(h, if (widget.detail) 0.55f else 0.75f, s.scale))
                if (widget.detail || weather == null) Line(condition, s, 0.4f, sizeFor(h, 0.2f, s.scale), soft = true)
            }
        }
    }
}

@Composable
private fun BatteryWidget(widget: CustomWidget, battery: BatteryInfo?, s: WidgetText, color: Color) {
    val percent = battery?.percent
    val charging = battery?.charging == true
    val fill = if (percent != null && percent <= 15 && !charging) LowBattery else color
    val label = percent?.let { "$it%" } ?: "--%"
    val chargeNote = if (widget.detail && charging) "Charging" else null
    BoxWithConstraints(
        Modifier.fillMaxSize().semantics {
            contentDescription = "Battery $label" + if (charging) ", charging" else ""
        },
    ) {
        val h = maxHeight
        when (widget.variantName) {
            "Ring" -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true)) {
                    val stroke = size.minDimension * 0.09f
                    val inset = stroke / 2
                    val arcSize = androidx.compose.ui.geometry.Size(size.minDimension - stroke, size.minDimension - stroke)
                    val topLeft = Offset((size.width - arcSize.width) / 2, inset + (size.height - size.minDimension) / 2)
                    drawArc(color.copy(alpha = 0.2f), 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
                    drawArc(fill, -90f, 360f * (percent ?: 0) / 100f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                Column(
                    Modifier.fillMaxHeight(0.5f).aspectRatio(1.3f, matchHeightConstraintsFirst = true),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val centered = WidgetText(s.style.copy(textAlign = TextAlign.Center), s.soft, s.scale, Alignment.CenterHorizontally)
                    Line((if (chargeNote != null) "⚡" else "") + label, centered, 1f, sizeFor(h, 0.24f, s.scale))
                }
            }
            "Bar" -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                Line(label, s, 1f, sizeFor(h, 0.42f, s.scale))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .height((h * 0.12f).coerceIn(6.dp, 18.dp))
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.2f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(((percent ?: 0) / 100f).coerceIn(0f, 1f))
                            .clip(CircleShape)
                            .background(fill),
                    )
                }
                chargeNote?.let { Line(it, s, 0.35f, sizeFor(h, 0.16f, s.scale), soft = true) }
            }
            else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                Line(label, s.copyColor(fill), 1f, sizeFor(h, if (chargeNote != null) 0.55f else 0.75f, s.scale))
                chargeNote?.let { Line(it, s, 0.35f, sizeFor(h, 0.2f, s.scale), soft = true) }
            }
        }
    }
}

private fun WidgetText.copyColor(color: Color) = WidgetText(style.copy(color = color), soft, scale, horizontal)

@Composable
private fun CalendarWidget(widget: CustomWidget, data: WidgetData, s: WidgetText, color: Color) {
    val now = rememberNow()
    val today = now.toLocalDate()
    val timeFormat = remember(data.use24Hour) { DateTimeFormatter.ofPattern(if (data.use24Hour) "HH:mm" else "h:mm a") }
    fun time(e: EventInfo) = if (e.allDay) {
        "All day"
    } else if (e.begin <= System.currentTimeMillis()) {
        "Now"
    } else {
        Instant.ofEpochMilli(e.begin).atZone(ZoneId.systemDefault()).format(timeFormat)
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = maxHeight
        when (widget.variantName) {
            "Agenda" -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val small = (14f * s.scale).sp
                val heading = s.style.copy(color = s.soft, fontSize = small, fontWeight = FontWeight.Medium)
                BasicText(today.format(DateTimeFormatter.ofPattern("EEEE d MMMM")), style = heading, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
                if (data.events.isEmpty()) {
                    BasicText("Nothing else today", style = s.style.copy(fontSize = (15f * s.scale).sp), modifier = Modifier.fillMaxWidth())
                }
                data.events.forEach { e ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BasicText(time(e), style = s.style.copy(color = s.soft, fontSize = small, textAlign = TextAlign.Start), maxLines = 1)
                        BasicText(
                            e.title,
                            style = s.style.copy(fontSize = (15f * s.scale).sp, textAlign = TextAlign.Start),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            "Month" -> MonthGrid(today, s, color, h)
            else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                val next = data.events.firstOrNull { !it.allDay } ?: data.events.firstOrNull()
                val showNext = widget.detail && next != null
                Line(today.format(DateTimeFormatter.ofPattern("EEEE")), s, 0.32f, sizeFor(h, 0.15f, s.scale), soft = true)
                Line(today.dayOfMonth.toString(), s, 1f, sizeFor(h, if (showNext) 0.42f else 0.55f, s.scale))
                Line(today.format(DateTimeFormatter.ofPattern("MMMM")), s, 0.32f, sizeFor(h, 0.15f, s.scale), soft = true)
                if (showNext && next != null) Line("${time(next)}  ${next.title}", s, 0.32f, sizeFor(h, 0.13f, s.scale))
            }
        }
    }
}

/** This month as a small grid, today ringed. */
@Composable
private fun MonthGrid(today: LocalDate, s: WidgetText, color: Color, height: Dp) {
    // Read through the configuration, so a language change redraws the weekday names.
    val locale = LocalConfiguration.current.locales[0] ?: Locale.ROOT
    val firstDay = remember(locale) { WeekFields.of(locale).firstDayOfWeek }
    val weeks = remember(today, firstDay) { CustomWidgetLogic.monthWeeks(today, firstDay) }
    val rows = weeks.size + 2
    val cell = sizeFor(height / rows, 0.62f, s.scale)
    val plain = s.style.copy(fontSize = cell, textAlign = TextAlign.Center, lineHeight = cell)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
        BasicText(
            today.format(DateTimeFormatter.ofPattern("MMMM")),
            style = s.style.copy(fontSize = cell, fontWeight = FontWeight.Medium),
            maxLines = 1,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth()) {
            (0 until 7).forEach { i ->
                val day = firstDay.plus(i.toLong())
                BasicText(
                    day.getDisplayName(DayNameStyle.NARROW, locale),
                    style = plain.copy(color = s.soft),
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        weeks.forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { day ->
                    val isToday = day == today.dayOfMonth
                    Box(
                        Modifier
                            .weight(1f)
                            .drawBehind {
                                if (isToday) drawCircle(color.copy(alpha = 0.25f), radius = min(size.width, size.height) * 0.58f)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            day?.toString().orEmpty(),
                            style = if (isToday) plain.copy(fontWeight = FontWeight.Bold) else plain,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteWidget(widget: CustomWidget, s: WidgetText) {
    val empty = widget.text.isBlank()
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val large = widget.variantName == "Large"
        FitText(
            text = if (empty) "Tap to write a note" else widget.text,
            style = if (empty) s.style.copy(color = s.soft) else s.style,
            max = sizeFor(maxHeight, if (large) 0.6f else 0.36f, s.scale),
            lines = if (large) 2 else 4,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
