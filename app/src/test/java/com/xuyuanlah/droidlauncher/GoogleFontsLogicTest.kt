package com.xuyuanlah.droidlauncher

import com.xuyuanlah.droidlauncher.data.FontCategory
import com.xuyuanlah.droidlauncher.data.FontFile
import com.xuyuanlah.droidlauncher.data.GoogleFont
import com.xuyuanlah.droidlauncher.data.GoogleFontsLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GoogleFontsLogicTest {

    private val inter = GoogleFont("Inter", FontCategory.Sans, listOf(100, 400, 700))
    private val lora = GoogleFont("Lora", FontCategory.Serif, listOf(400, 700))
    private val caveat = GoogleFont("Caveat", FontCategory.Handwriting, listOf(400))
    private val abel = GoogleFont("Abel", FontCategory.Sans, listOf(400))
    private val catalog = listOf(abel, caveat, inter, lora)

    @Test
    fun parsesCatalogLinesAndSkipsBadOnes() {
        val parsed = GoogleFontsLogic.parseCatalog(
            "Inter\tsans-serif\t100,400,700\nbroken line\nLora\tserif\t700,400\nNoWeights\tserif\t\n\n",
        )
        assertEquals(listOf(GoogleFont("Inter", FontCategory.Sans, listOf(100, 400, 700)), lora), parsed)
    }

    @Test
    fun bundledCatalogIsReadable() {
        val file = listOf("src/main/assets/google_fonts.tsv", "app/src/main/assets/google_fonts.tsv").map(::File).first { it.isFile }
        val parsed = GoogleFontsLogic.parseCatalog(file.readText())
        assertTrue(parsed.size > 1500)
        // Every popular family must exist, or the list would start with a gap.
        val names = parsed.map { it.family }.toSet()
        GoogleFontsLogic.POPULAR.forEach { assertTrue("$it missing", it in names) }
    }

    @Test
    fun emptySearchPutsPopularFirstThenAToZ() {
        // Inter and Caveat are in the popular list (in that order); Abel and Lora follow A to Z.
        assertEquals(listOf("Inter", "Caveat", "Abel", "Lora"), GoogleFontsLogic.search(catalog, "  ", null).map { it.family })
    }

    @Test
    fun searchMatchesEveryWordAndFiltersByCategory() {
        assertEquals(listOf("Lora"), GoogleFontsLogic.search(catalog, "lor", null).map { it.family })
        assertEquals(emptyList<String>(), GoogleFontsLogic.search(catalog, "lora x", null).map { it.family })
        assertEquals(listOf("Caveat"), GoogleFontsLogic.search(catalog, "", FontCategory.Handwriting).map { it.family })
        assertEquals(listOf("Inter"), GoogleFontsLogic.search(catalog, "IN", FontCategory.Sans).map { it.family })
    }

    @Test
    fun buildsStylesheetUrls() {
        assertEquals(
            "https://fonts.googleapis.com/css2?family=Inter:wght@100;400;700",
            GoogleFontsLogic.cssUrl(inter),
        )
        assertEquals("https://fonts.googleapis.com/css2?family=Abel", GoogleFontsLogic.cssUrl(abel))
        assertEquals(
            "https://fonts.googleapis.com/css2?family=Playfair%20Display&text=Playfair%20Display",
            GoogleFontsLogic.previewUrl("Playfair Display"),
        )
    }

    @Test
    fun readsUprightFontFilesFromCss() {
        val css = """
            @font-face {
              font-family: 'Lato';
              font-style: italic;
              font-weight: 400;
              src: url(https://fonts.gstatic.com/s/lato/v25/italic.ttf) format('truetype');
            }
            @font-face {
              font-family: 'Lato';
              font-style: normal;
              font-weight: 300;
              src: url(https://fonts.gstatic.com/s/lato/v25/light.ttf) format('truetype');
            }
            @font-face {
              font-family: 'Lato';
              font-style: normal;
              font-weight: 700;
              src: url(https://fonts.gstatic.com/s/lato/v25/bold.ttf) format('truetype');
            }
        """.trimIndent()
        assertEquals(
            listOf(
                FontFile(300, "https://fonts.gstatic.com/s/lato/v25/light.ttf"),
                FontFile(700, "https://fonts.gstatic.com/s/lato/v25/bold.ttf"),
            ),
            GoogleFontsLogic.parseCss(css),
        )
        assertEquals(emptyList<FontFile>(), GoogleFontsLogic.parseCss("<html>400: Missing font family</html>"))
    }

    @Test
    fun namesFoldersSafely() {
        assertEquals("Playfair Display.gf", GoogleFontsLogic.folderName("Playfair Display"))
        assertEquals("____evil.gf", GoogleFontsLogic.folderName("/../evil"))
    }

    @Test
    fun picksTheNearestWeight() {
        assertEquals(400, GoogleFontsLogic.nearestWeight(listOf(100, 400, 700), 300))
        assertEquals(700, GoogleFontsLogic.nearestWeight(listOf(400, 700), 600))
        assertEquals(700, GoogleFontsLogic.nearestWeight(listOf(300, 700), 500))
        assertNull(GoogleFontsLogic.nearestWeight(emptyList(), 400))
    }
}
