package com.xuyuanlah.droidlauncher.data

/** A named group of apps. Its [apps] are app keys in the user's order. */
data class Folder(val id: String, val name: String, val apps: List<String>)

/**
 * Pure folder rules, kept free of Android types for JVM unit tests. A folder can sit among the
 * favorites as the key "folder:<id>", next to app keys, so the favorites list stays one list.
 */
object FolderLogic {

    const val FAVORITE_PREFIX = "folder:"

    fun favoriteKey(id: String) = FAVORITE_PREFIX + id

    fun idFromFavorite(key: String): String? = key.takeIf { it.startsWith(FAVORITE_PREFIX) }?.removePrefix(FAVORITE_PREFIX)

    /** Stored as one "id<TAB>name<TAB>key,key" line per folder. App keys never hold a comma or tab. */
    fun encode(folders: List<Folder>): String =
        folders.joinToString("\n") { f -> "${f.id}\t${f.name}\t${f.apps.joinToString(",")}" }

    fun decode(text: String?): List<Folder> =
        text.orEmpty().lineSequence().mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size != 3 || parts[0].isEmpty()) return@mapNotNull null
            Folder(parts[0], parts[1], parts[2].split(',').filter { it.isNotEmpty() }.distinct())
        }.toList()

    /** A folder name made safe to store: one line, no tabs, trimmed, never empty. */
    fun cleanName(name: String): String =
        name.replace(Regex("[\\t\\r\\n]+"), " ").trim().ifEmpty { "Folder" }.take(40)

    fun create(folders: List<Folder>, id: String, name: String, firstApp: String? = null): List<Folder> =
        folders + Folder(id, cleanName(name), listOfNotNull(firstApp))

    fun rename(folders: List<Folder>, id: String, name: String): List<Folder> =
        folders.map { if (it.id == id) it.copy(name = cleanName(name)) else it }

    fun delete(folders: List<Folder>, id: String): List<Folder> = folders.filterNot { it.id == id }

    fun setApp(folders: List<Folder>, id: String, app: String, inside: Boolean): List<Folder> = folders.map { f ->
        when {
            f.id != id -> f
            inside && app !in f.apps -> f.copy(apps = f.apps + app)
            !inside -> f.copy(apps = f.apps - app)
            else -> f
        }
    }

    /** A new id that no folder uses yet. */
    fun newId(folders: List<Folder>, seed: Long): String {
        var n = seed
        while (folders.any { it.id == "f$n" }) n++
        return "f$n"
    }
}
