package com.xuyuanlah.droidlauncher.data

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Loads fonts by id: bundled ones from assets/fonts, imported ones from app storage. Imported files
 * are copied in through the system file picker, so the launcher needs no storage permission.
 * A family downloaded from Google Fonts is a folder ("Inter.gf") with one file per weight; it is
 * listed and picked like an imported file.
 */
class FontRepository(private val context: Context) {

    private val dir = File(context.filesDir, "fonts")
    private val cache = ConcurrentHashMap<String, Typeface>()

    /** File names of imported fonts and folder names of downloaded families, sorted by name. */
    fun imported(): List<String> = dir.listFiles()
        ?.filter { it.isFile || (it.isDirectory && it.name.endsWith(GoogleFontsLogic.FAMILY_SUFFIX)) }
        ?.map { it.name }
        ?.sortedBy { it.lowercase() }
        .orEmpty()

    /** True when [family] from Google Fonts is downloaded. */
    fun hasFamily(family: String): Boolean = File(dir, GoogleFontsLogic.folderName(family)).isDirectory

    /**
     * Moves downloaded weight files (weight to file) into place as one family, replacing an older
     * download of it. Returns the font id.
     */
    fun installFamily(family: String, files: Map<Int, File>): String {
        val name = GoogleFontsLogic.folderName(family)
        val target = File(dir, name)
        target.deleteRecursively()
        target.mkdirs()
        files.forEach { (weight, file) ->
            val dest = File(target, GoogleFontsLogic.weightFile(weight))
            if (!file.renameTo(dest)) file.copyTo(dest, overwrite = true)
        }
        val id = FontIds.fileId(name)
        cache.keys.removeAll { it.startsWith("$id@") }
        return id
    }

    /**
     * Typeface for a bundled or imported [id] at [weight]; null for system families (Compose has
     * those built in) or a font that is gone. Variable fonts get the weight through their wght axis.
     */
    fun typeface(id: String, weight: Int): Typeface? {
        val key = "$id@$weight"
        cache[key]?.let { return it }
        val builder = when {
            id.startsWith("bundled:") -> Typeface.Builder(context.assets, "fonts/${id.removePrefix("bundled:")}.ttf")
            id.startsWith(FontIds.FILE_PREFIX) -> {
                val file = File(dir, id.removePrefix(FontIds.FILE_PREFIX))
                if (file.isDirectory) return familyTypeface(file, weight)?.also { cache[key] = it }
                if (!file.isFile) return null
                Typeface.Builder(file)
            }
            else -> return null
        }
        val typeface = runCatching {
            builder.setWeight(weight).setFontVariationSettings("'wght' $weight").build()
        }.getOrNull() ?: return null
        cache[key] = typeface
        return typeface
    }

    /**
     * A downloaded family's file closest to [weight]. Each file is a real cut, so no axis is set; it is
     * tagged with the asked weight so Android does not fake bold on top of an already heavy cut.
     */
    private fun familyTypeface(folder: File, weight: Int): Typeface? {
        val files = folder.listFiles()?.mapNotNull { f -> f.nameWithoutExtension.toIntOrNull()?.let { it to f } }?.toMap()
            ?: return null
        val nearest = GoogleFontsLogic.nearestWeight(files.keys.toList(), weight) ?: return null
        return runCatching { Typeface.Builder(files.getValue(nearest)).setWeight(weight).build() }.getOrNull()
    }

    /** Copies a picked .ttf or .otf into app storage. Returns its font id, or null if it is not a usable font. */
    suspend fun import(uri: Uri): String? = withContext(Dispatchers.IO) {
        val name = displayName(uri)?.let(::safeName) ?: "font-${System.currentTimeMillis()}.ttf"
        dir.mkdirs()
        val target = File(dir, name)
        val copied = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } }
        }.getOrNull()
        val valid = copied != null && runCatching { Typeface.Builder(target).build() }.getOrNull() != null
        if (!valid) {
            target.delete()
            return@withContext null
        }
        cache.keys.removeAll { it.startsWith(FontIds.fileId(name) + "@") }
        FontIds.fileId(name)
    }

    /** The file (or downloaded family folder) of an imported font [name], as in its id after "file:". */
    fun file(name: String): File = File(dir, name)

    /**
     * Takes in a font that came with a theme file: [source] is a font file or a family folder. A font
     * already here under that name is kept as it is. Returns true when the font is usable afterwards.
     */
    fun adopt(source: File): Boolean {
        val target = File(dir, source.name)
        if (target.exists()) return true
        dir.mkdirs()
        val ok = runCatching {
            if (source.isDirectory) {
                target.mkdirs()
                source.listFiles()?.filter { it.isFile }?.forEach { f ->
                    val dest = File(target, f.name)
                    f.copyTo(dest, overwrite = true)
                    if (runCatching { Typeface.Builder(dest).build() }.getOrNull() == null) dest.delete()
                }
                target.listFiles()?.isNotEmpty() == true
            } else {
                source.copyTo(target, overwrite = true)
                Typeface.Builder(target).build() != null
            }
        }.getOrDefault(false)
        if (!ok) target.deleteRecursively()
        cache.keys.removeAll { it.startsWith(FontIds.fileId(source.name) + "@") }
        return ok
    }

    fun delete(id: String) {
        File(dir, id.removePrefix(FontIds.FILE_PREFIX)).deleteRecursively()
        cache.keys.removeAll { it.startsWith("$id@") }
    }

    private fun displayName(uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }

    /** Keeps letters, digits, dot, dash and underscore; ensures a font extension. */
    private fun safeName(raw: String): String {
        val cleaned = raw.replace(Regex("[^A-Za-z0-9._-]"), "_").trimStart('.').take(80)
        val lower = cleaned.lowercase()
        return if (lower.endsWith(".ttf") || lower.endsWith(".otf")) cleaned else "$cleaned.ttf"
    }
}
