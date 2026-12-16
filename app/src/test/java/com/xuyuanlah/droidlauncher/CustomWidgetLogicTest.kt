package com.xuyuanlah.droidlauncher

import com.xuyuanlah.droidlauncher.data.Align
import com.xuyuanlah.droidlauncher.data.CustomWidget
import com.xuyuanlah.droidlauncher.data.CustomWidgetLogic
import com.xuyuanlah.droidlauncher.data.InfoLogic
import com.xuyuanlah.droidlauncher.data.WidgetFont
import com.xuyuanlah.droidlauncher.data.WidgetKind
import com.xuyuanlah.droidlauncher.data.WidgetSurface
import com.xuyuanlah.droidlauncher.data.WidgetTint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class CustomWidgetLogicTest {

    private fun w(id: String, col: Int, row: Int, width: Int, height: Int) =
        CustomWidget(id, WidgetKind.Note, col = col, row = row, width = width, height = height)

    @Test
    fun roundTrip_keepsEveryField() {
        val widgets = listOf(
            CustomWidget(
                id = "a",
                kind = WidgetKind.Battery,
                col = 2,
                row = 3,
                width = 2,
                height = 1,
                variant = 1,
                surface = WidgetSurface.Outline,
                opacity = 30,
                corner = 8,
                scale = 140,
                align = Align.End,
                tint = WidgetTint.Custom,
                color = 0xFF112233,
                font = WidgetFont.Label,
                detail = false,
            ),
            CustomWidget("b", WidgetKind.Note, text = "semi;colon\nnew line \\s back=slash"),
            CustomWidget("c", WidgetKind.Clock),
        )
        assertEquals(widgets, CustomWidgetLogic.decode(CustomWidgetLogic.encode(widgets)))
        assertEquals(emptyList<CustomWidget>(), CustomWidgetLogic.decode(""))
        assertEquals(emptyList<CustomWidget>(), CustomWidgetLogic.decode(null))
    }

    @Test
    fun decode_skipsBadLinesAndClampsValues() {
        val decoded = CustomWidgetLogic.decode("garbage\nid=x;kind=Nope\nid=y;kind=Clock;w=9;h=0;col=3;variant=7;scale=999")
        assertEquals(1, decoded.size)
        val y = decoded.single()
        assertEquals(4, y.width)
        assertEquals(1, y.height)
        assertEquals(0, y.col)
        assertEquals(2, y.variant)
        assertEquals(150, y.scale)
        assertEquals(WidgetFont.Clock, y.font)
    }

    @Test
    fun add_findsFirstFreeSpot() {
        val one = CustomWidgetLogic.add(emptyList(), w("a", 0, 0, 2, 2))
        assertEquals(0 to 0, one[0].col to one[0].row)
        val two = CustomWidgetLogic.add(one, w("b", 0, 0, 2, 2))
        assertEquals(2 to 0, two[1].col to two[1].row)
        val three = CustomWidgetLogic.add(two, w("c", 0, 0, 4, 1))
        assertEquals(0 to 2, three[2].col to three[2].row)
        assertEquals(3, CustomWidgetLogic.rows(three))
    }

    @Test
    fun place_pushesCoveredWidgetsDown() {
        val start = listOf(w("a", 0, 0, 2, 2), w("b", 2, 0, 2, 2), w("c", 0, 2, 4, 1))
        // Widen a over b: b slides below a, c below b.
        val placed = CustomWidgetLogic.place(start, "a", 0, 0, 4, 2)
        val byId = placed.associateBy { it.id }
        assertEquals(listOf("a", "b", "c"), placed.map { it.id })
        assertEquals(0, byId.getValue("a").row)
        assertEquals(2, byId.getValue("b").row)
        assertEquals(4, byId.getValue("c").row)
        for (x in placed) for (y in placed) if (x.id != y.id) assertFalse(CustomWidgetLogic.overlaps(x, y))
    }

    @Test
    fun place_clampsToGrid() {
        val placed = CustomWidgetLogic.place(listOf(w("a", 0, 0, 1, 1)), "a", 7, -3, 3, 20).single()
        assertEquals(1, placed.col)
        assertEquals(0, placed.row)
        assertEquals(CustomWidgetLogic.MAX_HEIGHT, placed.height)
        assertEquals(listOf(w("a", 0, 0, 1, 1)), CustomWidgetLogic.place(listOf(w("a", 0, 0, 1, 1)), "missing", 1, 1, 1, 1))
    }

    @Test
    fun overlaps_edgesTouchingDoNotCount() {
        assertFalse(CustomWidgetLogic.overlaps(w("a", 0, 0, 2, 2), w("b", 2, 0, 2, 2)))
        assertFalse(CustomWidgetLogic.overlaps(w("a", 0, 0, 2, 2), w("b", 0, 2, 2, 2)))
        assertTrue(CustomWidgetLogic.overlaps(w("a", 0, 0, 2, 2), w("b", 1, 1, 2, 2)))
    }

    @Test
    fun cells_roundsToNearest() {
        assertEquals(1, CustomWidgetLogic.cells(60f, 100f))
        assertEquals(0, CustomWidgetLogic.cells(40f, 100f))
        assertEquals(-2, CustomWidgetLogic.cells(-170f, 100f))
        assertEquals(0, CustomWidgetLogic.cells(50f, 0f))
    }

    @Test
    fun batteryPercent_scalesAndRejectsUnknown() {
        assertEquals(50, CustomWidgetLogic.batteryPercent(50, 100))
        assertEquals(75, CustomWidgetLogic.batteryPercent(150, 200))
        assertNull(CustomWidgetLogic.batteryPercent(-1, 100))
        assertNull(CustomWidgetLogic.batteryPercent(5, 0))
    }

    @Test
    fun agenda_allDayFirstThenUpcoming() {
        fun e(id: Long, begin: Long, end: Long, allDay: Boolean = false, declined: Boolean = false) =
            InfoLogic.EventInstance(id, "e$id", begin, end, allDay, declined)
        val events = listOf(
            e(1, 500, 600),
            e(2, 50, 90), // over
            e(3, 0, 2000, allDay = true),
            e(4, 200, 300),
            e(5, 250, 400, declined = true),
            e(6, 5000, 6000), // tomorrow
        )
        assertEquals(listOf(3L, 4L, 1L), CustomWidgetLogic.agenda(events, now = 100, endOfDay = 1000, limit = 5).map { it.id })
        assertEquals(listOf(3L), CustomWidgetLogic.agenda(events, now = 100, endOfDay = 1000, limit = 1).map { it.id })
    }

    @Test
    fun monthWeeks_padsToWholeWeeks() {
        // December 2026 starts on a Tuesday.
        val weeks = CustomWidgetLogic.monthWeeks(LocalDate.of(2026, 12, 15), DayOfWeek.MONDAY)
        assertEquals(listOf(null, 1, 2, 3, 4, 5, 6), weeks.first())
        assertTrue(weeks.all { it.size == 7 })
        assertEquals(31, weeks.flatten().filterNotNull().size)
        assertEquals(listOf(null, null, 1, 2, 3, 4, 5), CustomWidgetLogic.monthWeeks(LocalDate.of(2026, 12, 1), DayOfWeek.SUNDAY).first())
    }
}
