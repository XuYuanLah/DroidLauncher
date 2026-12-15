package com.xuyuanlah.droidlauncher

import com.xuyuanlah.droidlauncher.data.Folder
import com.xuyuanlah.droidlauncher.data.FolderLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FolderLogicTest {

    @Test
    fun roundTrip_keepsOrderAndEmptyFolders() {
        val folders = listOf(Folder("f1", "Work", listOf("a/b#0", "c/d#10")), Folder("f2", "Empty", emptyList()))
        assertEquals(folders, FolderLogic.decode(FolderLogic.encode(folders)))
        assertEquals(emptyList<Folder>(), FolderLogic.decode(null))
    }

    @Test
    fun edits() {
        var folders = FolderLogic.create(emptyList(), "f1", "  Social\tapps \n", "a/b#0")
        assertEquals("Social apps", folders.single().name)
        folders = FolderLogic.setApp(folders, "f1", "c/d#0", inside = true)
        folders = FolderLogic.setApp(folders, "f1", "c/d#0", inside = true)
        assertEquals(listOf("a/b#0", "c/d#0"), folders.single().apps)
        folders = FolderLogic.setApp(folders, "f1", "a/b#0", inside = false)
        assertEquals(listOf("c/d#0"), folders.single().apps)
        assertEquals("Chat", FolderLogic.rename(folders, "f1", "Chat").single().name)
        assertEquals("Folder", FolderLogic.cleanName("   "))
        assertEquals(emptyList<Folder>(), FolderLogic.delete(folders, "f1"))
    }

    @Test
    fun favoriteKeys() {
        assertEquals("f3", FolderLogic.idFromFavorite(FolderLogic.favoriteKey("f3")))
        assertNull(FolderLogic.idFromFavorite("a/b#0"))
        assertEquals("f6", FolderLogic.newId(listOf(Folder("f5", "x", emptyList())), 5))
    }
}
