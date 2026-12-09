package com.xuyuanlah.droidlauncher.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xuyuanlah.droidlauncher.data.AppEntry
import com.xuyuanlah.droidlauncher.data.AppRepository
import com.xuyuanlah.droidlauncher.data.HomeElement
import com.xuyuanlah.droidlauncher.data.HomeSettings
import com.xuyuanlah.droidlauncher.data.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the list area under the info lines shows. */
enum class ListMode { Favorites, AllApps }

/**
 * Info lines that come from other sources. Each is null until its source is built and the user turns it on,
 * and a null line is not drawn, so the home screen never shows placeholder data.
 */
data class InfoLines(
    val weather: WeatherInfo? = null,
    val nextEvent: EventInfo? = null,
    val notification: NotificationInfo? = null,
)

data class WeatherInfo(val temperature: String, val condition: String)
data class EventInfo(val title: String, val time: String)
data class NotificationInfo(val app: String, val age: String, val sender: String, val text: String)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    val appRepository = AppRepository(application)
    private val settingsRepository = SettingsRepository(application)

    val apps: StateFlow<List<AppEntry>> = appRepository.apps()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val settings: StateFlow<HomeSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, HomeSettings())

    // Weather (Open-Meteo), calendar (CalendarContract) and notification (NotificationListenerService)
    // sources plug in here in follow-up PRs.
    val info: StateFlow<InfoLines> = MutableStateFlow(InfoLines()).asStateFlow()

    private val _mode = MutableStateFlow(ListMode.Favorites)
    val mode: StateFlow<ListMode> = _mode.asStateFlow()

    fun setMode(mode: ListMode) {
        _mode.value = mode
    }

    fun launch(app: AppEntry) {
        appRepository.launch(app)
        _mode.value = ListMode.Favorites
    }

    fun toggleFavorite(app: AppEntry) {
        viewModelScope.launch { settingsRepository.toggleFavorite(app.key) }
    }

    fun setVisible(element: HomeElement, visible: Boolean) {
        viewModelScope.launch { settingsRepository.setVisible(element, visible) }
    }

    fun setUse24Hour(value: Boolean) {
        viewModelScope.launch { settingsRepository.setUse24Hour(value) }
    }
}
