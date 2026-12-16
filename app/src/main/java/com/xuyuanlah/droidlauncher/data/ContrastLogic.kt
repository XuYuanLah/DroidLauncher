package com.xuyuanlah.droidlauncher.data

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Color contrast as WCAG 2.x measures it, on 0xAARRGGBB colors. Pure Kotlin so the unit tests can
 * check the built-in colors without a device.
 */
object ContrastLogic {
    /** WCAG AA for body text. */
    const val AA_TEXT = 4.5

    /** WCAG AA for large text (24 sp, or 19 sp bold) and for icons and other non-text marks. */
    const val AA_LARGE = 3.0

    /** The alpha the home screen's secondary text (date, weather, hints) is drawn with, as in Look.dimText. */
    const val DIM_ALPHA = 0.72f

    /** Auto text color on a light theme, as in Look. Dark themes use white. */
    const val LIGHT_THEME_TEXT = 0xFF15181BL

    /** The settings screen's surface, dark and light, as in DroidLauncherTheme. */
    const val DARK_SURFACE = 0xFF1B1F23L
    const val LIGHT_SURFACE = 0xFFF6F7F8L

    /** Default accents, as in Look. */
    const val DARK_ACCENT = 0xFFB8C7D9L
    const val LIGHT_ACCENT = 0xFF2F5B85L

    /** Relative luminance of the color's RGB, 0 (black) to 1 (white). Alpha is ignored. */
    fun luminance(argb: Long): Double {
        fun channel(shift: Int): Double {
            val c = ((argb shr shift) and 0xFF) / 255.0
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    /** [fg] drawn over an opaque [bg]: what the eye sees when [fg] is translucent. */
    fun over(fg: Long, bg: Long): Long {
        val a = ((fg shr 24) and 0xFF) / 255.0
        fun mix(shift: Int): Long {
            val f = (fg shr shift) and 0xFF
            val b = (bg shr shift) and 0xFF
            return (f * a + b * (1 - a)).roundToInt().toLong().coerceIn(0, 255)
        }
        return (0xFFL shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }

    /** The color with its alpha multiplied by [alpha]. */
    fun withAlpha(argb: Long, alpha: Float): Long {
        val a = (((argb shr 24) and 0xFF) * alpha).roundToInt().toLong().coerceIn(0, 255)
        return (a shl 24) or (argb and 0xFFFFFF)
    }

    /** Contrast ratio of [fg] (blended over [bg] when translucent) against [bg], from 1 to 21. */
    fun ratio(fg: Long, bg: Long): Double {
        val l1 = luminance(over(fg, bg))
        val l2 = luminance(bg)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    /**
     * The weakest contrast of the home screen's text over a background made of [backgrounds] (one
     * color, or a gradient's ends): the full-strength label and the dimmed secondary text both count.
     */
    fun worstHomeText(text: Long, backgrounds: List<Long>): Double =
        backgrounds.minOf { bg -> min(ratio(text, bg), ratio(withAlpha(text, DIM_ALPHA), bg)) }

    /** "4.6:1", rounded down so a ratio just under a threshold never reads as passing. */
    fun format(ratio: Double): String {
        val tenths = kotlin.math.floor(ratio * 10) / 10
        return if (tenths % 1.0 == 0.0) "${tenths.toInt()}:1" else "$tenths:1"
    }

    /** A short verdict for settings: whether text this contrasty is easy to read. */
    fun verdict(ratio: Double): String = when {
        ratio >= 7.0 -> "very easy to read"
        ratio >= AA_TEXT -> "easy to read"
        ratio >= AA_LARGE -> "fine for big text only, hard for small text"
        else -> "hard to read"
    }
}
