package com.xuyuanlah.droidlauncher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** The picked background image, scaled to the screen and kept in app storage. */
class BackgroundRepository(private val context: Context) {

    private val file = File(context.filesDir, "background.jpg")

    /** Bumped on every save so the home screen reloads the picture. */
    fun version(): Long = if (file.isFile) file.lastModified() else 0L

    suspend fun load(): Bitmap? = withContext(Dispatchers.IO) {
        if (file.isFile) runCatching { BitmapFactory.decodeFile(file.path) }.getOrNull() else null
    }

    private fun themeFile(themeId: String) = File(File(context.filesDir, "themes").apply { mkdirs() }, "$themeId.jpg")

    /** Where a saved theme keeps its picture; the file may not exist. Used by theme files. */
    fun themePicture(themeId: String): File = themeFile(themeId)

    /** Keeps a copy of the current picture with a saved theme, so applying the theme brings it back. */
    suspend fun saveForTheme(themeId: String) = withContext(Dispatchers.IO) {
        if (file.isFile) file.copyTo(themeFile(themeId), overwrite = true) else themeFile(themeId).delete()
    }

    /** Makes a saved theme's picture the current one. Returns false when the theme has none. */
    suspend fun restoreFromTheme(themeId: String): Boolean = withContext(Dispatchers.IO) {
        val saved = themeFile(themeId)
        if (!saved.isFile) return@withContext false
        saved.copyTo(file, overwrite = true)
        true
    }

    suspend fun deleteForTheme(themeId: String) = withContext(Dispatchers.IO) { themeFile(themeId).delete() }

    /** Decodes [uri] no larger than the screen and stores it as JPEG. Returns false on failure. */
    suspend fun save(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val metrics = context.resources.displayMetrics
        val maxSide = maxOf(metrics.widthPixels, metrics.heightPixels).coerceAtLeast(1080)
        runCatching {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val longest = maxOf(info.size.width, info.size.height)
                if (longest > maxSide) {
                    val scale = maxSide.toFloat() / longest
                    decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            true
        }.getOrDefault(false)
    }
}
