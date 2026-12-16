package com.xuyuanlah.droidlauncher

import com.xuyuanlah.droidlauncher.data.Align
import com.xuyuanlah.droidlauncher.data.BackgroundKind
import com.xuyuanlah.droidlauncher.data.BuiltInThemes
import com.xuyuanlah.droidlauncher.data.FontIds
import com.xuyuanlah.droidlauncher.data.Gesture
import com.xuyuanlah.droidlauncher.data.SavedTheme
import com.xuyuanlah.droidlauncher.data.Style
import com.xuyuanlah.droidlauncher.data.StyleCodec
import com.xuyuanlah.droidlauncher.data.TextSpec
import com.xuyuanlah.droidlauncher.data.ThemeArchive
import com.xuyuanlah.droidlauncher.data.ThemeLogic
import com.xuyuanlah.droidlauncher.data.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ThemeArchiveTest {

    private val look = Style(
        clockText = TextSpec("file:Inter.gf", 90, 200),
        labelText = TextSpec("file:MyFont.ttf", 18, 400),
        themeMode = ThemeMode.Light,
        textColor = 0xFF112233,
        background = BackgroundKind.Image,
        imageBlur = 8,
        // Not part of a theme: must not leave the phone.
        align = Align.End,
        weatherApp = "com.secret/.Weather#0",
        gestures = Style.DEFAULT_GESTURES + (Gesture.SwipeRight to "app:com.bank/.Main#0"),
    )

    private fun tempDir(): File = Files.createTempDirectory("theme").toFile().apply { deleteOnExit() }

    @Test
    fun manifest_roundTripsLookOnly() {
        val text = ThemeArchive.encodeManifest("Sun\tset", look)
        assertFalse("private settings stay out", text.contains("com.bank") || text.contains("com.secret"))
        val manifest = ThemeArchive.decodeManifest(text)!!
        assertEquals("Sun set", manifest.name)
        assertEquals(look.clockText, manifest.style.clockText)
        assertEquals(look.textColor, manifest.style.textColor)
        assertEquals(BackgroundKind.Image, manifest.style.background)
        assertEquals(Align.Start, manifest.style.align)
        assertEquals(Style.DEFAULT_GESTURES, manifest.style.gestures)
    }

    @Test
    fun manifest_rejectsOtherFiles() {
        assertNull(ThemeArchive.decodeManifest("# DroidLauncher settings backup v1\ns:style=x"))
        assertNull(ThemeArchive.decodeManifest("hello"))
        assertNull(ThemeArchive.decodeManifest(ThemeArchive.HEADER + "\ns:name=only a name"))
    }

    @Test
    fun fontNames_listsImportedOnce() {
        val style = look.copy(infoText = TextSpec("file:Inter.gf", 14, 400), lyricsText = TextSpec(FontIds.SERIF, 16, 400))
        assertEquals(listOf("Inter.gf", "MyFont.ttf"), ThemeArchive.fontNames(style))
    }

    @Test
    fun dropMissingFonts_fallsBackToSans() {
        val fixed = ThemeArchive.dropMissingFonts(look) { it == "Inter.gf" }
        assertEquals("file:Inter.gf", fixed.clockText.font)
        assertEquals(FontIds.SANS, fixed.labelText.font)
        assertEquals(18, fixed.labelText.size)
    }

    @Test
    fun kind_acceptsOnlyKnownNames() {
        assertEquals(ThemeArchive.Kind.Manifest, ThemeArchive.kind("theme.txt"))
        assertEquals(ThemeArchive.Kind.Wallpaper, ThemeArchive.kind("wallpaper.jpg"))
        assertEquals(ThemeArchive.Kind.Icon, ThemeArchive.kind("icons/0123456789abcdef0123456789abcdef.png"))
        assertEquals(ThemeArchive.Kind.Font, ThemeArchive.kind("fonts/My_Font-1.OTF"))
        assertEquals(ThemeArchive.Kind.FamilyWeight, ThemeArchive.kind("fonts/Open Sans.gf/400.ttf"))
        listOf(
            "../theme.txt", "/etc/passwd", "fonts/../../x.ttf", "fonts/.hidden.ttf", "fonts/a/b.ttf",
            "icons/../../shared_prefs/x.png", "icons/ABC.png", "fonts/Inter.gf/450.ttf", "fonts/x.gf", "evil.sh",
        ).forEach { assertNull(it, ThemeArchive.kind(it)) }
    }

    @Test
    fun fileName_isSafe() {
        assertEquals("Late night.dltheme", ThemeArchive.fileName("Late night"))
        assertEquals("etcpasswd.dltheme", ThemeArchive.fileName("../etc/passwd"))
        assertEquals("theme.dltheme", ThemeArchive.fileName("✦✦"))
    }

    @Test
    fun zip_roundTripsFiles() {
        val src = tempDir()
        val wallpaper = File(src, "w.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val icon = File(src, "i.png").apply { writeBytes(byteArrayOf(4, 5)) }
        val weight = File(src, "400.ttf").apply { writeBytes(byteArrayOf(6)) }
        val iconName = "icons/" + "a".repeat(32) + ".png"
        val out = ByteArrayOutputStream()
        ThemeArchive.write(
            out,
            ThemeArchive.encodeManifest("Dusk", look),
            listOf(
                ThemeArchive.WALLPAPER to wallpaper,
                iconName to icon,
                "fonts/Inter.gf/400.ttf" to weight,
                "not/allowed.txt" to icon,
                "fonts/MyFont.ttf" to File(src, "missing.ttf"),
            ),
        )

        val target = tempDir()
        val manifest = ThemeArchive.read(ByteArrayInputStream(out.toByteArray()), target)
        assertNotNull(manifest)
        assertEquals("Dusk", ThemeArchive.decodeManifest(manifest!!)!!.name)
        assertTrue(File(target, "wallpaper.jpg").readBytes().contentEquals(byteArrayOf(1, 2, 3)))
        assertTrue(File(target, iconName).readBytes().contentEquals(byteArrayOf(4, 5)))
        assertTrue(File(target, "fonts/Inter.gf/400.ttf").isFile)
        assertFalse(File(target, "not").exists())
        assertFalse(File(target, "fonts/MyFont.ttf").exists())
    }

    @Test
    fun read_skipsEscapingEntriesAndNeedsManifest() {
        val bytes = ByteArrayOutputStream().also { buf ->
            ZipOutputStream(buf).use { zip ->
                zip.putNextEntry(ZipEntry("../escaped.txt"))
                zip.write("x".toByteArray())
                zip.closeEntry()
            }
        }.toByteArray()
        val target = tempDir()
        assertNull(ThemeArchive.read(ByteArrayInputStream(bytes), target))
        assertFalse(File(target.parentFile, "escaped.txt").exists())
        assertNull(ThemeArchive.read(ByteArrayInputStream("not a zip".toByteArray()), tempDir()))
    }

    @Test
    fun uniqueName_addsNumber() {
        val themes = listOf(SavedTheme("t1", "Ink", Style()), SavedTheme("t2", "Ink 2", Style()))
        assertEquals("Paper", ThemeLogic.uniqueName(themes, "Paper"))
        assertEquals("Ink 3", ThemeLogic.uniqueName(themes, "Ink"))
        assertEquals("ink 3", ThemeLogic.uniqueName(themes, "ink"))
    }

    @Test
    fun builtIns_areValidAndSelfContained() {
        val ids = BuiltInThemes.ALL.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(BuiltInThemes.ALL.size >= 8)
        BuiltInThemes.ALL.forEach { theme ->
            val s = theme.style
            listOf(s.clockText, s.infoText, s.labelText, s.lyricsText).forEach { spec ->
                assertTrue("${theme.id}: ${spec.font}", spec.font in FontIds.SYSTEM || spec.font in FontIds.BUNDLED)
            }
            assertTrue(theme.id, s.background != BackgroundKind.Image)
            // Survives storage unchanged, so a copy saved to Your themes looks the same.
            val visual = ThemeArchive.visualOnly(s)
            assertEquals(theme.id, visual, StyleCodec.decode(StyleCodec.encode(visual)))
            assertEquals(theme, BuiltInThemes.byActiveId(theme.activeId))
        }
    }
}
