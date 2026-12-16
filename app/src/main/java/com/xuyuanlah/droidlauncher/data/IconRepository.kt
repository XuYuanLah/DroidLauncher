package com.xuyuanlah.droidlauncher.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/** An installed icon pack. */
data class IconPack(val packageName: String, val label: String)

/**
 * App icons in the user's chosen style: system, monochrome (the adaptive icon's themed layer), from
 * an icon pack, or a picture the user picked for one app. Results are cached in memory.
 */
class IconRepository(private val context: Context) {

    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val pm = context.packageManager
    private val cache = ConcurrentHashMap<String, Bitmap>()
    private val customDir = File(context.filesDir, "icons")

    /** Icon pack package to its component-to-drawable map, read once per pack. */
    private val packMaps = ConcurrentHashMap<String, Map<String, String>>()

    fun invalidate(packageName: String) {
        cache.keys.removeAll { it.startsWith("$packageName/") }
    }

    fun invalidateAll() {
        cache.clear()
        packMaps.clear()
    }

    /**
     * Icon for [app] at [sizePx]. Order: the user's own picture, then the chosen style; a pack
     * without an entry for the app, or an app without a monochrome layer, falls back gracefully.
     */
    suspend fun icon(app: AppEntry, sizePx: Int, style: IconStyle, tint: Int, pack: String?): Bitmap? =
        withContext(Dispatchers.IO) {
            if (style == IconStyle.None) return@withContext null
            val key = "${app.key}@$sizePx/${style.name}/$tint/$pack"
            cache[key]?.let { return@withContext it }
            val bitmap = custom(app, sizePx) ?: when (style) {
                IconStyle.Pack -> pack?.let { fromPack(app, it, sizePx) } ?: system(app, sizePx)
                IconStyle.Themed -> themed(app, sizePx, tint)
                else -> system(app, sizePx)
            }
            bitmap?.also { cache[key] = it }
        }

    private fun activityIcon(app: AppEntry): Drawable? = launcherApps.resolveActivity(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(app.component),
        app.user,
    )?.getIcon(0)

    private fun badged(drawable: Drawable, app: AppEntry): Drawable = pm.getUserBadgedIcon(drawable, app.user)

    private fun system(app: AppEntry, sizePx: Int): Bitmap? {
        val icon = activityIcon(app) ?: return null
        return badged(icon, app).toBitmap(sizePx, sizePx)
    }

    /**
     * The adaptive icon's monochrome layer in [tint]. Its layer is 108dp with the visible part in the
     * middle 72dp, so it is drawn half a size larger and centered. Apps without one get a grey icon.
     */
    private fun themed(app: AppEntry, sizePx: Int, tint: Int): Bitmap? {
        val icon = activityIcon(app) ?: return null
        val mono = (icon as? AdaptiveIconDrawable)?.monochrome?.mutate()
        val bitmap = createBitmap(sizePx, sizePx)
        val canvas = Canvas(bitmap)
        if (mono != null) {
            val inset = sizePx / 4
            mono.setBounds(-inset, -inset, sizePx + inset, sizePx + inset)
            mono.setTint(tint)
            mono.draw(canvas)
        } else {
            val grey = icon.mutate()
            grey.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
            grey.setBounds(0, 0, sizePx, sizePx)
            grey.draw(canvas)
        }
        return badged(BitmapDrawable(context.resources, bitmap), app).toBitmap(sizePx, sizePx)
    }

    // ---- Icon packs ----

    fun installedPacks(): List<IconPack> = IconPackLogic.PACK_ACTIONS
        .flatMap { action -> pm.queryIntentActivities(Intent(action), PackageManager.ResolveInfoFlags.of(0L)) }
        .map { it.activityInfo.applicationInfo }
        .distinctBy { it.packageName }
        .map { IconPack(it.packageName, pm.getApplicationLabel(it).toString()) }
        .sortedBy { it.label.lowercase() }

    private fun fromPack(app: AppEntry, pack: String, sizePx: Int): Bitmap? {
        val res = runCatching { pm.getResourcesForApplication(pack) }.getOrNull() ?: return null
        val map = packMaps.getOrPut(pack) { readAppFilter(res, pack) }
        val name = map[IconPackLogic.key(app.component.packageName, app.component.className)] ?: return null
        val drawable = drawable(res, pack, name) ?: return null
        return badged(drawable, app).toBitmap(sizePx, sizePx)
    }

    // Icon packs are found by name; there is no other way to read another app's resources.
    @SuppressLint("DiscouragedApi")
    private fun drawable(res: Resources, pack: String, name: String): Drawable? {
        val id = res.getIdentifier(name, "drawable", pack)
        if (id == 0) return null
        return runCatching { res.getDrawable(id, null) }.getOrNull()
    }

    /** Reads appfilter.xml from the pack's res/xml, or from its assets as some packs ship it. */
    @SuppressLint("DiscouragedApi")
    private fun readAppFilter(res: Resources, pack: String): Map<String, String> {
        val result = HashMap<String, String>()
        fun collect(parser: XmlPullParser) {
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType != XmlPullParser.START_TAG || parser.name != "item") continue
                val component = parser.getAttributeValue(null, "component")?.let(IconPackLogic::component) ?: continue
                val drawable = parser.getAttributeValue(null, "drawable") ?: continue
                result.putIfAbsent(component, drawable)
            }
        }
        runCatching {
            val id = res.getIdentifier("appfilter", "xml", pack)
            if (id != 0) {
                val parser = res.getXml(id)
                try {
                    collect(parser)
                } finally {
                    parser.close()
                }
            } else {
                res.assets.open("appfilter.xml").use { stream ->
                    val parser = android.util.Xml.newPullParser()
                    parser.setInput(stream, null)
                    collect(parser)
                }
            }
        }
        return result
    }

    /** Every icon name an installed pack maps to an app, for browsing and searching the pack. */
    suspend fun packIconNames(pack: String): List<String> = withContext(Dispatchers.IO) {
        val res = runCatching { pm.getResourcesForApplication(pack) }.getOrNull() ?: return@withContext emptyList()
        packMaps.getOrPut(pack) { readAppFilter(res, pack) }.values.distinct().sorted()
    }

    /** One icon from a pack by its drawable name. */
    suspend fun packIcon(pack: String, name: String, sizePx: Int): Bitmap? = withContext(Dispatchers.IO) {
        val key = "pack:$pack/$name@$sizePx"
        cache[key]?.let { return@withContext it }
        val res = runCatching { pm.getResourcesForApplication(pack) }.getOrNull() ?: return@withContext null
        drawable(res, pack, name)?.toBitmap(sizePx, sizePx)?.also { cache[key] = it }
    }

    /** Uses one icon from a pack as [app]'s own icon, whatever icon style is chosen. */
    suspend fun setCustomFromPack(app: AppEntry, pack: String, name: String): Boolean = withContext(Dispatchers.IO) {
        val bitmap = packIcon(pack, name, 256) ?: return@withContext false
        saveCustom(app, bitmap)
    }

    private fun saveCustom(app: AppEntry, bitmap: Bitmap): Boolean = runCatching {
        customDir.mkdirs()
        customFile(app).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        invalidate(app.component.packageName)
        true
    }.getOrDefault(false)

    // ---- The user's own picture for one app ----

    private fun customFile(app: AppEntry): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(app.key.toByteArray())
        return File(customDir, digest.joinToString("") { "%02x".format(it) }.take(32) + ".png")
    }

    fun hasCustom(app: AppEntry): Boolean = customFile(app).isFile

    private fun custom(app: AppEntry, sizePx: Int): Bitmap? {
        val file = customFile(app)
        if (!file.isFile) return null
        val bitmap = runCatching { BitmapFactory.decodeFile(file.path) }.getOrNull() ?: return null
        return Bitmap.createScaledBitmap(bitmap, sizePx, sizePx, true)
    }

    /** Stores a picked image as [app]'s icon, center-cropped to a square. */
    suspend fun setCustom(app: AppEntry, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            val picked = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val longest = maxOf(info.size.width, info.size.height)
                if (longest > 512) {
                    val scale = 512f / longest
                    decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            val side = minOf(picked.width, picked.height)
            val square = Bitmap.createBitmap(picked, (picked.width - side) / 2, (picked.height - side) / 2, side, side)
            saveCustom(app, square)
        }.getOrDefault(false)
    }

    fun clearCustom(app: AppEntry) {
        customFile(app).delete()
        invalidate(app.component.packageName)
    }

    // ---- Per-theme icons ----
    // The live icons folder is what the home screen draws. Saving a theme copies it to the theme's own
    // folder; applying the theme copies that folder back, so each theme keeps its own per-app icons.

    private fun themeDir(themeId: String) = File(File(context.filesDir, "themes"), "$themeId-icons")

    /** Where a saved theme keeps its per-app icons; the folder may not exist. Used by theme files. */
    fun themeIconFolder(themeId: String): File = themeDir(themeId)

    /** Keeps a copy of every per-app icon with a saved theme (an empty folder when there are none). */
    suspend fun saveForTheme(themeId: String) = withContext(Dispatchers.IO) {
        val target = themeDir(themeId)
        target.deleteRecursively()
        target.mkdirs()
        customDir.listFiles()?.filter { it.isFile }?.forEach { it.copyTo(File(target, it.name), overwrite = true) }
    }

    /**
     * Makes a saved theme's per-app icons the live ones. Returns false, changing nothing, for a
     * theme saved before themes kept icons: those leave the current icons as they are.
     */
    suspend fun restoreFromTheme(themeId: String): Boolean = withContext(Dispatchers.IO) {
        val source = themeDir(themeId)
        if (!source.isDirectory) return@withContext false
        customDir.deleteRecursively()
        customDir.mkdirs()
        source.listFiles()?.filter { it.isFile }?.forEach { it.copyTo(File(customDir, it.name), overwrite = true) }
        cache.clear()
        true
    }

    /** How many per-app icons a saved theme keeps, or null when it keeps none of its own. */
    fun themeIconCount(themeId: String): Int? = themeDir(themeId).takeIf { it.isDirectory }?.listFiles()?.size

    suspend fun deleteForTheme(themeId: String) = withContext(Dispatchers.IO) { themeDir(themeId).deleteRecursively() }
}
