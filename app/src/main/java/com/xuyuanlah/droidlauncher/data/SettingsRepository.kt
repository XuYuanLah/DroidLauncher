package com.xuyuanlah.droidlauncher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class HomeSettings(
    val visible: Set<HomeElement> = HomeElement.entries.filter { it.onByDefault }.toSet(),
    val use24Hour: Boolean = true,
    val favorites: List<String> = emptyList(),
    /** Notification preview shows sender and message; off shows the app name only. */
    val notificationContent: Boolean = true,
    val weatherFahrenheit: Boolean = false,
    /** Fixed place for the weather line; null uses the phone's coarse location. */
    val weatherCity: City? = null,
    /** App key to the label the user gave it. */
    val renames: Map<String, String> = emptyMap(),
    /** Keys of apps left out of the A-Z list and search. */
    val hidden: Set<String> = emptySet(),
    val style: Style = Style(),
    /** App key to how many times it was opened from the launcher, for the most-used sort. */
    val launchCounts: Map<String, Int> = emptyMap(),
    /** Packages whose notifications never show in the preview. */
    val notificationBlocked: Set<String> = emptySet(),
    /** The first-run welcome card was dismissed. */
    val onboarded: Boolean = false,
    val folders: List<Folder> = emptyList(),
    val themes: List<SavedTheme> = emptyList(),
    /** The saved theme applied last, whose per-app icons are the live ones; null when none is. */
    val activeTheme: String? = null,
    /** Screen time nudges: a short pause before opening an app in [distracting]. */
    val nudges: Boolean = false,
    /** Keys of apps marked as distracting. */
    val distracting: Set<String> = emptySet(),
    /** How long the pause lasts before "Open" can be tapped, in seconds. */
    val nudgeSeconds: Int = DEFAULT_NUDGE_SECONDS,
    /** The home screen's widget (an AppWidget id), or null for none. */
    val widgetId: Int? = null,
    /** Widget height in dp. */
    val widgetHeight: Int = DEFAULT_WIDGET_HEIGHT,
    /** The widgets designed in the launcher, with their places on the widget grid. */
    val customWidgets: List<CustomWidget> = emptyList(),
) {
    companion object {
        const val DEFAULT_NUDGE_SECONDS = 5
        val NUDGE_SECONDS = 1..15
        const val DEFAULT_WIDGET_HEIGHT = 180
        val WIDGET_HEIGHTS = 80..480
    }
}

/**
 * User settings in Preferences DataStore. Fonts, background, icons and layout order land here next;
 * per-app metadata (renames, hidden apps, icon overrides) moves to Room when those features arrive.
 */
class SettingsRepository(private val context: Context) {

    private fun visibleKey(element: HomeElement) = booleanPreferencesKey("show_${element.name}")
    private val use24HourKey = booleanPreferencesKey("use_24_hour")
    private val favoritesKey = stringPreferencesKey("favorites")
    private val notificationContentKey = booleanPreferencesKey("notification_content")
    private val styleKey = stringPreferencesKey("style")
    private val launchCountsKey = stringPreferencesKey("launch_counts")
    private val notificationBlockedKey = stringPreferencesKey("notification_blocked")
    private val onboardedKey = booleanPreferencesKey("onboarded")
    private val foldersKey = stringPreferencesKey("folders")
    private val themesKey = stringPreferencesKey("themes")
    private val activeThemeKey = stringPreferencesKey("active_theme")
    private val renamesKey = stringPreferencesKey("renames")
    private val hiddenKey = stringPreferencesKey("hidden")
    private val weatherFahrenheitKey = booleanPreferencesKey("weather_fahrenheit")
    private val cityNameKey = stringPreferencesKey("weather_city_name")
    private val cityLatKey = doublePreferencesKey("weather_city_lat")
    private val cityLonKey = doublePreferencesKey("weather_city_lon")
    private val nudgesKey = booleanPreferencesKey("nudges")
    private val distractingKey = stringPreferencesKey("distracting")
    private val nudgeSecondsKey = intPreferencesKey("nudge_seconds")
    private val widgetIdKey = intPreferencesKey("widget_id")
    private val widgetHeightKey = intPreferencesKey("widget_height")
    private val customWidgetsKey = stringPreferencesKey("custom_widgets")

    val settings: Flow<HomeSettings> = context.dataStore.data.map { prefs ->
        HomeSettings(
            visible = HomeElement.entries.filter { prefs[visibleKey(it)] ?: it.onByDefault }.toSet(),
            use24Hour = prefs[use24HourKey] ?: true,
            favorites = prefs[favoritesKey].splitKeys(),
            renames = AppListLogic.decodeRenames(prefs[renamesKey]),
            hidden = prefs[hiddenKey].splitKeys().toSet(),
            style = StyleCodec.decode(prefs[styleKey]),
            launchCounts = AppListLogic.decodeCounts(prefs[launchCountsKey]),
            notificationBlocked = prefs[notificationBlockedKey].splitKeys().toSet(),
            onboarded = prefs[onboardedKey] ?: false,
            folders = FolderLogic.decode(prefs[foldersKey]),
            themes = ThemeLogic.decode(prefs[themesKey]),
            activeTheme = prefs[activeThemeKey],
            notificationContent = prefs[notificationContentKey] ?: true,
            nudges = prefs[nudgesKey] ?: false,
            distracting = prefs[distractingKey].splitKeys().toSet(),
            nudgeSeconds = (prefs[nudgeSecondsKey] ?: HomeSettings.DEFAULT_NUDGE_SECONDS).coerceIn(HomeSettings.NUDGE_SECONDS),
            widgetId = prefs[widgetIdKey],
            widgetHeight = (prefs[widgetHeightKey] ?: HomeSettings.DEFAULT_WIDGET_HEIGHT).coerceIn(HomeSettings.WIDGET_HEIGHTS),
            customWidgets = CustomWidgetLogic.decode(prefs[customWidgetsKey]),
            weatherFahrenheit = prefs[weatherFahrenheitKey] ?: false,
            weatherCity = prefs[cityNameKey]?.let { name ->
                val lat = prefs[cityLatKey]
                val lon = prefs[cityLonKey]
                if (lat != null && lon != null) City(name, lat, lon) else null
            },
        )
    }

    suspend fun setVisible(element: HomeElement, visible: Boolean) {
        context.dataStore.edit { it[visibleKey(element)] = visible }
    }

    suspend fun setNudges(on: Boolean) {
        context.dataStore.edit { it[nudgesKey] = on }
    }

    suspend fun setNudgeSeconds(seconds: Int) {
        context.dataStore.edit { it[nudgeSecondsKey] = seconds.coerceIn(HomeSettings.NUDGE_SECONDS) }
    }

    suspend fun setDistracting(key: String, distracting: Boolean) {
        context.dataStore.edit { prefs ->
            val current = prefs[distractingKey].splitKeys()
            prefs[distractingKey] = (if (distracting) current + key else current - key).distinct().joinToString(SEPARATOR)
        }
    }

    /** Sets the widget id (null removes it) and returns the one it replaces. */
    suspend fun setWidget(id: Int?): Int? {
        var old: Int? = null
        context.dataStore.edit { prefs ->
            old = prefs[widgetIdKey]
            if (id == null) prefs.remove(widgetIdKey) else prefs[widgetIdKey] = id
        }
        return old
    }

    suspend fun setWidgetHeight(dp: Int) {
        context.dataStore.edit { it[widgetHeightKey] = dp.coerceIn(HomeSettings.WIDGET_HEIGHTS) }
    }

    /** Applies [change] to the custom widgets in one edit. */
    suspend fun updateCustomWidgets(change: (List<CustomWidget>) -> List<CustomWidget>) {
        context.dataStore.edit { prefs ->
            prefs[customWidgetsKey] = CustomWidgetLogic.encode(change(CustomWidgetLogic.decode(prefs[customWidgetsKey])))
        }
    }

    suspend fun setUse24Hour(value: Boolean) {
        context.dataStore.edit { it[use24HourKey] = value }
    }

    suspend fun setNotificationContent(value: Boolean) {
        context.dataStore.edit { it[notificationContentKey] = value }
    }

    suspend fun setWeatherFahrenheit(value: Boolean) {
        context.dataStore.edit { it[weatherFahrenheitKey] = value }
    }

    suspend fun setWeatherCity(city: City?) {
        context.dataStore.edit { prefs ->
            if (city == null) {
                prefs.remove(cityNameKey)
                prefs.remove(cityLatKey)
                prefs.remove(cityLonKey)
            } else {
                prefs[cityNameKey] = city.name
                prefs[cityLatKey] = city.latitude
                prefs[cityLonKey] = city.longitude
            }
        }
    }

    suspend fun toggleFavorite(key: String) {
        context.dataStore.edit { prefs ->
            val slots = StyleCodec.decode(prefs[styleKey]).favoriteSlots
            prefs[favoritesKey] = AppListLogic.toggleFavorite(prefs[favoritesKey].splitKeys(), key, slots)
                .joinToString(SEPARATOR)
        }
    }

    suspend fun countLaunch(key: String) {
        context.dataStore.edit { prefs ->
            val counts = AppListLogic.decodeCounts(prefs[launchCountsKey]).toMutableMap()
            counts[key] = (counts[key] ?: 0) + 1
            prefs[launchCountsKey] = AppListLogic.encodeCounts(counts)
        }
    }

    suspend fun setNotificationBlocked(packageName: String, blocked: Boolean) {
        context.dataStore.edit { prefs ->
            val current = prefs[notificationBlockedKey].splitKeys()
            prefs[notificationBlockedKey] =
                (if (blocked) current + packageName else current - packageName).distinct().joinToString(SEPARATOR)
        }
    }

    /** Applies [change] to the folders in one edit. */
    suspend fun updateFolders(change: (List<Folder>) -> List<Folder>) {
        context.dataStore.edit { prefs -> prefs[foldersKey] = FolderLogic.encode(change(FolderLogic.decode(prefs[foldersKey]))) }
    }

    /** Deletes a folder and takes it out of the favorites. Its apps stay installed and listed. */
    suspend fun deleteFolder(id: String) {
        context.dataStore.edit { prefs ->
            prefs[foldersKey] = FolderLogic.encode(FolderLogic.delete(FolderLogic.decode(prefs[foldersKey]), id))
            prefs[favoritesKey] = (prefs[favoritesKey].splitKeys() - FolderLogic.favoriteKey(id)).joinToString(SEPARATOR)
        }
    }

    suspend fun updateThemes(change: (List<SavedTheme>) -> List<SavedTheme>) {
        context.dataStore.edit { prefs -> prefs[themesKey] = ThemeLogic.encode(change(ThemeLogic.decode(prefs[themesKey]))) }
    }

    suspend fun setActiveTheme(id: String?) {
        context.dataStore.edit { prefs -> if (id == null) prefs.remove(activeThemeKey) else prefs[activeThemeKey] = id }
    }

    suspend fun setOnboarded() {
        context.dataStore.edit { it[onboardedKey] = true }
    }

    /** Applies [change] to the stored look and layout in one atomic edit. */
    suspend fun updateStyle(change: (Style) -> Style) {
        context.dataStore.edit { prefs -> prefs[styleKey] = StyleCodec.encode(change(StyleCodec.decode(prefs[styleKey]))) }
    }

    suspend fun reorderFavorites(shownInNewOrder: List<String>) {
        context.dataStore.edit { prefs ->
            prefs[favoritesKey] = AppListLogic.reorderFavorites(prefs[favoritesKey].splitKeys(), shownInNewOrder)
                .joinToString(SEPARATOR)
        }
    }

    suspend fun moveFavorite(key: String, delta: Int) {
        context.dataStore.edit { prefs ->
            prefs[favoritesKey] = AppListLogic.moveFavorite(prefs[favoritesKey].splitKeys(), key, delta).joinToString(SEPARATOR)
        }
    }

    /** Sets or, with a blank [label], clears the user's name for an app. */
    suspend fun setRename(key: String, label: String?) {
        context.dataStore.edit { prefs ->
            val renames = AppListLogic.decodeRenames(prefs[renamesKey]).toMutableMap()
            val clean = label?.let(AppListLogic::cleanLabel)
            if (clean == null) renames.remove(key) else renames[key] = clean
            prefs[renamesKey] = AppListLogic.encodeRenames(renames)
        }
    }

    /** Hiding an app also takes it out of the favorites. */
    suspend fun setHidden(key: String, hidden: Boolean) {
        context.dataStore.edit { prefs ->
            val current = prefs[hiddenKey].splitKeys()
            prefs[hiddenKey] = (if (hidden) current + key else current - key).distinct().joinToString(SEPARATOR)
            if (hidden) prefs[favoritesKey] = (prefs[favoritesKey].splitKeys() - key).joinToString(SEPARATOR)
        }
    }

    private fun String?.splitKeys(): List<String> = this?.split(SEPARATOR)?.filter { it.isNotEmpty() } ?: emptyList()

    /** Every setting as a backup file's text. Fonts, the background picture and custom icons are not included. */
    suspend fun export(): String {
        val entries = context.dataStore.data.first().asMap().mapNotNull { (key, value) ->
            val type = when (value) {
                is Boolean -> 'b'
                is String -> 's'
                is Int -> 'i'
                is Long -> 'l'
                is Float -> 'f'
                is Double -> 'd'
                else -> return@mapNotNull null
            }
            BackupCodec.Entry(type, key.name, value.toString())
        }
        return BackupCodec.encode(entries)
    }

    /** Replaces every setting with the backup's. Returns false, changing nothing, when [text] is not a backup. */
    suspend fun restore(text: String): Boolean {
        val entries = BackupCodec.decode(text) ?: return false
        context.dataStore.edit { prefs ->
            prefs.clear()
            entries.forEach { e ->
                when (e.type) {
                    'b' -> prefs[booleanPreferencesKey(e.key)] = e.value.toBoolean()
                    's' -> prefs[stringPreferencesKey(e.key)] = e.value
                    'i' -> prefs[intPreferencesKey(e.key)] = e.value.toInt()
                    'l' -> prefs[longPreferencesKey(e.key)] = e.value.toLong()
                    'f' -> prefs[floatPreferencesKey(e.key)] = e.value.toFloat()
                    'd' -> prefs[doublePreferencesKey(e.key)] = e.value.toDouble()
                }
            }
        }
        return true
    }

    private companion object {
        // Keys hold '/', '.', '#' and digits, never a newline.
        const val SEPARATOR = "\n"
    }
}
