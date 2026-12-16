package com.xuyuanlah.droidlauncher.data

/** A theme that ships with the app. It uses only bundled and system fonts and no picture, so it works offline. */
data class BuiltInTheme(val id: String, val name: String, val blurb: String, val style: Style) {
    /** What [HomeSettings.activeTheme] holds while this theme is applied. */
    val activeId: String get() = BuiltInThemes.PREFIX + id
}

/**
 * The gallery's built-in themes.
 *
 * TO ADD ONE: append a [BuiltInTheme] to [ALL]. Give it a unique lowercase id, fonts from [FontIds]
 * (system:* or bundled:*), and a dateFormat from [Style.DATE_FORMATS]. Only visual fields matter:
 * [ThemeLogic.apply] ignores the rest. The gallery lists every entry, in this order.
 */
object BuiltInThemes {

    const val PREFIX = "builtin:"

    private fun text(font: String, size: Int, weight: Int) = TextSpec(font, size, weight)

    private const val MANROPE = "bundled:manrope"
    private const val OUTFIT = "bundled:outfit"
    private const val GROTESK = "bundled:space_grotesk"
    private const val QUICKSAND = "bundled:quicksand"
    private const val LORA = "bundled:lora"
    private const val PLAYFAIR = "bundled:playfair_display"
    private const val DM_SERIF = "bundled:dm_serif_display"
    private const val BEBAS = "bundled:bebas_neue"
    private const val MONO = "bundled:jetbrains_mono"

    val ALL: List<BuiltInTheme> = listOf(
        BuiltInTheme(
            "ink", "Ink", "Near-black, thin type, no icons. Nothing but words.",
            Style(
                clockText = text(MANROPE, 84, 200), infoText = text(MANROPE, 15, 400),
                labelText = text(MANROPE, 17, 400), lyricsText = text(MANROPE, 16, 600),
                themeMode = ThemeMode.Dark, textColor = 0xFFEDEDEDL, accentColor = 0xFF9AA4B2L,
                background = BackgroundKind.Solid, backgroundColor = 0xFF0B0C0EL,
                dateFormat = "EEEE, d MMMM", iconStyle = IconStyle.None,
            ),
        ),
        BuiltInTheme(
            "paper", "Paper", "Warm off-white with a book serif and quiet round icons.",
            Style(
                clockText = text(LORA, 76, 500), infoText = text(LORA, 16, 400),
                labelText = text(LORA, 17, 400), lyricsText = text(LORA, 16, 600),
                themeMode = ThemeMode.Light, textColor = 0xFF23201BL, accentColor = 0xFFA0522DL,
                background = BackgroundKind.Solid, backgroundColor = 0xFFF3EFE6L,
                dateFormat = "EEEE, d MMMM", iconStyle = IconStyle.Themed, iconShape = IconShape.Circle, iconSize = 28,
            ),
        ),
        BuiltInTheme(
            "dusk", "Dusk", "A violet-to-plum evening sky with soft geometric type.",
            Style(
                clockText = text(OUTFIT, 88, 200), infoText = text(OUTFIT, 16, 400),
                labelText = text(OUTFIT, 17, 400), lyricsText = text(OUTFIT, 16, 600),
                themeMode = ThemeMode.Dark, textColor = 0xFFFFF4ECL, accentColor = 0xFFFFB48AL,
                background = BackgroundKind.Gradient, backgroundColor = 0xFF1B1530L, backgroundColor2 = 0xFF6B3A5BL,
                iconStyle = IconStyle.System, iconShape = IconShape.Rounded,
            ),
        ),
        BuiltInTheme(
            "forest", "Forest", "Deep greens, rounded letters and leaf-tinted icons.",
            Style(
                clockText = text(QUICKSAND, 78, 500), infoText = text(QUICKSAND, 16, 500),
                labelText = text(QUICKSAND, 17, 500), lyricsText = text(QUICKSAND, 16, 700),
                themeMode = ThemeMode.Dark, textColor = 0xFFE8F0E6L, accentColor = 0xFFA8D5A2L,
                background = BackgroundKind.Gradient, backgroundColor = 0xFF0E1F18L, backgroundColor2 = 0xFF2F5240L,
                iconStyle = IconStyle.Themed, iconShape = IconShape.Circle,
            ),
        ),
        BuiltInTheme(
            "tide", "Tide", "Night-sea blues with a crisp grotesk and circle icons.",
            Style(
                clockText = text(GROTESK, 92, 300), infoText = text(GROTESK, 15, 400),
                labelText = text(GROTESK, 17, 400), lyricsText = text(GROTESK, 16, 600),
                themeMode = ThemeMode.Dark, textColor = 0xFFEAF6FFL, accentColor = 0xFF7FD3E8L,
                background = BackgroundKind.Gradient, backgroundColor = 0xFF0A1A33L, backgroundColor2 = 0xFF1D5C73L,
                iconStyle = IconStyle.System, iconShape = IconShape.Circle,
            ),
        ),
        BuiltInTheme(
            "poster", "Poster", "A towering stacked clock on cream, with a red accent.",
            Style(
                clockText = text(BEBAS, 128, 400), infoText = text(GROTESK, 15, 500),
                labelText = text(GROTESK, 17, 500), lyricsText = text(GROTESK, 16, 700),
                themeMode = ThemeMode.Light, textColor = 0xFF111111L, accentColor = 0xFFE4572EL,
                background = BackgroundKind.Solid, backgroundColor = 0xFFEDE6D8L,
                clockStyle = ClockStyle.Stacked, iconStyle = IconStyle.None,
            ),
        ),
        BuiltInTheme(
            "editorial", "Editorial", "Magazine serifs in ivory on espresso.",
            Style(
                clockText = text(PLAYFAIR, 80, 500), infoText = text(LORA, 16, 400),
                labelText = text(LORA, 17, 400), lyricsText = text(LORA, 16, 600),
                themeMode = ThemeMode.Dark, textColor = 0xFFF1E6D2L, accentColor = 0xFFC9A46AL,
                background = BackgroundKind.Solid, backgroundColor = 0xFF14110EL,
                dateFormat = "EEEE, d MMMM", iconStyle = IconStyle.None,
            ),
        ),
        BuiltInTheme(
            "blush", "Blush", "Pale pink gradient, a display serif and soft tinted icons.",
            Style(
                clockText = text(DM_SERIF, 84, 400), infoText = text(OUTFIT, 15, 400),
                labelText = text(OUTFIT, 17, 400), lyricsText = text(OUTFIT, 16, 600),
                themeMode = ThemeMode.Light, textColor = 0xFF3A2430L, accentColor = 0xFFC2185BL,
                background = BackgroundKind.Gradient, backgroundColor = 0xFFFBE9E7L, backgroundColor2 = 0xFFF3CCD8L,
                iconStyle = IconStyle.Themed, iconShape = IconShape.Rounded,
            ),
        ),
        BuiltInTheme(
            "terminal", "Terminal", "Green-on-black monospace with seconds ticking.",
            Style(
                clockText = text(MONO, 56, 400), infoText = text(MONO, 14, 400),
                labelText = text(MONO, 15, 400), lyricsText = text(MONO, 15, 600),
                themeMode = ThemeMode.Dark, textColor = 0xFFC8F7C5L, accentColor = 0xFF39FF88L,
                background = BackgroundKind.Solid, backgroundColor = 0xFF050805L,
                clockSeconds = true, dateFormat = "yyyy-MM-dd", iconStyle = IconStyle.None,
            ),
        ),
        BuiltInTheme(
            "glass", "Glass", "Your own wallpaper, lightly dimmed, with colors picked from it.",
            Style(
                clockText = text(MANROPE, 80, 300), infoText = text(MANROPE, 16, 500),
                labelText = text(MANROPE, 17, 500), lyricsText = text(MANROPE, 16, 700),
                themeMode = ThemeMode.Auto, wallpaperColors = true,
                background = BackgroundKind.Wallpaper, dim = 30,
                iconStyle = IconStyle.Themed, iconShape = IconShape.Circle,
            ),
        ),
    )

    fun byActiveId(activeId: String?): BuiltInTheme? = ALL.firstOrNull { it.activeId == activeId }
}
