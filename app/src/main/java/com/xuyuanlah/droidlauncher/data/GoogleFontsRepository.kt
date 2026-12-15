package com.xuyuanlah.droidlauncher.data

import android.content.Context
import android.graphics.Typeface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * Browses and downloads Google Fonts. The family list ships with the app (assets/google_fonts.tsv);
 * previews and fonts come from the public Google Fonts API (fonts.googleapis.com and
 * fonts.gstatic.com) only while the browser is open. No key or account is needed.
 */
class GoogleFontsRepository(private val context: Context, private val fonts: FontRepository) {

    private val previewDir = File(context.cacheDir, "gf-preview")
    private val previews = ConcurrentHashMap<String, Typeface>()

    /** Previews are tiny but many scroll past at once; a few at a time keeps scrolling smooth. */
    private val previewGate = Semaphore(4)

    @Volatile private var catalog: List<GoogleFont>? = null

    suspend fun catalog(): List<GoogleFont> = catalog ?: withContext(Dispatchers.IO) {
        val text = runCatching { context.assets.open("google_fonts.tsv").bufferedReader().use { it.readText() } }.getOrDefault("")
        GoogleFontsLogic.parseCatalog(text).also { catalog = it }
    }

    fun isDownloaded(family: String) = fonts.hasFamily(family)

    /** The family's name drawn in its own face, from a font holding just those letters; null offline. */
    suspend fun preview(family: String): Typeface? {
        previews[family]?.let { return it }
        return withContext(Dispatchers.IO) {
            previewGate.withPermit {
                previews[family]?.let { return@withPermit it }
                val file = File(previewDir, GoogleFontsLogic.folderName(family).removeSuffix(GoogleFontsLogic.FAMILY_SUFFIX) + ".ttf")
                if (!file.isFile) {
                    val css = runCatching { get(GoogleFontsLogic.previewUrl(family)) }.getOrNull() ?: return@withPermit null
                    val url = GoogleFontsLogic.parseCss(css).firstOrNull()?.url ?: return@withPermit null
                    previewDir.mkdirs()
                    if (!runCatching { download(url, file) }.isSuccess) {
                        file.delete()
                        return@withPermit null
                    }
                }
                runCatching { Typeface.Builder(file).build() }.getOrNull()?.also { previews[family] = it }
            }
        }
    }

    /**
     * Downloads every upright weight of [font] and installs it as one family. Returns its font id,
     * or null when it could not be downloaded (nothing is left behind then).
     */
    suspend fun download(font: GoogleFont): String? = withContext(Dispatchers.IO) {
        val work = File(context.cacheDir, "gf-download/${System.nanoTime()}").apply { mkdirs() }
        try {
            val css = get(GoogleFontsLogic.cssUrl(font))
            val files = GoogleFontsLogic.parseCss(css).associate { f ->
                val target = File(work, GoogleFontsLogic.weightFile(f.weight))
                download(f.url, target)
                // A file Android can't read would fail later, silently; check each one now.
                checkNotNull(runCatching { Typeface.Builder(target).build() }.getOrNull()) { "Unreadable font" }
                f.weight to target
            }
            if (files.isEmpty()) return@withContext null
            fonts.installFamily(font.family, files)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } finally {
            work.deleteRecursively()
        }
    }

    private fun open(url: String): HttpURLConnection {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 20_000
        // Without a browser's user agent, Google Fonts serves TrueType files, which Android reads.
        connection.setRequestProperty("User-Agent", "DroidLauncher")
        val code = connection.responseCode
        if (code != HttpURLConnection.HTTP_OK) {
            connection.disconnect()
            error("HTTP $code")
        }
        return connection
    }

    private fun get(url: String): String {
        val connection = open(url)
        try {
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun download(url: String, target: File) {
        val connection = open(url)
        try {
            connection.inputStream.use { input -> target.outputStream().use { input.copyTo(it) } }
        } finally {
            connection.disconnect()
        }
    }
}
