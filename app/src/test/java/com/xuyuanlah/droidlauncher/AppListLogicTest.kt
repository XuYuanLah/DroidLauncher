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
}
