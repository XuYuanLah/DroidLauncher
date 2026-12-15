package com.xuyuanlah.droidlauncher.data

import java.net.URLEncoder

/** One family in the Google Fonts catalog, with the upright weights it comes in. */
data class GoogleFont(val family: String, val category: FontCategory, val weights: List<Int>)

enum class FontCategory(val label: String, val key: String) {
    Sans("Sans", "sans-serif"),
    Serif("Serif", "serif"),
    Display("Display", "display"),
    Handwriting("Handwriting", "handwriting"),
    Mono("Mono", "monospace"),
}

/** One font file named in a Google Fonts stylesheet. */
data class FontFile(val weight: Int, val url: String)

/**
 * Pure rules for the Google Fonts browser: reading the bundled catalog, searching it, building
 * request URLs, reading the stylesheet the API answers with, and naming downloaded families.
 * Kept free of Android types so it runs in JVM unit tests.
 */
object GoogleFontsLogic {

    const val CSS_BASE = "https://fonts.googleapis.com/css2"

    /** Imported files end in .ttf or .otf; a downloaded family is a folder with this ending, one file per weight. */
    const val FAMILY_SUFFIX = ".gf"

    /** Well-known families listed first when nothing is searched, so the list starts with good choices. */
    val POPULAR = listOf(
        "Inter", "Roboto", "Open Sans", "Montserrat", "Poppins", "Lato", "Nunito", "Work Sans", "DM Sans",
        "Raleway", "Rubik", "Figtree", "Plus Jakarta Sans", "Sora", "Urbanist", "Lexend", "Josefin Sans",
        "Comfortaa", "Archivo", "Syne", "Cormorant Garamond", "EB Garamond", "Libre Baskerville", "Merriweather",
        "Crimson Pro", "Fraunces", "Instrument Serif", "Abril Fatface", "Righteous", "Unbounded", "Major Mono Display",
        "Caveat", "Dancing Script", "Pacifico", "Satisfy", "IBM Plex Mono", "Space Mono", "Fira Code",
        "Noto Sans", "Noto Serif",
    )

    /** Reads the catalog: "family<TAB>category<TAB>weights" per line. Bad lines are skipped. */
    fun parseCatalog(text: String): List<GoogleFont> = text.lineSequence().mapNotNull { line ->
        val parts = line.split('\t')
        if (parts.size != 3 || parts[0].isBlank()) return@mapNotNull null
        val category = FontCategory.entries.firstOrNull { it.key == parts[1] } ?: FontCategory.Sans
        val weights = parts[2].split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in 100..900 }.sorted()
        if (weights.isEmpty()) return@mapNotNull null
        GoogleFont(parts[0], category, weights)
    }.toList()

    /**
     * Families matching [query] (every word must appear in the name, accents and case ignored) and
     * [category] (null for all). With no query, popular families come first, then A to Z.
     */
    fun search(catalog: List<GoogleFont>, query: String, category: FontCategory?): List<GoogleFont> {
        val inCategory = if (category == null) catalog else catalog.filter { it.category == category }
        val words = AppListLogic.fold(query).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) {
            val rank = POPULAR.withIndex().associate { it.value to it.index }
            return inCategory.sortedWith(compareBy({ rank[it.family] ?: Int.MAX_VALUE }, { it.family.lowercase() }))
        }
        return inCategory
            .filter { font -> AppListLogic.fold(font.family).let { name -> words.all { it in name } } }
            .sortedWith(compareBy({ !AppListLogic.fold(it.family).startsWith(words.first()) }, { it.family.length }, { it.family }))
    }

    /** The stylesheet URL for every upright weight of [font]. */
    fun cssUrl(font: GoogleFont): String {
        val family = encode(font.family)
        // A family with only the regular weight is asked for by name alone; naming 400 also works but is not needed.
        return if (font.weights == listOf(400)) {
            "$CSS_BASE?family=$family"
        } else {
            "$CSS_BASE?family=$family:wght@${font.weights.joinToString(";")}"
        }
    }

    /** A stylesheet whose font holds only the letters of [text]: a tiny download, enough to draw the name. */
    fun previewUrl(family: String, text: String = family): String =
        "$CSS_BASE?family=${encode(family)}&text=${encode(text)}"

    private fun encode(text: String) = URLEncoder.encode(text, "UTF-8").replace("+", "%20")

    /**
     * Reads the font files from a Google Fonts stylesheet: one per @font-face block with an upright
     * style. Asked for without a browser's user agent, the API answers with plain TrueType files.
     */
    fun parseCss(css: String): List<FontFile> = css.split("@font-face").mapNotNull { block ->
        if (!block.contains('{')) return@mapNotNull null
        val style = Regex("font-style:\\s*([a-z]+)").find(block)?.groupValues?.get(1) ?: "normal"
        if (style != "normal") return@mapNotNull null
        val weight = Regex("font-weight:\\s*(\\d+)").find(block)?.groupValues?.get(1)?.toIntOrNull() ?: 400
        val url = Regex("url\\(([^)]+)\\)").find(block)?.groupValues?.get(1)?.trim('\'', '"', ' ') ?: return@mapNotNull null
        if (!url.startsWith("https://")) return@mapNotNull null
        FontFile(weight, url)
    }.distinctBy { it.weight }

    /** The folder name for a downloaded family: its name with anything unusual made safe, plus [FAMILY_SUFFIX]. */
    fun folderName(family: String): String =
        family.replace(Regex("[^A-Za-z0-9 _-]"), "_").trim().ifEmpty { "Font" }.take(60) + FAMILY_SUFFIX

    /** The file name of one weight inside a family folder. */
    fun weightFile(weight: Int) = "$weight.ttf"

    /** The available weight closest to [wanted]; ties go to the heavier one, as CSS does above 500. */
    fun nearestWeight(available: List<Int>, wanted: Int): Int? =
        available.minWithOrNull(compareBy<Int>({ kotlin.math.abs(it - wanted) }, { -it }))
}
