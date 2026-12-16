package com.xuyuanlah.droidlauncher.data

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * The widgets the user designs in the launcher itself (not the system widget slot). Each kind has a
 * few looks ([variants]) and one optional extra line, switched with [detailLabel].
 */
enum class WidgetKind(
    val label: String,
    val description: String,
    val variants: List<String>,
    val detailLabel: String?,
    val defaultWidth: Int,
    val defaultHeight: Int,
) {
    Clock("Clock", "Digital, stacked or analog", listOf("Digital", "Stacked", "Analog"), "Show the date", 4, 2),
    Weather("Weather", "Temperature and sky", listOf("Compact", "Large"), "Show the condition", 2, 2),
    Battery("Battery", "Charge as a ring, bar or number", listOf("Ring", "Bar", "Number"), "Show when charging", 2, 2),
    Calendar("Calendar", "Today, the agenda or the month", listOf("Today", "Agenda", "Month"), "Show the next event", 2, 2),
    Note("Note", "A few words of your own", listOf("Plain", "Large"), null, 4, 1),
}

/** What sits behind a widget. */
enum class WidgetSurface(val label: String) {
    None("No background"),
    Card("Card"),
    Outline("Outline"),
}

/** Where a widget's text color comes from. */
enum class WidgetTint(val label: String) {
    Text("Theme text"),
    Accent("Accent color"),
    Soft("Soft text"),
    Custom("Custom color"),
}

/** Which of the theme's fonts a widget uses. */
enum class WidgetFont(val label: String) {
    Clock("Clock font"),
    Info("Info font"),
    Label("App label font"),
}

/**
 * One designed widget and its place on the home screen's widget grid: column [col] and row [row]
 * of its top-left cell, [width] by [height] cells. The grid is [CustomWidgetLogic.COLUMNS] wide.
 */
data class CustomWidget(
    val id: String,
    val kind: WidgetKind,
    val col: Int = 0,
    val row: Int = 0,
    val width: Int = kind.defaultWidth,
    val height: Int = kind.defaultHeight,
    /** Index into [WidgetKind.variants]. */
    val variant: Int = 0,
    val surface: WidgetSurface = WidgetSurface.Card,
    /** Card tint strength, or outline strength, in percent. */
    val opacity: Int = 12,
    /** Corner radius in dp. */
    val corner: Int = 24,
    /** Text size in percent of what fits. */
    val scale: Int = 100,
    val align: Align = Align.Center,
    val tint: WidgetTint = WidgetTint.Text,
    /** ARGB, used when [tint] is [WidgetTint.Custom]. */
    val color: Long = 0xFFFFFFFF,
    val font: WidgetFont = if (kind == WidgetKind.Clock) WidgetFont.Clock else WidgetFont.Info,
    /** The kind's extra line (see [WidgetKind.detailLabel]). */
    val detail: Boolean = true,
    /** The note's words. */
    val text: String = "",
) {
    val variantName: String get() = kind.variants.getOrElse(variant) { kind.variants.first() }
}

/** Grid placement, storage and small calculations for [CustomWidget]s. No Android types here, so it is unit tested. */
object CustomWidgetLogic {
    const val COLUMNS = 4
    const val MAX_HEIGHT = 6
    const val MAX_ROW = 40
    val OPACITY = 0..60
    val CORNER = 0..40
    val SCALE = 50..150

    /** Keeps size and position inside the grid. */
    fun clamp(w: CustomWidget): CustomWidget {
        val width = w.width.coerceIn(1, COLUMNS)
        val height = w.height.coerceIn(1, MAX_HEIGHT)
        return w.copy(
            width = width,
            height = height,
            col = w.col.coerceIn(0, COLUMNS - width),
            row = w.row.coerceIn(0, MAX_ROW),
            variant = w.variant.coerceIn(0, w.kind.variants.lastIndex),
            opacity = w.opacity.coerceIn(OPACITY),
            corner = w.corner.coerceIn(CORNER),
            scale = w.scale.coerceIn(SCALE),
        )
    }

    fun overlaps(a: CustomWidget, b: CustomWidget): Boolean =
        a.col < b.col + b.width && b.col < a.col + a.width && a.row < b.row + b.height && b.row < a.row + a.height

    /** Rows the grid needs to show every widget. */
    fun rows(widgets: List<CustomWidget>): Int = widgets.maxOfOrNull { it.row + it.height } ?: 0

    /** The first free spot, top to bottom and left to right, for a widget of [width] by [height]. */
    fun firstFree(widgets: List<CustomWidget>, width: Int, height: Int): Pair<Int, Int> {
        val w = width.coerceIn(1, COLUMNS)
        val probe = CustomWidget(id = "", kind = WidgetKind.Note, width = w, height = height.coerceIn(1, MAX_HEIGHT))
        for (row in 0..MAX_ROW) {
            for (col in 0..COLUMNS - w) {
                val spot = probe.copy(col = col, row = row)
                if (widgets.none { overlaps(it, spot) }) return col to row
            }
        }
        return 0 to rows(widgets)
    }

    /** Adds [widget] in the first spot where it fits. */
    fun add(widgets: List<CustomWidget>, widget: CustomWidget): List<CustomWidget> {
        val sized = clamp(widget)
        val (col, row) = firstFree(widgets, sized.width, sized.height)
        return widgets + sized.copy(col = col, row = row)
    }

    /**
     * Moves or resizes the widget [id] to [col], [row], [width] by [height]. Widgets it now covers
     * slide down until they are clear, top ones first, so nothing ever overlaps.
     */
    fun place(widgets: List<CustomWidget>, id: String, col: Int, row: Int, width: Int, height: Int): List<CustomWidget> {
        val target = widgets.firstOrNull { it.id == id } ?: return widgets
        val moved = clamp(target.copy(col = col, row = row, width = width, height = height))
        val settled = mutableListOf(moved)
        widgets.filter { it.id != id }
            .sortedWith(compareBy<CustomWidget> { it.row }.thenBy { it.col })
            .forEach { other ->
                var o = other
                while (settled.any { overlaps(it, o) }) o = o.copy(row = o.row + 1)
                settled += o
            }
        val byId = settled.associateBy { it.id }
        return widgets.map { byId.getValue(it.id) }
    }

    /** Cells moved for a drag of [px] when one cell is [cellPx] wide. */
    fun cells(px: Float, cellPx: Float): Int = if (cellPx <= 0f) 0 else (px / cellPx).roundToInt()

    fun batteryPercent(level: Int, scale: Int): Int? =
        if (level < 0 || scale <= 0) null else (level * 100f / scale).roundToInt().coerceIn(0, 100)

    /**
     * The rest of today for the agenda: all-day events first, then timed ones not yet over, in
     * order; declined ones are left out.
     */
    fun agenda(instances: List<InfoLogic.EventInstance>, now: Long, endOfDay: Long, limit: Int): List<InfoLogic.EventInstance> {
        val live = instances.filter { !it.declined && it.end > now && it.begin < endOfDay }
        val allDay = live.filter { it.allDay }.sortedBy { it.title }
        val timed = live.filter { !it.allDay }.sortedBy { it.begin }
        return (allDay + timed).take(limit)
    }

    /**
     * The month around [date] as weeks of day numbers, starting on [firstDay]; null pads the days
     * that belong to the months before and after.
     */
    fun monthWeeks(date: LocalDate, firstDay: DayOfWeek): List<List<Int?>> {
        val first = date.withDayOfMonth(1)
        val lead = (first.dayOfWeek.value - firstDay.value + 7) % 7
        val days = List(lead) { null } + (1..date.lengthOfMonth()).map { it }
        return days.chunked(7).map { week -> week + List(7 - week.size) { null } }
    }

    // Storage: one widget per line, fields as key=value separated by ';'. Values escape \ ; and newlines.

    fun encode(widgets: List<CustomWidget>): String = widgets.joinToString("\n") { w ->
        listOf(
            "id" to w.id,
            "kind" to w.kind.name,
            "col" to w.col.toString(),
            "row" to w.row.toString(),
            "w" to w.width.toString(),
            "h" to w.height.toString(),
            "variant" to w.variant.toString(),
            "surface" to w.surface.name,
            "opacity" to w.opacity.toString(),
            "corner" to w.corner.toString(),
            "scale" to w.scale.toString(),
            "align" to w.align.name,
            "tint" to w.tint.name,
            "color" to StyleCodec.hex(w.color),
            "font" to w.font.name,
            "detail" to w.detail.toString(),
            "text" to w.text,
        ).joinToString(";") { (k, v) -> "$k=${escape(v)}" }
    }

    /** Reads [encode]'s text; lines that are not a widget are skipped, bad values fall back to defaults. */
    fun decode(text: String?): List<CustomWidget> {
        if (text.isNullOrBlank()) return emptyList()
        return text.split('\n').mapNotNull { line ->
            val m = splitFields(line)
            val id = m["id"]?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val kind = WidgetKind.entries.firstOrNull { it.name == m["kind"] } ?: return@mapNotNull null
            val d = CustomWidget(id, kind)
            fun int(key: String, default: Int) = m[key]?.toIntOrNull() ?: default
            clamp(
                CustomWidget(
                    id = id,
                    kind = kind,
                    col = int("col", d.col),
                    row = int("row", d.row),
                    width = int("w", d.width),
                    height = int("h", d.height),
                    variant = int("variant", d.variant),
                    surface = WidgetSurface.entries.firstOrNull { it.name == m["surface"] } ?: d.surface,
                    opacity = int("opacity", d.opacity),
                    corner = int("corner", d.corner),
                    scale = int("scale", d.scale),
                    align = Align.entries.firstOrNull { it.name == m["align"] } ?: d.align,
                    tint = WidgetTint.entries.firstOrNull { it.name == m["tint"] } ?: d.tint,
                    color = m["color"]?.let(StyleCodec::parseHex) ?: d.color,
                    font = WidgetFont.entries.firstOrNull { it.name == m["font"] } ?: d.font,
                    detail = m["detail"]?.toBooleanStrictOrNull() ?: d.detail,
                    text = m["text"] ?: d.text,
                ),
            )
        }.distinctBy { it.id }
    }

    private fun escape(value: String): String = buildString {
        value.forEach { c ->
            when (c) {
                '\\' -> append("\\\\")
                ';' -> append("\\s")
                '\n' -> append("\\n")
                else -> append(c)
            }
        }
    }

    /** Splits "a=1;b=x\sy" into fields, undoing [escape]. */
    private fun splitFields(line: String): Map<String, String> {
        val fields = mutableMapOf<String, String>()
        val current = StringBuilder()
        fun flush() {
            val part = current.toString()
            current.clear()
            val eq = part.indexOf('=')
            if (eq > 0) fields[part.substring(0, eq)] = part.substring(eq + 1)
        }
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (c == '\\' && i + 1 < line.length) {
                when (line[i + 1]) {
                    's' -> current.append(';')
                    'n' -> current.append('\n')
                    else -> current.append(line[i + 1])
                }
                i += 2
                continue
            }
            if (c == ';') flush() else current.append(c)
            i++
        }
        flush()
        return fields
    }
}
