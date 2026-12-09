package com.xuyuanlah.droidlauncher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Every part of the home screen can be switched off; this is the list of them, in default order. */
enum class HomeElement(val label: String) {
    Clock("Clock"),
    Date("Date"),
    Weather("Weather"),
    NextEvent("Next event"),
    Notification("Notification preview"),
    Favorites("Favorite apps"),
}

data class HomeSettings(
    val visible: Set<HomeElement> = HomeElement.entries.toSet(),
    val use24Hour: Boolean = true,
    val favorites: List<String> = emptyList(),
)

/**
 * User settings in Preferences DataStore. Fonts, background, icons and layout order land here next;
 * per-app metadata (renames, hidden apps, icon overrides) moves to Room when those features arrive.
 */
class SettingsRepository(private val context: Context) {

    private fun visibleKey(element: HomeElement) = booleanPreferencesKey("show_${element.name}")
    private val use24HourKey = booleanPreferencesKey("use_24_hour")
    private val favoritesKey = stringPreferencesKey("favorites")

    val settings: Flow<HomeSettings> = context.dataStore.data.map { prefs ->
        HomeSettings(
            visible = HomeElement.entries.filter { prefs[visibleKey(it)] ?: true }.toSet(),
            use24Hour = prefs[use24HourKey] ?: true,
            favorites = prefs[favoritesKey]?.split(SEPARATOR)?.filter { it.isNotEmpty() } ?: emptyList(),
        )
    }

    suspend fun setVisible(element: HomeElement, visible: Boolean) {
        context.dataStore.edit { it[visibleKey(element)] = visible }
    }

    suspend fun setUse24Hour(value: Boolean) {
        context.dataStore.edit { it[use24HourKey] = value }
    }

    suspend fun toggleFavorite(key: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[favoritesKey]?.split(SEPARATOR)?.filter { it.isNotEmpty() } ?: emptyList()
            prefs[favoritesKey] = AppListLogic.toggleFavorite(current, key).joinToString(SEPARATOR)
        }
    }

    private companion object {
        // Keys hold '/', '.', '#' and digits, never a newline.
        const val SEPARATOR = "\n"
    }
}
