package com.xuyuanlah.droidlauncher.data

import java.text.Normalizer
import java.util.Locale

/** Pure helpers for the A-Z list, kept free of Android types so they run in JVM unit tests. */
object AppListLogic {
    const val MAX_FAVORITES = 9

    /** Rail symbol for anything that does not start with a Latin letter. */
    const val OTHER = '#'

    /** Rail letters, top to bottom. The favorites star sits above these in the UI. */
    val RAIL_LETTERS: List<Char> = ('A'..'Z').toList() + OTHER

    /** The rail letter an app label sorts under; accents are folded, so "Éclair" goes under E. */
    fun sectionOf(label: String): Char {
        val first = label.trimStart().firstOrNull() ?: return OTHER
        val folded = Normalizer.normalize(first.toString(), Normalizer.Form.NFD)
            .firstOrNull()?.uppercaseChar() ?: return OTHER
        return if (folded in 'A'..'Z') folded else OTHER
    }

    /** Sort key: section first ('#' last), then case-insensitive label. */
    fun <T> sortedByLabel(items: List<T>, label: (T) -> String): List<T> =
        items.sortedWith(
            compareBy<T>({ sectionOf(label(it)).let { c -> if (c == OTHER) '~' else c } })
                .thenBy { label(it).lowercase(Locale.ROOT) },
        )

    /**
     * Index of the first item at or after [letter] in a list already sorted by [sortedByLabel].
     * Falls through to the next letter that has apps, so touching an empty letter still moves.
     */
    fun indexForLetter(sections: List<Char>, letter: Char): Int? {
        val target = RAIL_LETTERS.indexOf(letter).takeIf { it >= 0 } ?: return null
        sections.forEachIndexed { i, s -> if (RAIL_LETTERS.indexOf(s) >= target) return i }
        return if (sections.isEmpty()) null else sections.lastIndex
    }

    /** Adds or removes [key]; refuses to add past [MAX_FAVORITES]. Order is kept. */
    fun toggleFavorite(favorites: List<String>, key: String): List<String> = when {
        key in favorites -> favorites - key
        favorites.size >= MAX_FAVORITES -> favorites
        else -> favorites + key
    }
}
