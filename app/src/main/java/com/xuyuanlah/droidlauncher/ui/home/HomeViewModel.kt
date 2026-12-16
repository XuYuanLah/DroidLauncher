package com.xuyuanlah.droidlauncher.ui.home

import android.app.Application
import android.app.SearchManager
import android.content.ClipData
import android.content.ClipboardManager
import android.provider.AlarmClock
import android.widget.Toast
import com.xuyuanlah.droidlauncher.data.QuickAction
import com.xuyuanlah.droidlauncher.data.QuickActionLogic
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.content.FileProvider
import com.xuyuanlah.droidlauncher.data.BuiltInTheme
import com.xuyuanlah.droidlauncher.data.ThemeArchive
import com.xuyuanlah.droidlauncher.data.ThemeFiles
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xuyuanlah.droidlauncher.data.AppEntry
import com.xuyuanlah.droidlauncher.data.AppListLogic
import com.xuyuanlah.droidlauncher.data.AppRepository
import com.xuyuanlah.droidlauncher.data.AppSort
import com.xuyuanlah.droidlauncher.data.BackgroundKind
import com.xuyuanlah.droidlauncher.data.BackgroundRepository
import com.xuyuanlah.droidlauncher.data.CalendarRepository
import com.xuyuanlah.droidlauncher.data.City
import com.xuyuanlah.droidlauncher.data.EventInfo
import com.xuyuanlah.droidlauncher.data.FolderLogic
import com.xuyuanlah.droidlauncher.data.FontIds
import com.xuyuanlah.droidlauncher.data.Gesture
import com.xuyuanlah.droidlauncher.data.GestureActions
import com.xuyuanlah.droidlauncher.data.FontRepository
import com.xuyuanlah.droidlauncher.data.GoogleFont
import com.xuyuanlah.droidlauncher.data.GoogleFontsRepository
import com.xuyuanlah.droidlauncher.data.HomeElement
import com.xuyuanlah.droidlauncher.data.HomeSettings
import com.xuyuanlah.droidlauncher.data.MusicInfo
import com.xuyuanlah.droidlauncher.data.MusicRepository
import com.xuyuanlah.droidlauncher.data.IconPack
import com.xuyuanlah.droidlauncher.data.InfoLines
import com.xuyuanlah.droidlauncher.data.NotificationInfo
import com.xuyuanlah.droidlauncher.data.SavedTheme
import com.xuyuanlah.droidlauncher.data.SettingsRepository
import com.xuyuanlah.droidlauncher.data.Style
import com.xuyuanlah.droidlauncher.data.TextSpec
import com.xuyuanlah.droidlauncher.data.ThemeLogic
import com.xuyuanlah.droidlauncher.data.WeatherInfo
import com.xuyuanlah.droidlauncher.data.WeatherLogic
import com.xuyuanlah.droidlauncher.data.WeatherRepository
import com.xuyuanlah.droidlauncher.notifications.NotificationPreviewService
import com.xuyuanlah.droidlauncher.system.LockService
import com.xuyuanlah.droidlauncher.system.SystemActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.xuyuanlah.droidlauncher.data.TrackKey
import com.xuyuanlah.droidlauncher.data.UsageRepository
import com.xuyuanlah.droidlauncher.data.UsageToday
import com.xuyuanlah.droidlauncher.data.WidgetRepository
import com.xuyuanlah.droidlauncher.data.BatteryInfo
import com.xuyuanlah.droidlauncher.data.BatteryRepository
import com.xuyuanlah.droidlauncher.data.CustomWidget
import com.xuyuanlah.droidlauncher.data.CustomWidgetLogic
import com.xuyuanlah.droidlauncher.data.WidgetKind
import com.xuyuanlah.droidlauncher.data.LyricsState
import com.xuyuanlah.droidlauncher.data.LyricsRepository
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.Flow

/** What the list area under the info lines shows. */
enum class ListMode { Favorites, AllApps, Search }

/** Which runtime grants the info lines have, for the prompts in settings. */
data class Grants(
    val calendar: Boolean = false,
    val notifications: Boolean = false,
    val location: Boolean = false,
    /** The accessibility service for lock and shade gestures is on. */
    val gestures: Boolean = false,
    /** Usage access, for today's screen time on the pause screen. */
    val usage: Boolean = false,
)

/** The custom widget dialog showing: choosing a kind to add, or designing one widget. */
sealed interface WidgetSheet {
    data object Add : WidgetSheet

    data class Design(val id: String) : WidgetSheet
}

/** The pause shown before a distracting app opens. [usage] is null while loading or without Usage access. */
data class Nudge(val app: AppEntry, val usage: UsageToday? = null, val usageLoaded: Boolean = false)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    val appRepository = AppRepository(application)
    private val settingsRepository = SettingsRepository(application)
    private val calendarRepository = CalendarRepository(application)
    private val weatherRepository = WeatherRepository(application)
    private val lyricsRepository = LyricsRepository(application)
    val fontRepository = FontRepository(application)
    val googleFonts = GoogleFontsRepository(application, fontRepository)
    private val backgroundRepository = BackgroundRepository(application)
    private val themeFiles by lazy { ThemeFiles(application, backgroundRepository, appRepository.icons, fontRepository) }
    private val musicRepository = MusicRepository(application)
    val usageRepository = UsageRepository(application)
    val widgets = WidgetRepository(application)
    private val batteryRepository = BatteryRepository(application)

    /** The saved settings, null until read. Decoding runs off the main thread. */
    private val loadedSettings: StateFlow<HomeSettings?> = settingsRepository.settings
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val settings: StateFlow<HomeSettings> = loadedSettings.filterNotNull()
        .stateIn(viewModelScope, SharingStarted.Eagerly, HomeSettings())

    /** Every launchable app with the user's names applied, hidden ones included; null until read. */
    private val loadedAllApps: StateFlow<List<AppEntry>?> =
        combine(appRepository.apps(), loadedSettings.filterNotNull()) { raw, s ->
            val named = raw.map { app -> s.renames[app.key]?.let { app.copy(label = it) } ?: app }
            AppListLogic.sortedByLabel(named) { it.label }
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val allApps: StateFlow<List<AppEntry>> = loadedAllApps.filterNotNull()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** The A-Z list: every app the user has not hidden; null until read. */
    private val loadedApps: StateFlow<List<AppEntry>?> =
        combine(loadedAllApps.filterNotNull(), loadedSettings.filterNotNull()) { all, s ->
            val shown = all.filter { it.key !in s.hidden }
            if (s.style.appSort == AppSort.MostUsed) AppListLogic.sortedByUse(shown, s.launchCounts) { it.key } else shown
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val apps: StateFlow<List<AppEntry>> = loadedApps.filterNotNull()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /**
     * True once the saved settings and the app list have been read. The first frame waits for it
     * (see MainActivity), so a cold start draws the real home screen once, instead of the default
     * look and the welcome card first.
     */
    val ready: StateFlow<Boolean> = loadedApps.map { it != null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        // The notification listener runs in this process; keep its blocklist in step with settings.
        viewModelScope.launch {
            settings.map { it.notificationBlocked }.distinctUntilChanged().collect { NotificationPreviewService.setBlocked(it) }
        }
    }

    /** Every app, hidden ones included: search still finds apps that are hidden from the A-Z list. */
    val searchableApps: StateFlow<List<AppEntry>> = allApps

    /** Hidden apps, for the list in settings where they can be opened or shown again. */
    val hiddenApps: StateFlow<List<AppEntry>> = combine(allApps, settings) { all, s -> all.filter { it.key in s.hidden } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _fontsVersion = MutableStateFlow(0)

    /** Changes whenever a font is imported or deleted, so text styles rebuild. */
    val fontsVersion: StateFlow<Int> = _fontsVersion.asStateFlow()

    private val _importedFonts = MutableStateFlow(fontRepository.imported())
    val importedFonts: StateFlow<List<String>> = _importedFonts.asStateFlow()

    private val backgroundVersion = MutableStateFlow(backgroundRepository.version())

    /** The picked background image, loaded only while it is the chosen background. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val backgroundImage: StateFlow<Bitmap?> = combine(
        settings.map { it.style.background == BackgroundKind.Image }.distinctUntilChanged(),
        backgroundVersion,
    ) { on, version -> on to version }
        .flatMapLatest { (on, _) -> flow<Bitmap?> { emit(if (on) backgroundRepository.load() else null) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val refreshes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private val _grants = MutableStateFlow(Grants())
    val grants: StateFlow<Grants> = _grants.asStateFlow()

    /** The calendar is read only while the next event line is turned on. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val nextEvent = settings
        .map { HomeElement.NextEvent in it.visible }
        .distinctUntilChanged()
        .flatMapLatest { on -> if (on) calendarRepository.nextEvent(refreshes) else flowOf(null) }

    private data class WeatherQuery(val city: City?, val fahrenheit: Boolean)

    /**
     * Weather is fetched only while its line is on: at start, every 30 minutes, and on resume
     * when the last reading is older than that. A failed fetch keeps the last good reading.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val weather = settings
        .map { s ->
            WeatherQuery(s.weatherCity, s.weatherFahrenheit)
                .takeIf { HomeElement.Weather in s.visible || WidgetKind.Weather in shownWidgetKinds(s) }
        }
        .distinctUntilChanged()
        .flatMapLatest { query ->
            if (query == null) {
                flowOf<WeatherInfo?>(null)
            } else {
                flow<WeatherInfo?> {
                    var last: WeatherInfo? = null
                    var fetchedAt = 0L
                    merge(ticks(WeatherLogic.MAX_AGE_MS), refreshes).collect {
                        if (!WeatherLogic.isFresh(fetchedAt, System.currentTimeMillis())) {
                            weatherRepository.current(query.city, query.fahrenheit)?.let {
                                last = it
                                fetchedAt = System.currentTimeMillis()
                            }
                            emit(last)
                        }
                    }
                }
            }
        }

    private fun ticks(periodMs: Long) = flow {
        while (true) {
            emit(Unit)
            delay(periodMs)
        }
    }

    /** Custom widget kinds on the home screen now; each one's data is read only while it is shown. */
    private fun shownWidgetKinds(s: HomeSettings): Set<WidgetKind> =
        if (HomeElement.Widgets in s.visible) s.customWidgets.mapTo(mutableSetOf()) { it.kind } else emptySet()

    private val widgetKinds = settings.map { shownWidgetKinds(it) }.distinctUntilChanged()

    /** Battery level for the battery widget; null while there is none. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val battery: StateFlow<BatteryInfo?> = widgetKinds.map { WidgetKind.Battery in it }.distinctUntilChanged()
        .flatMapLatest { on -> if (on) batteryRepository.battery() else flowOf<BatteryInfo?>(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The rest of today's events for calendar widgets; empty while there is none. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val agenda: StateFlow<List<EventInfo>> = widgetKinds.map { WidgetKind.Calendar in it }.distinctUntilChanged()
        .flatMapLatest { on -> if (on) calendarRepository.agenda(refreshes) else flowOf<List<EventInfo>>(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Sessions are read only while the music line is on and Notification access is granted. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val music = combine(
        settings.map { HomeElement.Music in it.visible }.distinctUntilChanged(),
        grants.map { it.notifications }.distinctUntilChanged(),
    ) { on, granted -> on && granted }
        .distinctUntilChanged()
        .flatMapLatest { active -> if (active) musicRepository.music() else flowOf<MusicInfo?>(null) }
        // Shared: both the player and the lyrics lookup follow it, with one set of session callbacks.
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    /** Lyrics follow the track (not its position), and are looked up only while turned on. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val lyrics: Flow<LyricsState> = combine(
        music.map { t -> t?.let { TrackKey(it.title, it.artist, it.album, it.durationMs) } }.distinctUntilChanged(),
        settings.map { it.style.musicLyrics }.distinctUntilChanged(),
    ) { key, on -> if (on) key else null }
        .distinctUntilChanged()
        .transformLatest { key ->
            if (key == null) {
                emit(LyricsState.Off)
            } else {
                emit(LyricsState.Loading)
                emit(lyricsRepository.lyrics(key)?.let { LyricsState.Ready(it) } ?: LyricsState.Missing)
            }
        }

    val info: StateFlow<InfoLines> = combine(
        nextEvent,
        weather,
        NotificationPreviewService.preview,
        combine(music, lyrics) { track, words -> track to words },
        settings,
    ) { event, weather, note, (track, words), s ->
        InfoLines(
            music = track,
            lyrics = if (track != null) words else LyricsState.Off,
            weather = weather,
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
            location = weatherRepository.hasLocationPermission(),
            gestures = LockService.isRunning,
            usage = usageRepository.hasAccess(),
        )
        refreshes.tryEmit(Unit)
    }

    fun setMode(mode: ListMode) {
        if (mode != ListMode.Search) _query.value = ""
        _mode.value = mode
    }

    private val _settingsOpen = MutableStateFlow(false)

    /**
     * True while settings cover the home screen. Kept here, not saved with the activity, so a
     * fresh start of the launcher always opens on the home screen.
     */
    val settingsOpen: StateFlow<Boolean> = _settingsOpen.asStateFlow()

    /** Opens or closes settings; closing them lands on the favorites. */
    fun setSettingsOpen(open: Boolean) {
        _settingsOpen.value = open
        if (!open) setMode(ListMode.Favorites)
    }

    /**
     * The launcher's starting view is the favorites. Used when the launcher was left (another app,
     * recents, screen off): the A-Z list and search are closed, settings stay as they were so a
     * trip to a system permission screen comes back to them.
     */
    fun backToFavorites() {
        setMode(ListMode.Favorites)
    }

    /** Pressing Home: everything on top closes and the favorites show. */
    fun goHome() {
        _settingsOpen.value = false
        _widgetSheet.value = null
        _arrangingWidgets.value = false
        dismissNudge()
        setMode(ListMode.Favorites)
    }

    fun setQuery(text: String) {
        _query.value = text
    }

    private val _nudge = MutableStateFlow<Nudge?>(null)

    /** The pause screen in front of a distracting app, or null. */
    val nudge: StateFlow<Nudge?> = _nudge.asStateFlow()

    /** Opens [app], first through the pause screen when it is marked distracting and nudges are on. */
    fun launch(app: AppEntry) {
        val s = settings.value
        if (s.nudges && app.key in s.distracting) {
            _nudge.value = Nudge(app)
            setMode(ListMode.Favorites)
            viewModelScope.launch {
                val usage = usageRepository.today(app.component.packageName)
                _nudge.value = _nudge.value?.takeIf { it.app.key == app.key }?.copy(usage = usage, usageLoaded = true)
            }
            return
        }
        launchNow(app)
    }

    private fun launchNow(app: AppEntry) {
        appRepository.launch(app)
        setMode(ListMode.Favorites)
        viewModelScope.launch { settingsRepository.countLaunch(app.key) }
    }

    /** "Open anyway" on the pause screen. */
    fun continueNudge() {
        val app = _nudge.value?.app ?: return
        _nudge.value = null
        runCatching { launchNow(app) }
    }

    /** "Go back" on the pause screen. */
    fun dismissNudge() {
        _nudge.value = null
    }

    fun setNudges(on: Boolean) {
        viewModelScope.launch { settingsRepository.setNudges(on) }
    }

    fun setNudgeSeconds(seconds: Int) {
        viewModelScope.launch { settingsRepository.setNudgeSeconds(seconds) }
    }

    fun setDistracting(app: AppEntry, distracting: Boolean) {
        viewModelScope.launch { settingsRepository.setDistracting(app.key, distracting) }
    }

    /** Places the widget with [id] in the home slot; the one it replaces is let go. */
    fun setWidget(id: Int) {
        viewModelScope.launch { settingsRepository.setWidget(id)?.takeIf { it != id }?.let(widgets::delete) }
    }

    fun removeWidget() {
        viewModelScope.launch { settingsRepository.setWidget(null)?.let(widgets::delete) }
    }

    fun setWidgetHeight(dp: Int) {
        viewModelScope.launch { settingsRepository.setWidgetHeight(dp) }
    }

    private val _widgetSheet = MutableStateFlow<WidgetSheet?>(null)

    /** The custom widget dialog to show over home or settings, if any. */
    val widgetSheet: StateFlow<WidgetSheet?> = _widgetSheet.asStateFlow()

    private val _arrangingWidgets = MutableStateFlow(false)

    /** True while the home screen's custom widgets can be dragged and resized. */
    val arrangingWidgets: StateFlow<Boolean> = _arrangingWidgets.asStateFlow()

    fun showWidgetSheet(sheet: WidgetSheet?) {
        _widgetSheet.value = sheet
    }

    fun setArrangingWidgets(on: Boolean) {
        _arrangingWidgets.value = on
    }

    /** Adds a [kind] widget in the first free spot, makes sure the widgets show, and opens it for design. */
    fun addCustomWidget(kind: WidgetKind) {
        val id = "w" + System.currentTimeMillis().toString(36) + (0..999).random()
        viewModelScope.launch {
            settingsRepository.updateCustomWidgets { CustomWidgetLogic.add(it, CustomWidget(id, kind)) }
            settingsRepository.setVisible(HomeElement.Widgets, true)
        }
        _widgetSheet.value = WidgetSheet.Design(id)
    }

    /** Changes one widget's design; a new size pushes the widgets it now covers down. */
    fun updateCustomWidget(id: String, change: (CustomWidget) -> CustomWidget) {
        viewModelScope.launch {
            settingsRepository.updateCustomWidgets { list ->
                val changed = list.map { if (it.id == id) CustomWidgetLogic.clamp(change(it)) else it }
                val w = changed.firstOrNull { it.id == id } ?: return@updateCustomWidgets list
                CustomWidgetLogic.place(changed, id, w.col, w.row, w.width, w.height)
            }
        }
    }

    /** Moves or resizes a widget on the grid, from a drag on the home screen. */
    fun placeCustomWidget(id: String, col: Int, row: Int, width: Int, height: Int) {
        viewModelScope.launch {
            settingsRepository.updateCustomWidgets { CustomWidgetLogic.place(it, id, col, row, width, height) }
        }
    }

    /** Adds a copy of a widget in the next free spot and opens the copy. */
    fun duplicateCustomWidget(id: String) {
        val copyId = "w" + System.currentTimeMillis().toString(36) + (0..999).random()
        viewModelScope.launch {
            settingsRepository.updateCustomWidgets { list ->
                list.firstOrNull { it.id == id }?.let { CustomWidgetLogic.add(list, it.copy(id = copyId)) } ?: list
            }
        }
        _widgetSheet.value = WidgetSheet.Design(copyId)
    }

    fun deleteCustomWidget(id: String) {
        viewModelScope.launch { settingsRepository.updateCustomWidgets { list -> list.filter { it.id != id } } }
        if (_widgetSheet.value == WidgetSheet.Design(id)) _widgetSheet.value = null
    }

    /** A tap on a widget opens what it shows: alarms, the forecast, battery use or the calendar. A note opens its design. */
    fun openCustomWidget(widget: CustomWidget) {
        val app = getApplication<Application>()
        fun start(intent: Intent) = runCatching { app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        when (widget.kind) {
            WidgetKind.Clock -> start(Intent(AlarmClock.ACTION_SHOW_ALARMS))
            WidgetKind.Weather -> openWeather()
            WidgetKind.Battery -> start(Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
            WidgetKind.Calendar -> calendarRepository.openToday()
            WidgetKind.Note -> _widgetSheet.value = WidgetSheet.Design(widget.id)
        }
    }

    fun setNotificationBlocked(packageName: String, blocked: Boolean) {
        viewModelScope.launch { settingsRepository.setNotificationBlocked(packageName, blocked) }
    }

    /** Creates a folder, optionally with [firstApp] in it, and returns its id. */
    fun createFolder(name: String, firstApp: AppEntry? = null): String {
        val id = FolderLogic.newId(settings.value.folders, System.currentTimeMillis())
        viewModelScope.launch { settingsRepository.updateFolders { FolderLogic.create(it, id, name, firstApp?.key) } }
        return id
    }

    fun renameFolder(id: String, name: String) {
        viewModelScope.launch { settingsRepository.updateFolders { FolderLogic.rename(it, id, name) } }
    }

    fun deleteFolder(id: String) {
        viewModelScope.launch { settingsRepository.deleteFolder(id) }
    }

    fun setInFolder(id: String, app: AppEntry, inside: Boolean) {
        viewModelScope.launch { settingsRepository.updateFolders { FolderLogic.setApp(it, id, app.key, inside) } }
    }

    /** Puts a folder among the favorites, or takes it out. */
    fun toggleFolderFavorite(id: String) {
        viewModelScope.launch { settingsRepository.toggleFavorite(FolderLogic.favoriteKey(id)) }
    }

    // ---- Themes ----

    /**
     * Saves the current look as a theme named [name]; with [id] it overwrites that theme.
     * The current background picture and per-app icons are kept with it. Returns the theme's id.
     */
    suspend fun saveTheme(name: String, id: String? = null): String {
        val themeId = id ?: ThemeLogic.newId(settings.value.themes, System.currentTimeMillis())
        backgroundRepository.saveForTheme(themeId)
        appRepository.icons.saveForTheme(themeId)
        settingsRepository.updateThemes { ThemeLogic.upsert(it, SavedTheme(themeId, ThemeLogic.clean(name), settings.value.style)) }
        settingsRepository.setActiveTheme(themeId)
        return themeId
    }

    /**
     * Applies a saved theme's look, picture and per-app icons to the home screen. Icons changed
     * since the last theme was applied go back to that theme first, so each theme keeps its own.
     */
    fun applyTheme(theme: SavedTheme) {
        viewModelScope.launch {
            val s = settings.value
            val previous = s.activeTheme
            if (previous != null && previous != theme.id && s.themes.any { it.id == previous }) {
                appRepository.icons.saveForTheme(previous)
            }
            if (backgroundRepository.restoreFromTheme(theme.id)) backgroundVersion.value = backgroundRepository.version()
            if (appRepository.icons.restoreFromTheme(theme.id)) _iconVersion.value++
            settingsRepository.updateStyle { ThemeLogic.apply(it, theme.style) }
            settingsRepository.setActiveTheme(theme.id)
        }
    }

    /**
     * Copies the live per-app icons to the theme applied last. Called before a new theme is made from
     * the current look, so icon edits made for the new theme don't leak back into the old one.
     */
    fun keepActiveThemeIcons() {
        val s = settings.value
        val active = s.activeTheme ?: return
        if (s.themes.none { it.id == active }) return
        viewModelScope.launch { appRepository.icons.saveForTheme(active) }
    }

    /**
     * Applies a built-in theme's look. Per-app icons stay as they are; the ones the previous saved
     * theme had are written back to it first, as when switching between saved themes.
     */
    fun applyBuiltIn(theme: BuiltInTheme) {
        viewModelScope.launch {
            val s = settings.value
            val previous = s.activeTheme
            if (previous != null && s.themes.any { it.id == previous }) appRepository.icons.saveForTheme(previous)
            settingsRepository.updateStyle { ThemeLogic.apply(it, theme.style) }
            settingsRepository.setActiveTheme(theme.activeId)
        }
    }

    /** Copies a built-in theme into the saved themes, so it can be edited and shared. Returns the copy. */
    suspend fun copyBuiltIn(theme: BuiltInTheme): SavedTheme {
        val themes = settings.value.themes
        val copy = SavedTheme(
            ThemeLogic.newId(themes, System.currentTimeMillis()),
            ThemeLogic.uniqueName(themes, theme.name),
            ThemeArchive.visualOnly(theme.style),
        )
        settingsRepository.updateThemes { ThemeLogic.upsert(it, copy) }
        return copy
    }

    /** Before a saved theme leaves the phone: if it is in use, the icons changed since it was applied go with it. */
    private suspend fun syncActiveIcons(theme: SavedTheme) {
        if (settings.value.activeTheme == theme.id) appRepository.icons.saveForTheme(theme.id)
    }

    /** Writes [theme] as a theme file to [uri] (a file the user created through the system picker). */
    suspend fun exportTheme(theme: SavedTheme, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        syncActiveIcons(theme)
        runCatching {
            getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.use { themeFiles.export(theme, it) }
        }.getOrNull() != null
    }

    /** A content link to [theme]'s file for the share sheet, or null when it could not be written. */
    suspend fun themeShareUri(theme: SavedTheme): Uri? = runCatching {
        syncActiveIcons(theme)
        val file = themeFiles.shareFile(theme)
        val app = getApplication<Application>()
        FileProvider.getUriForFile(app, app.packageName + ".files", file)
    }.getOrNull()

    /**
     * Adds the theme in the file at [uri] to the saved themes, with its picture, icons and fonts.
     * Null when the file is not a theme file. Nothing is applied until the user says so.
     */
    suspend fun importTheme(uri: Uri): ThemeFiles.Imported? {
        val themes = settings.value.themes
        val id = ThemeLogic.newId(themes, System.currentTimeMillis())
        val imported = runCatching {
            getApplication<Application>().contentResolver.openInputStream(uri)?.use { themeFiles.import(it, id) }
        }.getOrNull() ?: return null
        val theme = imported.theme.copy(name = ThemeLogic.uniqueName(themes, imported.theme.name))
        settingsRepository.updateThemes { ThemeLogic.upsert(it, theme) }
        _importedFonts.value = fontRepository.imported()
        _fontsVersion.value++
        return imported.copy(theme = theme)
    }

    /** The saved picture of an image theme, decoded small for a preview card; null for other themes. */
    suspend fun themePreviewPicture(theme: SavedTheme): Bitmap? = withContext(Dispatchers.IO) {
        if (theme.style.background != BackgroundKind.Image) return@withContext null
        val file = backgroundRepository.themePicture(theme.id)
        if (!file.isFile) return@withContext null
        runCatching { BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = 4 }) }.getOrNull()
    }

    /** How many per-app icons [theme] keeps; null for a theme saved before themes kept icons. */
    fun themeIconCount(theme: SavedTheme): Int? = appRepository.icons.themeIconCount(theme.id)

    fun renameTheme(theme: SavedTheme, name: String) {
        viewModelScope.launch {
            settingsRepository.updateThemes { ThemeLogic.upsert(it, theme.copy(name = ThemeLogic.clean(name))) }
        }
    }

    fun deleteTheme(theme: SavedTheme) {
        viewModelScope.launch {
            settingsRepository.updateThemes { list -> list.filterNot { it.id == theme.id } }
            backgroundRepository.deleteForTheme(theme.id)
            appRepository.icons.deleteForTheme(theme.id)
            if (settings.value.activeTheme == theme.id) settingsRepository.setActiveTheme(null)
        }
    }

    // ---- Icon packs, one icon at a time ----

    suspend fun packIconNames(pack: String): List<String> = appRepository.icons.packIconNames(pack)

    suspend fun packIcon(pack: String, name: String, sizePx: Int): Bitmap? = appRepository.icons.packIcon(pack, name, sizePx)

    fun setIconFromPack(app: AppEntry, pack: String, name: String) {
        viewModelScope.launch { if (appRepository.icons.setCustomFromPack(app, pack, name)) _iconVersion.value++ }
    }

    fun dismissWelcome() {
        viewModelScope.launch { settingsRepository.setOnboarded() }
    }

    /** Saves the favorites order after a drag; [keys] are the shown favorites (apps and folders). */
    fun reorderFavorites(keys: List<String>) {
        viewModelScope.launch { settingsRepository.reorderFavorites(keys) }
    }

    fun moveFavorite(app: AppEntry, delta: Int) {
        viewModelScope.launch { settingsRepository.moveFavorite(app.key, delta) }
    }

    fun rename(app: AppEntry, label: String?) {
        viewModelScope.launch { settingsRepository.setRename(app.key, label) }
    }

    fun setHidden(app: AppEntry, hidden: Boolean) {
        viewModelScope.launch { settingsRepository.setHidden(app.key, hidden) }
    }

    /**
     * Runs the action the user assigned to [gesture]. Returns true when the launcher's settings
     * should open, which only the activity can do.
     */
    fun runGesture(gesture: Gesture): Boolean {
        val action = settings.value.style.gestures[gesture] ?: GestureActions.NONE
        GestureActions.appKey(action)?.let { key ->
            // Hidden apps count too: hiding only keeps an app out of the A-Z list.
            allApps.value.firstOrNull { it.key == key }?.let(::launch)
            return false
        }
        when (action) {
            GestureActions.CAMERA -> SystemActions.openCamera(getApplication())
            GestureActions.SEARCH -> setMode(ListMode.Search)
            GestureActions.ALL_APPS -> setMode(ListMode.AllApps)
            GestureActions.NOTIFICATIONS -> expandNotifications()
            GestureActions.LOCK -> if (!LockService.lock()) LockService.openSettings(getApplication())
            GestureActions.SETTINGS -> return true
        }
        return false
    }

    /** Pulls down the notification shade, as a swipe down does on most launchers. */
    fun expandNotifications() = SystemActions.expandNotifications(getApplication())

    fun musicPlayPause() = musicRepository.playPause()

    fun musicNext() = musicRepository.next()

    fun musicSeek(positionMs: Long) = musicRepository.seekTo(positionMs)

    fun musicPrevious() = musicRepository.previous()

    fun openPlayer() = musicRepository.openPlayer()

    fun openEvent(event: EventInfo) = calendarRepository.open(event)

    fun openNotification(info: NotificationInfo) = NotificationPreviewService.open(getApplication(), info)

    fun dismissNotification(info: NotificationInfo) = NotificationPreviewService.dismiss(info)

    /**
     * Opens a forecast: the weather app chosen in settings, else an installed app named like a
     * weather app, else a web forecast search for the city (or "near me").
     */
    fun openWeather() {
        val s = settings.value
        val all = allApps.value
        val index = WeatherLogic.pickApp(all.map { it.key }, all.map { it.label }, s.style.weatherApp)
        if (index != null && runCatching { appRepository.launch(all[index]) }.isSuccess) return
        val place = s.weatherCity?.name ?: "near me"
        webSearch("weather forecast $place")
    }

    /** Searches the web in the phone's search app, or in the browser when there is none. */
    private fun webSearch(query: String) {
        val app = getApplication<Application>()
        val search = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query)
        val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://duckduckgo.com/?q=" + Uri.encode(query)))
        runCatching { app.startActivity(search.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { runCatching { app.startActivity(web.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    }

    /**
     * Runs a search quick action. A call opens the dialer with the number filled in (no call
     * permission needed), a result is copied, a timer starts in the clock app. Returns home after.
     */
    fun runQuickAction(action: QuickAction) {
        val app = getApplication<Application>()
        fun start(intent: Intent) = runCatching { app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        when (action) {
            is QuickAction.Call -> start(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", action.number, null)))
            is QuickAction.WebSearch -> webSearch(action.query)
            is QuickAction.Calc -> {
                val clipboard = app.getSystemService(ClipboardManager::class.java)
                clipboard.setPrimaryClip(ClipData.newPlainText("Result", action.result))
                // The system shows its own copied preview, so no toast; stay in search to keep working.
                return
            }
            is QuickAction.Timer -> {
                val timer = Intent(AlarmClock.ACTION_SET_TIMER)
                    .putExtra(AlarmClock.EXTRA_LENGTH, action.seconds)
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                val text = if (start(timer)) {
                    "Timer set for ${QuickActionLogic.formatDuration(action.seconds)}"
                } else {
                    "No clock app takes timers"
                }
                Toast.makeText(app, text, Toast.LENGTH_SHORT).show()
            }
        }
        setMode(ListMode.Favorites)
    }

    /** Label of the app a weather tap opens now, or null when it falls back to a web forecast. */
    fun weatherAppLabel(): String? {
        val all = allApps.value
        return WeatherLogic.pickApp(all.map { it.key }, all.map { it.label }, settings.value.style.weatherApp)
            ?.let { all[it].label }
    }

    suspend fun searchCity(query: String): List<City> = weatherRepository.searchCity(query)

    fun setWeatherCity(city: City?) {
        viewModelScope.launch { settingsRepository.setWeatherCity(city) }
    }

    fun setWeatherFahrenheit(value: Boolean) {
        viewModelScope.launch { settingsRepository.setWeatherFahrenheit(value) }
    }

    fun updateStyle(change: (Style) -> Style) {
        viewModelScope.launch { settingsRepository.updateStyle(change) }
    }

    /** Imports a picked font file and returns its id, or null when the file is not a font. */
    suspend fun importFont(uri: Uri): String? {
        val id = fontRepository.import(uri)
        _importedFonts.value = fontRepository.imported()
        _fontsVersion.value++
        return id
    }

    /** Downloads a Google Fonts family and returns its font id, or null when that failed. */
    suspend fun downloadGoogleFont(font: GoogleFont): String? {
        val id = googleFonts.download(font) ?: return null
        _importedFonts.value = fontRepository.imported()
        _fontsVersion.value++
        return id
    }

    /** Deletes an imported font; text that used it goes back to the system font. */
    fun deleteFont(id: String) {
        fontRepository.delete(id)
        _importedFonts.value = fontRepository.imported()
        _fontsVersion.value++
        updateStyle { s ->
            fun TextSpec.reset() = if (font == id) copy(font = FontIds.SANS) else this
            s.copy(
                clockText = s.clockText.reset(),
                infoText = s.infoText.reset(),
                labelText = s.labelText.reset(),
                lyricsText = s.lyricsText.reset(),
            )
        }
    }

    /** Stores a picked image and makes it the background. */
    suspend fun setBackgroundImage(uri: Uri): Boolean {
        val saved = backgroundRepository.save(uri)
        if (saved) {
            backgroundVersion.value = backgroundRepository.version()
            settingsRepository.updateStyle { it.copy(background = BackgroundKind.Image) }
        }
        return saved
    }

    private val _iconVersion = MutableStateFlow(0)

    /** Bumped when a custom icon is set or reset, so rows reload their icon. */
    val iconVersion: StateFlow<Int> = _iconVersion.asStateFlow()

    fun installedIconPacks(): List<IconPack> = appRepository.icons.installedPacks()

    fun setCustomIcon(app: AppEntry, uri: Uri) {
        viewModelScope.launch { if (appRepository.icons.setCustom(app, uri)) _iconVersion.value++ }
    }

    fun resetIcon(app: AppEntry) {
        appRepository.icons.clearCustom(app)
        _iconVersion.value++
    }

    /** Writes every setting to [uri] (a file the user created through the system picker). */
    suspend fun backup(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val text = settingsRepository.export()
        runCatching {
            getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) }
        }.getOrNull() != null
    }

    /** Replaces every setting with those in the backup at [uri]. */
    suspend fun restore(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val text = runCatching {
            getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
        }.getOrNull() ?: return@withContext false
        settingsRepository.restore(text)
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

    fun setNotificationContent(value: Boolean) {
        viewModelScope.launch { settingsRepository.setNotificationContent(value) }
    }
}
