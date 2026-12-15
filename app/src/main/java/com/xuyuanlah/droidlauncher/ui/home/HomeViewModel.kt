package com.xuyuanlah.droidlauncher.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xuyuanlah.droidlauncher.data.AppEntry
import com.xuyuanlah.droidlauncher.data.AppRepository
import com.xuyuanlah.droidlauncher.data.CalendarRepository
import com.xuyuanlah.droidlauncher.data.EventInfo
import com.xuyuanlah.droidlauncher.data.HomeElement
import com.xuyuanlah.droidlauncher.data.HomeSettings
import com.xuyuanlah.droidlauncher.data.InfoLines
import com.xuyuanlah.droidlauncher.data.NotificationInfo
import com.xuyuanlah.droidlauncher.data.SettingsRepository
import com.xuyuanlah.droidlauncher.notifications.NotificationPreviewService
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the list area under the info lines shows. */
enum class ListMode { Favorites, AllApps }

/** Which runtime grants the info lines have, for the prompts in settings. */
data class Grants(val calendar: Boolean = false, val notifications: Boolean = false)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    val appRepository = AppRepository(application)
    private val settingsRepository = SettingsRepository(application)
    private val calendarRepository = CalendarRepository(application)

    val apps: StateFlow<List<AppEntry>> = appRepository.apps()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val settings: StateFlow<HomeSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, HomeSettings())

    private val refreshes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private val _grants = MutableStateFlow(Grants())
    val grants: StateFlow<Grants> = _grants.asStateFlow()

    /** The calendar is read only while the next event line is turned on. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val nextEvent = settings
        .map { HomeElement.NextEvent in it.visible }
        .distinctUntilChanged()
        .flatMapLatest { on -> if (on) calendarRepository.nextEvent(refreshes) else flowOf(null) }

    // Weather (Open-Meteo) plugs in here in a follow-up PR.
    val info: StateFlow<InfoLines> = combine(nextEvent, NotificationPreviewService.preview, settings) { event, note, s ->
        InfoLines(
            nextEvent = event,
            notification = note?.takeIf { HomeElement.Notification in s.visible },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InfoLines())

    private val _mode = MutableStateFlow(ListMode.Favorites)
    val mode: StateFlow<ListMode> = _mode.asStateFlow()

    /** Call when the home screen comes back: permissions may have changed in system settings. */
    fun refresh() {
        val app = getApplication<Application>()
        _grants.value = Grants(
            calendar = calendarRepository.hasPermission(),
            notifications = NotificationPreviewService.isAccessGranted(app),
        )
        refreshes.tryEmit(Unit)
    }

    fun setMode(mode: ListMode) {
        _mode.value = mode
    }

    fun launch(app: AppEntry) {
        appRepository.launch(app)
        _mode.value = ListMode.Favorites
    }

    fun openEvent(event: EventInfo) = calendarRepository.open(event)

    fun openNotification(info: NotificationInfo) = NotificationPreviewService.open(getApplication(), info)

    fun dismissNotification(info: NotificationInfo) = NotificationPreviewService.dismiss(info)

    fun toggleFavorite(app: AppEntry) {
        viewModelScope.launch { settingsRepository.toggleFavorite(app.key) }
    }

    fun setVisible(element: HomeElement, visible: Boolean) {
        viewModelScope.launch { settingsRepository.setVisible(element, visible) }
    }

    fun setUse24Hour(value: Boolean) {
        viewModelScope.launch { settingsRepository.setUse24Hour(value) }
    }

    fun setNotificationContent(value: Boolean) {
        viewModelScope.launch { settingsRepository.setNotificationContent(value) }
    }
}
