package com.xuyuanlah.droidlauncher.data

/**
 * Clock presets offered in the theme editor's clock step.
 *
 * TO ADD A PRESET: append a [ClockPreset] to [ClockPresets.ALL] below. Fonts are ids from [FontIds]
 * (system:sans, system:serif, system:mono, or bundled:<file name in assets/fonts without .ttf>).
 * Size is in sp, weight 100 to 900, and dateFormat must be one of [Style.DATE_FORMATS]. Nothing
 * else needs to change: the editor lists every entry here, in this order.
 */
data class ClockPreset(
    val name: String,
    val font: String,
    val size: Int,
    val weight: Int,
    val style: ClockStyle,
    val seconds: Boolean = false,
    val dateFormat: String = Style.DATE_FORMATS.first(),
)

object ClockPresets {
    val ALL = listOf(
        ClockPreset("Classic", FontIds.SANS, 72, 300, ClockStyle.Line),
        ClockPreset("Thin", "bundled:manrope", 84, 200, ClockStyle.Line),
        ClockPreset("Bold stack", "bundled:bebas_neue", 120, 400, ClockStyle.Stacked),
        ClockPreset("Editorial", "bundled:playfair_display", 80, 500, ClockStyle.Line, dateFormat = "EEEE, d MMMM"),
        ClockPreset("Rounded", "bundled:quicksand", 76, 500, ClockStyle.Line),
        ClockPreset("Terminal", "bundled:jetbrains_mono", 56, 400, ClockStyle.Line, seconds = true, dateFormat = "yyyy-MM-dd"),
        ClockPreset("Grotesk stack", "bundled:space_grotesk", 96, 600, ClockStyle.Stacked),
    )

    /** The style with [preset]'s clock applied; other fields are untouched. */
    fun apply(style: Style, preset: ClockPreset): Style = style.copy(
        clockText = TextSpec(preset.font, preset.size, preset.weight),
        clockStyle = preset.style,
        clockSeconds = preset.seconds,
        dateFormat = preset.dateFormat,
    )

    /** The preset the style currently matches, if any. */
    fun matching(style: Style): ClockPreset? = ALL.firstOrNull { apply(style, it) == style }
}
