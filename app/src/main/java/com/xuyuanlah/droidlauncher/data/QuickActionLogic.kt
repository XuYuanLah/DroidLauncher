package com.xuyuanlah.droidlauncher.data

import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.abs
import kotlin.math.pow

/** Something the search box can do with what was typed, besides opening an app. */
sealed interface QuickAction {
    /** Stable per kind, so a row keeps its place while the text changes under it. */
    val kind: String get() = when (this) {
        is Call -> "call"
        is Calc -> "calc"
        is Timer -> "timer"
        is WebSearch -> "web"
    }

    /** Opens the dialer with [number] filled in; the call itself is placed from the dialer. */
    data class Call(val number: String) : QuickAction

    /** [expression] works out to [result], already formatted for display. */
    data class Calc(val expression: String, val result: String) : QuickAction

    /** Starts a countdown in the clock app. */
    data class Timer(val seconds: Int) : QuickAction

    data class WebSearch(val query: String) : QuickAction
}

/**
 * Reads the search text for quick actions. Pure Kotlin so it runs in JVM unit tests:
 * "555 1234" offers a call, "12*3+4" a result, "timer 5m" or "5 min timer" a timer,
 * and anything typed can go to a web search.
 */
object QuickActionLogic {

    /** Longest timer the clock apps accept through the intent. */
    const val MAX_TIMER_SECONDS = 24 * 60 * 60

    /** The actions for [query], most specific first; empty when nothing is typed. */
    fun parse(query: String, webSearch: Boolean = true): List<QuickAction> {
        val text = query.trim()
        if (text.isEmpty()) return emptyList()
        val out = mutableListOf<QuickAction>()
        timerSeconds(text)?.let { out += QuickAction.Timer(it) }
        val phone = phoneNumber(text)
        if (phone != null) out += QuickAction.Call(phone)
        if (phone == null || !looksDialed(text)) calc(text)?.let { out += it }
        if (webSearch) out += QuickAction.WebSearch(text)
        return out
    }

    /**
     * What the keyboard's Go key runs when no app matches: a call or timer, else the web search.
     * After a sum the result is already on screen, so Go does nothing rather than leave for the web.
     */
    fun onGo(actions: List<QuickAction>): QuickAction? =
        actions.firstOrNull { it is QuickAction.Call || it is QuickAction.Timer }
            ?: actions.firstOrNull { it is QuickAction.WebSearch }?.takeIf { actions.none { a -> a is QuickAction.Calc } }

    // ---- Phone numbers ----

    private val phoneChars = Regex("""^\+?[0-9 ()\-.]+$""")

    /** The number to dial, or null when [text] is not shaped like a phone number. */
    fun phoneNumber(text: String): String? {
        val t = text.trim()
        if (!phoneChars.matches(t)) return null
        val digits = t.count(Char::isDigit)
        if (digits < 3 || digits > 15) return null
        // A plus may only lead, and a decimal number like "3.5" is not a number to call.
        if (t.lastIndexOf('+') > 0) return null
        if (t.contains('.') && digits < 7) return null
        return t.filter { it.isDigit() || it == '+' }
    }

    /**
     * True for text that reads as a phone number even though it would also work out as
     * subtraction, like "555-1234": long digit runs with only dashes, spaces or brackets between.
     */
    private fun looksDialed(text: String): Boolean {
        if (text.any { it in "*/×÷^%" }) return false
        if (text.drop(1).contains('+')) return false
        return text.count(Char::isDigit) >= 7 || text.none { it == '-' || it == '(' }
    }

    // ---- Math ----

    /** The worked-out expression, or null when [text] is not arithmetic with at least one operator. */
    fun calc(text: String): QuickAction.Calc? {
        val t = text.trim().removeSuffix("=").trim()
        if (t.none(Char::isDigit)) return null
        // A plain number (or one negative number) is not worth a result line.
        val body = t.trimStart('-', '+')
        if (body.none { it in "+-*/×÷x^%()" }) return null
        if (t.any { !(it.isDigit() || it.isWhitespace() || it in "+-*/×÷xX^%().,") }) return null
        val value = runCatching { Parser(t).parseAll() }.getOrNull() ?: return null
        if (value.isNaN() || value.isInfinite()) return null
        return QuickAction.Calc(t, format(value))
    }

    /** Up to 10 significant digits, no trailing zeros, plain notation for everyday sizes. */
    fun format(value: Double): String {
        if (value == 0.0) return "0"
        val rounded = BigDecimal(value).round(MathContext(10))
        val mag = abs(value)
        val text = if (mag >= 1e15 || mag < 1e-6) {
            rounded.stripTrailingZeros().toString().replace("E+", "e").replace("E", "e")
        } else {
            rounded.stripTrailingZeros().toPlainString()
        }
        return if (text == "-0") "0" else text
    }

    /**
     * Recursive descent over + - * / % ^ and brackets. "x" and "×" multiply, "÷" divides,
     * "," is a decimal point, a trailing "%" divides by 100, and "^" binds right to left.
     */
    private class Parser(source: String) {
        private val s = source.replace(" ", "").replace(',', '.').lowercase()
        private var i = 0

        fun parseAll(): Double? {
            val v = expr() ?: return null
            return if (i == s.length) v else null
        }

        private fun peek(): Char? = s.getOrNull(i)

        private fun expr(): Double? {
            var v = term() ?: return null
            while (true) {
                v = when (peek()) {
                    '+' -> { i++; v + (term() ?: return null) }
                    '-' -> { i++; v - (term() ?: return null) }
                    else -> return v
                }
            }
        }

        private fun term(): Double? {
            var v = unary() ?: return null
            while (true) {
                v = when (peek()) {
                    '*', '×', 'x' -> { i++; v * (unary() ?: return null) }
                    '/', '÷' -> {
                        i++
                        val d = unary() ?: return null
                        if (d == 0.0) return null
                        v / d
                    }
                    else -> return v
                }
            }
        }

        private fun unary(): Double? = when (peek()) {
            '-' -> { i++; unary()?.let { -it } }
            '+' -> { i++; unary() }
            else -> power()
        }

        private fun power(): Double? {
            val base = postfix() ?: return null
            if (peek() != '^') return base
            i++
            val exp = unary() ?: return null
            return base.pow(exp)
        }

        private fun postfix(): Double? {
            var v = atom() ?: return null
            while (peek() == '%') {
                i++
                v /= 100
            }
            return v
        }

        private fun atom(): Double? {
            if (peek() == '(') {
                i++
                val v = expr() ?: return null
                if (peek() != ')') return null
                i++
                return v
            }
            val start = i
            while (peek()?.let { it.isDigit() || it == '.' } == true) i++
            return s.substring(start, i).toDoubleOrNull()
        }
    }

    // ---- Timers ----

    private val timerPrefix = Regex("""^(?:timer|countdown)\s+(?:for\s+)?(.+)$""", RegexOption.IGNORE_CASE)
    private val timerSuffix = Regex("""^(.+?)\s+timer$""", RegexOption.IGNORE_CASE)
    private val part = Regex(
        """(\d+(?:[.,]\d+)?)\s*(hours|hour|hrs|hr|h|minutes|minute|mins|min|m|seconds|second|secs|sec|s)?""",
        RegexOption.IGNORE_CASE,
    )
    private val clock = Regex("""^(\d{1,2}):(\d{2})(?::(\d{2}))?$""")

    /** Seconds for "timer 5m", "timer 1h 30m", "timer 90s", "timer 1:30", "5 min timer"; a bare number is minutes. */
    fun timerSeconds(text: String): Int? {
        val t = text.trim()
        val spec = (timerPrefix.matchEntire(t) ?: timerSuffix.matchEntire(t))?.groupValues?.get(1)?.trim() ?: return null
        val seconds = clock.matchEntire(spec)?.let { m ->
            val (a, b, c) = m.destructured
            if (c.isEmpty()) a.toLong() * 60 + b.toLong() else a.toLong() * 3600 + b.toLong() * 60 + c.toLong()
        } ?: durationSeconds(spec) ?: return null
        return seconds.takeIf { it in 1..MAX_TIMER_SECONDS }?.toInt()
    }

    private fun durationSeconds(spec: String): Long? {
        var rest = spec.replace(Regex("""\s+(and\s+)?"""), " ").trim()
        var total = 0.0
        var parts = 0
        while (rest.isNotEmpty()) {
            val m = part.find(rest) ?: return null
            if (m.range.first != 0) return null
            val amount = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
            val unit = m.groupValues[2].lowercase()
            total += amount * when {
                unit.startsWith("h") -> 3600
                unit.startsWith("s") -> 1
                else -> 60 // "m", "min", or no unit
            }
            parts++
            rest = rest.substring(m.range.last + 1).trim()
        }
        return if (parts > 0) Math.round(total) else null
    }

    /** "1 h 30 min", "5 min", "45 s": how a timer reads on its row. */
    fun formatDuration(seconds: Int): String {
        val h = seconds / 3600
        val m = seconds % 3600 / 60
        val s = seconds % 60
        return listOfNotNull(
            "$h h".takeIf { h > 0 },
            "$m min".takeIf { m > 0 },
            "$s s".takeIf { s > 0 },
        ).joinToString(" ")
    }
}
