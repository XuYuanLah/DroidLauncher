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

    /** Adds or removes [key]; refuses to add past [max] slots. Order is kept. */
    fun toggleFavorite(favorites: List<String>, key: String, max: Int = MAX_FAVORITES): List<String> = when {
        key in favorites -> favorites - key
        favorites.size >= max -> favorites
        else -> favorites + key
    }

    /** Moves [key] by [delta] places (negative is up), clamped to the list. */
    fun moveFavorite(favorites: List<String>, key: String, delta: Int): List<String> {
        val from = favorites.indexOf(key)
        if (from < 0) return favorites
        val to = (from + delta).coerceIn(0, favorites.lastIndex)
        if (to == from) return favorites
        return favorites.toMutableList().apply { add(to, removeAt(from)) }
    }

    /**
     * Applies a drag reorder: [shownInNewOrder] are the favorites on screen in their new order.
     * Saved keys that are not on screen (an app that is gone, slots past the limit) keep their
     * place after them, so nothing is lost.
     */
    fun reorderFavorites(favorites: List<String>, shownInNewOrder: List<String>): List<String> {
        val shown = shownInNewOrder.filter { it in favorites }.distinct()
        return shown + favorites.filter { it !in shown }
    }

    /** Moves the item at [from] to [to] in a copy of [list]; out-of-range indexes change nothing. */
    fun <T> moved(list: List<T>, from: Int, to: Int): List<T> {
        if (from !in list.indices || to !in list.indices || from == to) return list
        return list.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** Lowercase with accents removed, so "eclair" finds "Éclair". */
    fun fold(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(COMBINING_MARKS, "")
            .lowercase(Locale.ROOT)

    private val COMBINING_MARKS = Regex("\\p{Mn}+")

    /**
     * Items whose label matches [query]: labels that start with it first, then labels with a word
     * that starts with it, then labels that contain it anywhere. Input order is kept within each group.
     */
    fun <T> search(items: List<T>, query: String, label: (T) -> String): List<T> {
        val q = fold(query.trim())
        if (q.isEmpty()) return items
        val ranked = items.mapNotNull { item ->
            val l = fold(label(item))
            val rank = when {
                l.startsWith(q) -> 0
                l.split(' ', '-', '_', '.').any { it.startsWith(q) } -> 1
                q in l -> 2
                else -> return@mapNotNull null
            }
            rank to item
        }
        return ranked.sortedBy { it.first }.map { it.second }
    }

    /** A user-typed label made safe to store: one line, no tabs, trimmed. Blank means no rename. */
    fun cleanLabel(text: String): String? =
        text.replace(Regex("[\\t\\r\\n]+"), " ").trim().takeIf { it.isNotEmpty() }

    /** Renames stored as "key<TAB>label" lines; keys and cleaned labels hold neither character. */
    fun encodeRenames(renames: Map<String, String>): String =
        renames.entries.joinToString("\n") { "${it.key}\t${it.value}" }

    fun decodeRenames(text: String?): Map<String, String> =
        text.orEmpty().lineSequence()
            .mapNotNull { line -> line.split('\t', limit = 2).takeIf { it.size == 2 && it[0].isNotEmpty() } }
            .associate { it[0] to it[1] }

    /** Most launched first; ties keep the A-Z order of [items]. */
    fun <T> sortedByUse(items: List<T>, counts: Map<String, Int>, key: (T) -> String): List<T> =
        items.sortedByDescending { counts[key(it)] ?: 0 }

    /** First index whose section is [letter] or the next letter that has apps, for lists in any order. */
    fun indexForLetterAnyOrder(sections: List<Char>, letter: Char): Int? {
        val target = RAIL_LETTERS.indexOf(letter).takeIf { it >= 0 } ?: return null
        return RAIL_LETTERS.drop(target).firstNotNullOfOrNull { l -> sections.indexOf(l).takeIf { it >= 0 } }
    }

    /** Launch counts stored as "key<TAB>count" lines. */
    fun encodeCounts(counts: Map<String, Int>): String = counts.entries.joinToString("\n") { "${it.key}\t${it.value}" }

    fun decodeCounts(text: String?): Map<String, Int> =
        text.orEmpty().lineSequence()
            .mapNotNull { line ->
                val parts = line.split('\t')
                val count = parts.getOrNull(1)?.toIntOrNull()
                if (parts.size == 2 && parts[0].isNotEmpty() && count != null) parts[0] to count else null
            }
            .toMap()
}
