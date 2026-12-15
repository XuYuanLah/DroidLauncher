package com.xuyuanlah.droidlauncher

import com.xuyuanlah.droidlauncher.data.AppListLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppListLogicTest {

    @Test
    fun sectionOf_foldsCaseAndAccents() {
        assertEquals('G', AppListLogic.sectionOf("gmail"))
        assertEquals('E', AppListLogic.sectionOf("Éclair"))
        assertEquals('#', AppListLogic.sectionOf("1Password"))
        assertEquals('#', AppListLogic.sectionOf("微信"))
        assertEquals('#', AppListLogic.sectionOf("   "))
    }

    @Test
    fun sortedByLabel_putsOtherLast() {
        val sorted = AppListLogic.sortedByLabel(listOf("notion", "1Password", "Camera", "gmail", "Ápps")) { it }
        assertEquals(listOf("Ápps", "Camera", "gmail", "notion", "1Password"), sorted)
    }

    @Test
    fun indexForLetter_fallsThroughToNextLetter() {
        val sections = listOf('A', 'C', 'C', 'G', '#')
        assertEquals(0, AppListLogic.indexForLetter(sections, 'A'))
        assertEquals(1, AppListLogic.indexForLetter(sections, 'B'))
        assertEquals(3, AppListLogic.indexForLetter(sections, 'D'))
        assertEquals(4, AppListLogic.indexForLetter(sections, 'Z'))
        assertEquals(4, AppListLogic.indexForLetter(sections, '#'))
        assertNull(AppListLogic.indexForLetter(emptyList(), 'A'))
    }

    @Test
    fun toggleFavorite_capsAtNine() {
        val nine = (1..9).map { "app$it" }
        assertEquals(nine, AppListLogic.toggleFavorite(nine, "app10"))
        assertEquals(nine - "app3", AppListLogic.toggleFavorite(nine, "app3"))
        assertEquals(listOf("a", "b"), AppListLogic.toggleFavorite(listOf("a"), "b"))
    }

    @Test
    fun moveFavorite_clampsToEnds() {
        val favs = listOf("a", "b", "c")
        assertEquals(listOf("b", "a", "c"), AppListLogic.moveFavorite(favs, "b", -1))
        assertEquals(listOf("a", "c", "b"), AppListLogic.moveFavorite(favs, "b", 1))
        assertEquals(favs, AppListLogic.moveFavorite(favs, "a", -1))
        assertEquals(favs, AppListLogic.moveFavorite(favs, "zz", 1))
    }

    @Test
    fun search_ranksPrefixThenWordThenContains() {
        val apps = listOf("Calendar", "Google Calendar", "Recall", "Camera", "Éclair")
        assertEquals(listOf("Calendar", "Google Calendar", "Recall"), AppListLogic.search(apps, "cal") { it })
        assertEquals(listOf("Éclair"), AppListLogic.search(apps, "ecl") { it })
        assertEquals(apps, AppListLogic.search(apps, "  ") { it })
    }

    @Test
    fun renames_roundTrip() {
        val renames = mapOf("a/b#0" to "Mail", "c/d#10" to "Work chat")
        assertEquals(renames, AppListLogic.decodeRenames(AppListLogic.encodeRenames(renames)))
        assertEquals(emptyMap<String, String>(), AppListLogic.decodeRenames(null))
        assertEquals("Two lines", AppListLogic.cleanLabel(" Two\nlines "))
        assertNull(AppListLogic.cleanLabel("  \t "))
    }

    @Test
    fun sortedByUse_keepsAlphabeticalTies() {
        val apps = listOf("Camera", "Gmail", "Maps", "Notion")
        val counts = mapOf("Maps" to 5, "Gmail" to 5, "Notion" to 1)
        assertEquals(listOf("Gmail", "Maps", "Notion", "Camera"), AppListLogic.sortedByUse(apps, counts) { it })
    }

    @Test
    fun indexForLetterAnyOrder_findsFirstMatch() {
        val sections = listOf('M', 'G', 'C', 'G')
        assertEquals(1, AppListLogic.indexForLetterAnyOrder(sections, 'G'))
        assertEquals(0, AppListLogic.indexForLetterAnyOrder(sections, 'H'))
        assertNull(AppListLogic.indexForLetterAnyOrder(sections, 'N'))
    }

    @Test
    fun counts_roundTrip() {
        val counts = mapOf("a/b#0" to 3, "c/d#0" to 12)
        assertEquals(counts, AppListLogic.decodeCounts(AppListLogic.encodeCounts(counts)))
    }

    @Test
    fun reorderFavorites_keepsHiddenKeysAfterShown() {
        val saved = listOf("a", "gone", "b", "folder:1", "c")
        assertEquals(
            listOf("folder:1", "a", "b", "c", "gone"),
            AppListLogic.reorderFavorites(saved, listOf("folder:1", "a", "b", "c")),
        )
        assertEquals(listOf("b", "a"), AppListLogic.reorderFavorites(listOf("a", "b"), listOf("b", "x", "a")))
    }

    @Test
    fun moved_movesOneItem() {
        assertEquals(listOf(2, 1, 3), AppListLogic.moved(listOf(1, 2, 3), 1, 0))
        assertEquals(listOf(2, 3, 1), AppListLogic.moved(listOf(1, 2, 3), 0, 2))
        assertEquals(listOf(1, 2, 3), AppListLogic.moved(listOf(1, 2, 3), 0, 5))
    }
}
