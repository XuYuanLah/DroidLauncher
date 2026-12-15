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
 */
class FontRepository(private val context: Context) {

    private val dir = File(context.filesDir, "fonts")
    private val cache = ConcurrentHashMap<String, Typeface>()

    /** File names of imported fonts, sorted. */
    fun imported(): List<String> = dir.listFiles()?.map { it.name }?.sorted().orEmpty()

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

    fun delete(id: String) {
        File(dir, id.removePrefix(FontIds.FILE_PREFIX)).delete()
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
