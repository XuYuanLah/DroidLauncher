package com.xuyuanlah.droidlauncher.data

/*
 * The look and layout of the launcher: every option from the scope doc's customization table.
 * Kept free of Android and Compose types so the defaults and the stored form run in JVM unit tests.
 */

enum class ThemeMode(val label: String) { Auto("Follow system"), Dark("Dark"), Light("Light") }

enum class BackgroundKind(val label: String) {
    Wallpaper("System wallpaper"),
    Image("Picked image"),
    Solid("Solid color"),
    Gradient("Gradient"),
}

enum class Align(val label: String) { Start("Left"), Center("Center"), End("Right") }

enum class ClockStyle(val label: String) { Line("Single line"), Stacked("Stacked") }

enum class RailSide(val label: String) { Right("Right"), Left("Left") }

enum class IconStyle(val label: String) {
    System("System icons"),
    Themed("Monochrome (themed)"),
    Pack("Icon pack"),
    None("No icons"),
}

enum class AppSort(val label: String) { Alphabetical("A to Z"), MostUsed("Most used first") }

enum class IconShape(val label: String) {
    Original("As the app made it"),
    Circle("Circle"),
    Rounded("Rounded square"),
    Square("Square"),
}

/**
 * What a home screen gesture does. Stored as a short string: "none", "search", "apps",
 * "notifications", "lock", "settings", "camera", or "app:<app key>".
 */
object GestureActions {
    const val NONE = "none"
    const val SEARCH = "search"
    const val ALL_APPS = "apps"
    const val NOTIFICATIONS = "notifications"
    const val LOCK = "lock"
    const val SETTINGS = "settings"
    const val CAMERA = "camera"
    const val APP_PREFIX = "app:"

    val BUILT_IN = linkedMapOf(
        NONE to "Nothing",
        CAMERA to "Open the camera",
        SEARCH to "Search apps",
        ALL_APPS to "Open the A-Z list",
        NOTIFICATIONS to "Open notifications",
        LOCK to "Lock the screen",
        SETTINGS to "Open launcher settings",
    )

    fun app(key: String) = APP_PREFIX + key

    fun appKey(action: String): String? = action.takeIf { it.startsWith(APP_PREFIX) }?.removePrefix(APP_PREFIX)

    fun isValid(action: String) = action in BUILT_IN || (appKey(action)?.isNotEmpty() == true)
}

enum class Gesture(val label: String) {
    SwipeUp("Swipe up"),
    SwipeDown("Swipe down"),
    SwipeLeft("Swipe left"),
    SwipeRight("Swipe right"),
    DoubleTap("Double tap"),
}

/** The home screen parts that can be reordered. Weather shares the date's line; favorites stay last. */
val ORDERABLE_ELEMENTS =
    listOf(HomeElement.Clock, HomeElement.Date, HomeElement.NextEvent, HomeElement.Notification, HomeElement.Music, HomeElement.Widgets)

/** Font id, size in sp and weight (100 to 900) for one kind of text. */
data class TextSpec(val font: String, val size: Int, val weight: Int)

data class Style(
    val clockText: TextSpec = TextSpec(FontIds.SANS, 72, 300),
    val infoText: TextSpec = TextSpec(FontIds.SANS, 16, 400),
    val labelText: TextSpec = TextSpec(FontIds.SANS, 16, 400),
    /** Song lyrics on the music card and in the full lyrics view. */
    val lyricsText: TextSpec = TextSpec(FontIds.SANS, 16, 600),

    val themeMode: ThemeMode = ThemeMode.Auto,
    /** ARGB; null picks white on dark and near-black on light. */
    val textColor: Long? = null,
    /** ARGB; null uses the default accent, or the wallpaper's when [wallpaperColors] is on. */
    val accentColor: Long? = null,
    val wallpaperColors: Boolean = false,

    val background: BackgroundKind = BackgroundKind.Wallpaper,
    val backgroundColor: Long = 0xFF101418,
    val backgroundColor2: Long = 0xFF34404C,
    /** Blur radius in dp for a picked image, 0 to 25. */
    val imageBlur: Int = 0,
    /** Dim over the wallpaper or picked image, in percent. */
    val dim: Int = 25,
    /** Draws the dim as glass (a sheen at the top, deeper at the bottom) instead of a flat veil. See [GlossLogic]. */
    val glossyDim: Boolean = true,

    val align: Align = Align.Start,
    /** Where the content starts, in percent of the screen height from the top. */
    val verticalPosition: Int = 6,
    /** Space between home rows, in dp. */
    val spacing: Int = 6,
    val order: List<HomeElement> = ORDERABLE_ELEMENTS,

    val clockSeconds: Boolean = false,
    val clockStyle: ClockStyle = ClockStyle.Line,
    val dateFormat: String = DATE_FORMATS.first(),

    val favoriteSlots: Int = AppListLogic.MAX_FAVORITES,
    val favoriteLabels: Boolean = true,
    val favoriteIcons: Boolean = true,
    val appSort: AppSort = AppSort.Alphabetical,
    /** Search also offers a call, a sum's result, a timer and a web search for what is typed. */
    val quickActions: Boolean = true,

    val railSide: RailSide = RailSide.Right,
    val railLetterSize: Int = 11,
    val railHaptics: Boolean = true,
    /** A quiet click per letter, played even when system touch sounds are off. */
    val railSound: Boolean = false,
    /** Off shows the letters only while the rail is touched or the A-Z list is open. */
    val railAlwaysVisible: Boolean = true,
    /** Letters near the finger swell and bow out toward the screen while the rail is touched. */
    val railWave: Boolean = true,

    val iconStyle: IconStyle = IconStyle.System,
    /** Package of the chosen icon pack when [iconStyle] is [IconStyle.Pack]. */
    val iconPack: String? = null,
    /** App key opened by tapping the weather; null picks an installed weather app by name. */
    val weatherApp: String? = null,
    /** Music player: blurred cover art behind it, a progress bar, and synced lyrics (fetched online). */
    val musicArt: Boolean = true,
    val musicProgress: Boolean = true,
    val musicLyrics: Boolean = false,
    val iconSize: Int = 32,
    val iconShape: IconShape = IconShape.Original,

    val gestures: Map<Gesture, String> = DEFAULT_GESTURES,

    /** Hides the status bar on the home screen; a swipe from the top edge shows it for a moment. */
    val hideStatusBar: Boolean = false,
) {
    companion object {
        val DEFAULT_GESTURES = mapOf(
            Gesture.SwipeUp to GestureActions.SEARCH,
            Gesture.SwipeDown to GestureActions.NOTIFICATIONS,
            Gesture.SwipeLeft to GestureActions.CAMERA,
            Gesture.SwipeRight to GestureActions.NONE,
            Gesture.DoubleTap to GestureActions.LOCK,
        )

        val DATE_FORMATS = listOf("EEE, d MMM", "EEEE, d MMMM", "EEE d/M", "EEE M/d", "yyyy-MM-dd")
    }
}

/** Font ids: system families, fonts bundled in res/font, and fonts the user imported ("file:<name>"). */
object FontIds {
    const val SANS = "system:sans"
    const val SERIF = "system:serif"
    const val MONO = "system:mono"
    const val FILE_PREFIX = "file:"

    /** Bundled fonts, id to display name. All are SIL Open Font License; see assets/font_licenses.txt. */
    val BUNDLED = linkedMapOf(
        "bundled:manrope" to "Manrope",
        "bundled:outfit" to "Outfit",
        "bundled:space_grotesk" to "Space Grotesk",
        "bundled:quicksand" to "Quicksand",
        "bundled:lora" to "Lora",
        "bundled:playfair_display" to "Playfair Display",
        "bundled:dm_serif_display" to "DM Serif Display",
        "bundled:bebas_neue" to "Bebas Neue",
        "bundled:jetbrains_mono" to "JetBrains Mono",
    )

    val SYSTEM = linkedMapOf(SANS to "System sans", SERIF to "System serif", MONO to "System mono")

    fun fileId(name: String) = FILE_PREFIX + name

    fun displayName(id: String): String =
        SYSTEM[id] ?: BUNDLED[id] ?: id.removePrefix(FILE_PREFIX).substringBeforeLast('.')
}

/**
 * Stores a [Style] as "key=value" lines. Unknown keys are ignored and a missing or unreadable value
 * falls back to its default, so old backups and new versions keep working with each other.
 */
object StyleCodec {

    fun encode(style: Style): String = toMap(style).entries.joinToString("\n") { "${it.key}=${it.value}" }

    fun decode(text: String?): Style {
        val map = text.orEmpty().lineSequence()
            .mapNotNull { line -> line.indexOf('=').takeIf { it > 0 }?.let { line.substring(0, it) to line.substring(it + 1) } }
            .toMap()
        return fromMap(map)
    }

    fun toMap(s: Style): Map<String, String> = linkedMapOf(
        "clock.font" to s.clockText.font, "clock.size" to "${s.clockText.size}", "clock.weight" to "${s.clockText.weight}",
        "info.font" to s.infoText.font, "info.size" to "${s.infoText.size}", "info.weight" to "${s.infoText.weight}",
        "label.font" to s.labelText.font, "label.size" to "${s.labelText.size}", "label.weight" to "${s.labelText.weight}",
        "lyrics.font" to s.lyricsText.font, "lyrics.size" to "${s.lyricsText.size}", "lyrics.weight" to "${s.lyricsText.weight}",
        "theme" to s.themeMode.name,
        "textColor" to (s.textColor?.let(::hex) ?: ""),
        "accentColor" to (s.accentColor?.let(::hex) ?: ""),
        "wallpaperColors" to "${s.wallpaperColors}",
        "background" to s.background.name,
        "backgroundColor" to hex(s.backgroundColor),
        "backgroundColor2" to hex(s.backgroundColor2),
        "imageBlur" to "${s.imageBlur}",
        "dim" to "${s.dim}",
        "glossyDim" to "${s.glossyDim}",
        "align" to s.align.name,
        "verticalPosition" to "${s.verticalPosition}",
        "spacing" to "${s.spacing}",
        "order" to s.order.joinToString(",") { it.name },
        "clockSeconds" to "${s.clockSeconds}",
        "clockStyle" to s.clockStyle.name,
        "dateFormat" to s.dateFormat,
        "favoriteSlots" to "${s.favoriteSlots}",
        "favoriteLabels" to "${s.favoriteLabels}",
        "favoriteIcons" to "${s.favoriteIcons}",
        "appSort" to s.appSort.name,
        "quickActions" to "${s.quickActions}",
        "railSide" to s.railSide.name,
        "railLetterSize" to "${s.railLetterSize}",
        "railHaptics" to "${s.railHaptics}",
        "railSound" to "${s.railSound}",
        "railAlwaysVisible" to "${s.railAlwaysVisible}",
        "railWave" to "${s.railWave}",
        "iconStyle" to s.iconStyle.name,
        "iconPack" to (s.iconPack ?: ""),
        "weatherApp" to (s.weatherApp ?: ""),
        "musicArt" to "${s.musicArt}",
        "musicProgress" to "${s.musicProgress}",
        "musicLyrics" to "${s.musicLyrics}",
        "iconSize" to "${s.iconSize}",
        "iconShape" to s.iconShape.name,
        "hideStatusBar" to "${s.hideStatusBar}",
    ) + Gesture.entries.associate { "gesture.${it.name}" to (s.gestures[it] ?: GestureActions.NONE) }

    fun fromMap(m: Map<String, String>): Style {
        val d = Style()
        fun int(key: String, default: Int, range: IntRange) = m[key]?.toIntOrNull()?.coerceIn(range) ?: default
        fun bool(key: String, default: Boolean) = m[key]?.toBooleanStrictOrNull() ?: default
        fun color(key: String) = m[key]?.let(::parseHex)
        fun text(prefix: String, default: TextSpec) = TextSpec(
            font = m["$prefix.font"]?.takeIf { it.isNotBlank() } ?: default.font,
            size = int("$prefix.size", default.size, 8..160),
            weight = int("$prefix.weight", default.weight, 100..900),
        )
        return Style(
            clockText = text("clock", d.clockText),
            infoText = text("info", d.infoText),
            labelText = text("label", d.labelText),
            lyricsText = text("lyrics", d.lyricsText),
            themeMode = enumOr(m["theme"], d.themeMode),
            textColor = color("textColor"),
            accentColor = color("accentColor"),
            wallpaperColors = bool("wallpaperColors", d.wallpaperColors),
            background = enumOr(m["background"], d.background),
            backgroundColor = color("backgroundColor") ?: d.backgroundColor,
            backgroundColor2 = color("backgroundColor2") ?: d.backgroundColor2,
            imageBlur = int("imageBlur", d.imageBlur, 0..25),
            dim = int("dim", d.dim, 0..90),
            glossyDim = bool("glossyDim", d.glossyDim),
            align = enumOr(m["align"], d.align),
            verticalPosition = int("verticalPosition", d.verticalPosition, 0..60),
            spacing = int("spacing", d.spacing, 0..32),
            order = decodeOrder(m["order"]),
            clockSeconds = bool("clockSeconds", d.clockSeconds),
            clockStyle = enumOr(m["clockStyle"], d.clockStyle),
            dateFormat = m["dateFormat"]?.takeIf { it in Style.DATE_FORMATS } ?: d.dateFormat,
            favoriteSlots = int("favoriteSlots", d.favoriteSlots, 1..AppListLogic.MAX_FAVORITES),
            favoriteLabels = bool("favoriteLabels", d.favoriteLabels),
            favoriteIcons = bool("favoriteIcons", d.favoriteIcons),
            appSort = enumOr(m["appSort"], d.appSort),
            quickActions = bool("quickActions", d.quickActions),
            railSide = enumOr(m["railSide"], d.railSide),
            railLetterSize = int("railLetterSize", d.railLetterSize, 8..20),
            railHaptics = bool("railHaptics", d.railHaptics),
            railSound = bool("railSound", d.railSound),
            railAlwaysVisible = bool("railAlwaysVisible", d.railAlwaysVisible),
            railWave = bool("railWave", d.railWave),
            iconStyle = enumOr(m["iconStyle"], d.iconStyle),
            iconPack = m["iconPack"]?.takeIf { it.isNotBlank() },
            weatherApp = m["weatherApp"]?.takeIf { it.isNotBlank() },
            musicArt = bool("musicArt", d.musicArt),
            musicProgress = bool("musicProgress", d.musicProgress),
            musicLyrics = bool("musicLyrics", d.musicLyrics),
            iconSize = int("iconSize", d.iconSize, 16..64),
            iconShape = enumOr(m["iconShape"], d.iconShape),
            hideStatusBar = bool("hideStatusBar", d.hideStatusBar),
            gestures = Gesture.entries.associateWith { g ->
                m["gesture.${g.name}"]?.takeIf(GestureActions::isValid) ?: d.gestures.getValue(g)
            },
        )
    }

    /** Keeps the user's order for known elements and appends any that are missing. */
    fun decodeOrder(text: String?): List<HomeElement> {
        val parsed = text.orEmpty().split(',')
            .mapNotNull { name -> ORDERABLE_ELEMENTS.firstOrNull { it.name == name } }
            .distinct()
        return parsed + (ORDERABLE_ELEMENTS - parsed.toSet())
    }

    fun hex(argb: Long): String = "#%08X".format(argb and 0xFFFFFFFFL)

    /** Reads "#RRGGBB" (opaque) or "#AARRGGBB"; null when it is not a color. */
    fun parseHex(text: String): Long? {
        val digits = text.trim().removePrefix("#")
        val value = digits.toLongOrNull(16) ?: return null
        return when (digits.length) {
            6 -> 0xFF000000L or value
            8 -> value
            else -> null
        }
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default
}

/** Moves [element] one place up (-1) or down (+1) in [order]. */
fun moveElement(order: List<HomeElement>, element: HomeElement, delta: Int): List<HomeElement> {
    val from = order.indexOf(element)
    if (from < 0) return order
    val to = (from + delta).coerceIn(0, order.lastIndex)
    return order.toMutableList().apply { add(to, removeAt(from)) }
}
