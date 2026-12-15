package com.xuyuanlah.droidlauncher

import com.xuyuanlah.droidlauncher.data.QuickAction
import com.xuyuanlah.droidlauncher.data.QuickActionLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickActionLogicTest {

    private fun result(text: String) = QuickActionLogic.calc(text)?.result

    @Test
    fun calc_basicArithmetic() {
        assertEquals("16", result("12+4"))
        assertEquals("14", result("2+3*4"))
        assertEquals("20", result("(2+3)*4"))
        assertEquals("2.5", result("5/2"))
        assertEquals("1024", result("2^10"))
        assertEquals("512", result("2^3^2"))
        assertEquals("-6", result("-2*3"))
        assertEquals("15", result("150 x 10%"))
        assertEquals("12", result("3 × 4"))
        assertEquals("3", result("9 ÷ 3"))
        assertEquals("3.5", result("1,5+2"))
        assertEquals("0.3333333333", result("1/3"))
        assertEquals("0.3", result("0.1+0.2"))
        assertEquals("7", result("3+4="))
    }

    @Test
    fun calc_rejectsNonMath() {
        assertNull(result("42"))
        assertNull(result("-42"))
        assertNull(result("maps"))
        assertNull(result("1/0"))
        assertNull(result("2+"))
        assertNull(result("(2+3"))
        assertNull(result("2 apples + 3"))
    }

    @Test
    fun phone_numbers() {
        assertEquals("5551234", QuickActionLogic.phoneNumber("555-1234"))
        assertEquals("+6591234567", QuickActionLogic.phoneNumber("+65 9123 4567"))
        assertEquals("5551234567", QuickActionLogic.phoneNumber("(555) 123-4567"))
        assertEquals("911", QuickActionLogic.phoneNumber("911"))
        assertNull(QuickActionLogic.phoneNumber("12"))
        assertNull(QuickActionLogic.phoneNumber("2+2"))
        assertNull(QuickActionLogic.phoneNumber("3.14"))
        assertNull(QuickActionLogic.phoneNumber("call mom"))
    }

    @Test
    fun timers() {
        assertEquals(300, QuickActionLogic.timerSeconds("timer 5m"))
        assertEquals(300, QuickActionLogic.timerSeconds("timer 5"))
        assertEquals(300, QuickActionLogic.timerSeconds("Timer 5 min"))
        assertEquals(300, QuickActionLogic.timerSeconds("5 min timer"))
        assertEquals(5400, QuickActionLogic.timerSeconds("timer 1h30m"))
        assertEquals(5400, QuickActionLogic.timerSeconds("timer for 1 hour and 30 minutes"))
        assertEquals(5400, QuickActionLogic.timerSeconds("timer 1.5h"))
        assertEquals(90, QuickActionLogic.timerSeconds("timer 90s"))
        assertEquals(90, QuickActionLogic.timerSeconds("timer 1:30"))
        assertEquals(3723, QuickActionLogic.timerSeconds("timer 1:02:03"))
        assertNull(QuickActionLogic.timerSeconds("timer"))
        assertNull(QuickActionLogic.timerSeconds("timer app"))
        assertNull(QuickActionLogic.timerSeconds("timer 0"))
        assertNull(QuickActionLogic.timerSeconds("timer 25h"))
        assertNull(QuickActionLogic.timerSeconds("5m"))
    }

    @Test
    fun formatDuration_readsNaturally() {
        assertEquals("5 min", QuickActionLogic.formatDuration(300))
        assertEquals("1 h 30 min", QuickActionLogic.formatDuration(5400))
        assertEquals("1 min 30 s", QuickActionLogic.formatDuration(90))
    }

    @Test
    fun parse_ordersAndCombines() {
        assertEquals(emptyList<QuickAction>(), QuickActionLogic.parse("  "))
        assertEquals(listOf(QuickAction.WebSearch("maps")), QuickActionLogic.parse("maps"))
        assertEquals(
            listOf(QuickAction.Calc("12*3", "36"), QuickAction.WebSearch("12*3")),
            QuickActionLogic.parse("12*3"),
        )
        // Shaped like a phone number: no subtraction result.
        assertEquals(
            listOf(QuickAction.Call("5551234"), QuickAction.WebSearch("555-1234")),
            QuickActionLogic.parse("555-1234"),
        )
        // Short and with a dash: could be either, so both are offered.
        val both = QuickActionLogic.parse("10-5")
        assertTrue(both.contains(QuickAction.Call("105")))
        assertTrue(both.contains(QuickAction.Calc("10-5", "5")))
        assertEquals(QuickAction.Timer(300), QuickActionLogic.parse("timer 5m").first())
        assertEquals(listOf(QuickAction.Calc("2+2", "4")), QuickActionLogic.parse("2+2", webSearch = false))
    }

    @Test
    fun onGo_prefersCallAndTimer_skipsWebAfterSum() {
        assertEquals(QuickAction.Call("5551234"), QuickActionLogic.onGo(QuickActionLogic.parse("555-1234")))
        assertEquals(QuickAction.Timer(300), QuickActionLogic.onGo(QuickActionLogic.parse("timer 5m")))
        assertEquals(QuickAction.WebSearch("maps"), QuickActionLogic.onGo(QuickActionLogic.parse("maps")))
        assertNull(QuickActionLogic.onGo(QuickActionLogic.parse("12*3")))
    }
}
