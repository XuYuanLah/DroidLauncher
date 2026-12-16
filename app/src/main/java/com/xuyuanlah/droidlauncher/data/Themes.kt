package com.xuyuanlah.droidlauncher.data

/** A saved look. [style] holds a whole [Style]; only its visual fields are applied (see [ThemeLogic.apply]). */
data class SavedTheme(val id: String, val name: String, val style: Style)

/** Pure theme rules and storage, kept free of Android types for JVM unit tests. */
object ThemeLogic {

    /**
     * [current] with every visual field taken from [theme]: wallpaper, icons, clock, fonts, colors,
     * status bar and dim. Layout, favorites, rail behaviour and gestures stay the user's own.
     */
    fun apply(current: Style, theme: Style): Style = current.copy(
        clockText = theme.clockText,
        infoText = theme.infoText,
        labelText = theme.labelText,
        lyricsText = theme.lyricsText,
        themeMode = theme.themeMode,
        textColor = theme.textColor,
        accentColor = theme.accentColor,
        wallpaperColors = theme.wallpaperColors,
        background = theme.background,
        backgroundColor = theme.backgroundColor,
        backgroundColor2 = theme.backgroundColor2,
        imageBlur = theme.imageBlur,
        dim = theme.dim,
        glossyDim = theme.glossyDim,
        clockSeconds = theme.clockSeconds,
        clockStyle = theme.clockStyle,
        dateFormat = theme.dateFormat,
        iconStyle = theme.iconStyle,
        iconPack = theme.iconPack,
        iconSize = theme.iconSize,
        iconShape = theme.iconShape,
        hideStatusBar = theme.hideStatusBar,
    )

    /** One theme per line: "id<TAB>name<TAB>style", the style escaped onto one line. */
    fun encode(themes: List<SavedTheme>): String = themes.joinToString("\n") { t ->
        "${t.id}\t${BackupCodec.escape(clean(t.name))}\t${BackupCodec.escape(StyleCodec.encode(t.style))}"
    }

    fun decode(text: String?): List<SavedTheme> = text.orEmpty().lineSequence().mapNotNull { line ->
        val parts = line.split('\t')
        if (parts.size != 3 || parts[0].isEmpty()) return@mapNotNull null
        SavedTheme(parts[0], BackupCodec.unescape(parts[1]), StyleCodec.decode(BackupCodec.unescape(parts[2])))
    }.toList()

    fun clean(name: String): String = name.replace(Regex("[\\t\\r\\n]+"), " ").trim().ifEmpty { "My theme" }.take(40)

    /** Adds [theme], or replaces the one with the same id. */
    fun upsert(themes: List<SavedTheme>, theme: SavedTheme): List<SavedTheme> =
        if (themes.any { it.id == theme.id }) themes.map { if (it.id == theme.id) theme else it } else themes + theme

    /** [name], or "[name] 2", "[name] 3"... when a saved theme already has that name. */
    fun uniqueName(themes: List<SavedTheme>, name: String): String {
        val base = clean(name)
        val taken = themes.map { it.name.lowercase() }.toSet()
        if (base.lowercase() !in taken) return base
        var n = 2
        while (true) {
            val candidate = "${base.take(36)} $n"
            if (candidate.lowercase() !in taken) return candidate
            n++
        }
    }

    fun newId(themes: List<SavedTheme>, seed: Long): String {
        var n = seed
        while (themes.any { it.id == "t$n" }) n++
        return "t$n"
    }
}
