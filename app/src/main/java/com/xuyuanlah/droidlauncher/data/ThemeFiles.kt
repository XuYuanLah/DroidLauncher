package com.xuyuanlah.droidlauncher.data

import android.content.Context
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/**
 * Packs a saved theme into a shareable theme file and unpacks one back into a saved theme, with its
 * picture, per-app icons and fonts. The file format itself lives in [ThemeArchive].
 */
class ThemeFiles(
    private val context: Context,
    private val backgrounds: BackgroundRepository,
    private val icons: IconRepository,
    private val fonts: FontRepository,
) {

    /** A theme read from a file and stored; [notes] explain anything that could not come along. */
    data class Imported(val theme: SavedTheme, val notes: List<String>)

    /** Writes [theme] as a theme file to [out]. */
    suspend fun export(theme: SavedTheme, out: OutputStream) = withContext(Dispatchers.IO) {
        val files = mutableListOf<Pair<String, File>>()
        if (theme.style.background == BackgroundKind.Image) {
            files += ThemeArchive.WALLPAPER to backgrounds.themePicture(theme.id)
        }
        icons.themeIconFolder(theme.id).listFiles()?.filter { it.isFile }?.forEach {
            files += ThemeArchive.ICONS + it.name to it
        }
        ThemeArchive.fontNames(theme.style).forEach { name ->
            val font = fonts.file(name)
            if (font.isDirectory) {
                font.listFiles()?.filter { it.isFile }?.forEach { files += "${ThemeArchive.FONTS}$name/${it.name}" to it }
            } else {
                files += ThemeArchive.FONTS + name to font
            }
        }
        ThemeArchive.write(out, ThemeArchive.encodeManifest(theme.name, theme.style), files)
    }

    /** Writes [theme]'s file into the cache folder that the share sheet reads from, and returns it. */
    suspend fun shareFile(theme: SavedTheme): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, SHARE_DIR).apply {
            deleteRecursively()
            mkdirs()
        }
        File(dir, ThemeArchive.fileName(theme.name)).also { file -> file.outputStream().use { export(theme, it) } }
    }

    /**
     * Reads a theme file and stores its picture and icons under [newId]; fonts join the imported
     * fonts. Returns the theme (not yet in the saved list), or null when [input] is not a theme file.
     */
    suspend fun import(input: InputStream, newId: String): Imported? = withContext(Dispatchers.IO) {
        val work = File(context.cacheDir, "theme-import/${System.nanoTime()}").apply { mkdirs() }
        try {
            val manifest = ThemeArchive.read(input, work)?.let(ThemeArchive::decodeManifest) ?: return@withContext null
            val notes = mutableListOf<String>()

            File(work, ThemeArchive.FONTS).listFiles()?.forEach { fonts.adopt(it) }
            val wanted = ThemeArchive.fontNames(manifest.style)
            var style = ThemeArchive.dropMissingFonts(manifest.style) { fonts.file(it).exists() }
            val lost = wanted.filterNot { fonts.file(it).exists() }
            if (lost.isNotEmpty()) {
                notes += "Not included, so the system font stands in: " + lost.joinToString { FontIds.displayName(FontIds.fileId(it)) }
            }

            val picture = File(work, ThemeArchive.WALLPAPER)
            if (picture.isFile && isImage(picture)) {
                picture.copyTo(backgrounds.themePicture(newId), overwrite = true)
            } else if (style.background == BackgroundKind.Image) {
                style = style.copy(background = BackgroundKind.Wallpaper)
                notes += "The picture was missing, so it uses your wallpaper."
            }

            val iconFiles = File(work, ThemeArchive.ICONS).listFiles()?.filter { it.isFile && isImage(it) }.orEmpty()
            if (iconFiles.isNotEmpty()) {
                val target = icons.themeIconFolder(newId)
                target.deleteRecursively()
                target.mkdirs()
                iconFiles.forEach { it.copyTo(File(target, it.name), overwrite = true) }
            }

            if (style.iconStyle == IconStyle.Pack && icons.installedPacks().none { it.packageName == style.iconPack }) {
                notes += "Its icon pack (${style.iconPack}) isn't installed, so system icons show instead."
            }
            Imported(SavedTheme(newId, manifest.name, style), notes)
        } finally {
            work.deleteRecursively()
        }
    }

    private fun isImage(file: File): Boolean {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        return bounds.outWidth > 0 && bounds.outHeight > 0
    }

    companion object {
        /** Cache subfolder shared through the FileProvider (see res/xml/file_paths.xml). */
        const val SHARE_DIR = "shared"
    }
}
