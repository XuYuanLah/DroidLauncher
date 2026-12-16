package com.xuyuanlah.droidlauncher.data

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * A theme as one shareable file (".dltheme"): a zip holding
 *
 *  - theme.txt: a [BackupCodec]-style text with the theme's name and its look (visual fields only),
 *  - wallpaper.jpg: the theme's picture, when its background is a picked image,
 *  - icons/<hash>.png: the theme's per-app icons (named by a hash of the app key, as on the phone),
 *  - fonts/<file> and fonts/<Family>.gf/<weight>.ttf: imported and Google Fonts the look uses.
 *
 * Reading only accepts those names, so a file can't write outside the folder it is unpacked into,
 * and it stops at size limits. Pure Java I/O, so it runs in JVM unit tests.
 */
object ThemeArchive {

    const val EXTENSION = "dltheme"
    const val MIME = "application/zip"
    const val HEADER = "# DroidLauncher theme v1"
    const val MANIFEST = "theme.txt"
    const val WALLPAPER = "wallpaper.jpg"
    const val ICONS = "icons/"
    const val FONTS = "fonts/"

    /** Limits for reading a file someone sent: per entry, in all, and how many entries. */
    const val MAX_ENTRY_BYTES = 24L * 1024 * 1024
    const val MAX_TOTAL_BYTES = 96L * 1024 * 1024
    const val MAX_ENTRIES = 4000

    data class Manifest(val name: String, val style: Style)

    // ---- theme.txt ----

    /** The manifest for [name] and [style]. Only the look goes in: layout, gestures and apps stay private. */
    fun encodeManifest(name: String, style: Style): String = BackupCodec.encode(
        listOf(
            BackupCodec.Entry('s', "name", ThemeLogic.clean(name)),
            BackupCodec.Entry('s', "style", StyleCodec.encode(visualOnly(style))),
        ),
        HEADER,
    )

    /** Null when [text] is not a theme manifest. */
    fun decodeManifest(text: String): Manifest? {
        val entries = BackupCodec.decode(text, HEADER) ?: return null
        val map = entries.associate { it.key to it.value }
        val style = map["style"] ?: return null
        return Manifest(ThemeLogic.clean(map["name"].orEmpty()), visualOnly(StyleCodec.decode(style)))
    }

    /** [style]'s visual fields on top of the defaults, as [ThemeLogic.apply] would use them. */
    fun visualOnly(style: Style): Style = ThemeLogic.apply(Style(), style)

    // ---- Fonts ----

    /** Imported and downloaded font names (the id without "file:") that [style] uses, in text order. */
    fun fontNames(style: Style): List<String> =
        listOf(style.clockText, style.infoText, style.labelText, style.lyricsText)
            .map { it.font }
            .filter { it.startsWith(FontIds.FILE_PREFIX) }
            .map { it.removePrefix(FontIds.FILE_PREFIX) }
            .distinct()

    /** [style] with every imported font that [available] says is missing set back to the system font. */
    fun dropMissingFonts(style: Style, available: (String) -> Boolean): Style {
        fun TextSpec.fix() =
            if (font.startsWith(FontIds.FILE_PREFIX) && !available(font.removePrefix(FontIds.FILE_PREFIX))) {
                copy(font = FontIds.SANS)
            } else {
                this
            }
        return style.copy(
            clockText = style.clockText.fix(),
            infoText = style.infoText.fix(),
            labelText = style.labelText.fix(),
            lyricsText = style.lyricsText.fix(),
        )
    }

    // ---- Entry names ----

    enum class Kind { Manifest, Wallpaper, Icon, Font, FamilyWeight }

    private val ICON_NAME = Regex("icons/[0-9a-f]{32}\\.png")
    private val FONT_NAME = Regex("fonts/[A-Za-z0-9_-][A-Za-z0-9._-]{0,79}\\.(?i:ttf|otf)")
    private val FAMILY_NAME = Regex("fonts/[A-Za-z0-9_-][A-Za-z0-9 _-]{0,59}\\.gf/[1-9]00\\.ttf")

    /** What an entry named [name] is, or null for anything this app does not read. */
    fun kind(name: String): Kind? = when {
        name == MANIFEST -> Kind.Manifest
        name == WALLPAPER -> Kind.Wallpaper
        ICON_NAME.matches(name) -> Kind.Icon
        FONT_NAME.matches(name) -> Kind.Font
        FAMILY_NAME.matches(name) -> Kind.FamilyWeight
        else -> null
    }

    /** A safe file name for sharing [themeName]: letters, digits, space, dash and underscore. */
    fun fileName(themeName: String): String =
        themeName.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().ifEmpty { "theme" }.take(40) + ".$EXTENSION"

    // ---- Zip ----

    /** Writes a theme file: [manifest] plus each (entry name, file) of [files] whose name [kind] accepts. */
    fun write(out: OutputStream, manifest: String, files: List<Pair<String, File>>) {
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(MANIFEST))
            zip.write(manifest.toByteArray())
            zip.closeEntry()
            files.filter { (name, file) -> kind(name) != null && kind(name) != Kind.Manifest && file.isFile }
                .distinctBy { it.first }
                .forEach { (name, file) ->
                    zip.putNextEntry(ZipEntry(name))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
        }
    }

    /**
     * Unpacks a theme file into [target] (which should be empty) and returns its manifest text, or
     * null when it is not a theme file or breaks a limit. Unknown entries are skipped.
     */
    fun read(input: InputStream, target: File): String? = runCatching {
        var manifest: String? = null
        var total = 0L
        var count = 0
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (++count > MAX_ENTRIES) return null
                val kind = if (entry.isDirectory) null else kind(entry.name)
                if (kind == null) continue
                val dest = File(target, entry.name)
                dest.parentFile?.mkdirs()
                val written = dest.outputStream().use { copyLimited(zip, it, MAX_ENTRY_BYTES) } ?: return null
                total += written
                if (total > MAX_TOTAL_BYTES) return null
                if (kind == Kind.Manifest) manifest = dest.readText()
            }
        }
        manifest?.takeIf { decodeManifest(it) != null }
    }.getOrNull()

    /** Copies at most [limit] bytes; null when there are more. */
    private fun copyLimited(input: InputStream, out: OutputStream, limit: Long): Long? {
        val buffer = ByteArray(64 * 1024)
        var copied = 0L
        while (true) {
            val n = input.read(buffer)
            if (n < 0) return copied
            copied += n
            if (copied > limit) return null
            out.write(buffer, 0, n)
        }
    }
}
