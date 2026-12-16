package com.xuyuanlah.droidlauncher

import android.app.role.RoleManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xuyuanlah.droidlauncher.data.AppEntry
import com.xuyuanlah.droidlauncher.ui.home.AppActions
import com.xuyuanlah.droidlauncher.ui.home.FolderActions
import com.xuyuanlah.droidlauncher.ui.home.HomeScreen
import com.xuyuanlah.droidlauncher.ui.home.HomeViewModel
import com.xuyuanlah.droidlauncher.ui.home.HomeWidget
import com.xuyuanlah.droidlauncher.ui.home.NudgeScreen
import com.xuyuanlah.droidlauncher.ui.home.MusicControls
import com.xuyuanlah.droidlauncher.ui.settings.SettingsScreen
import com.xuyuanlah.droidlauncher.ui.settings.WidgetSheets
import com.xuyuanlah.droidlauncher.ui.settings.rememberWidgetData
import com.xuyuanlah.droidlauncher.ui.home.WidgetBoard
import com.xuyuanlah.droidlauncher.ui.home.WidgetBoardActions
import com.xuyuanlah.droidlauncher.ui.home.WidgetSheet
import com.xuyuanlah.droidlauncher.ui.theme.DroidLauncherTheme
import com.xuyuanlah.droidlauncher.ui.theme.rememberLook

private const val MAX_FIRST_FRAME_WAIT_MS = 400L

class MainActivity : ComponentActivity() {

    private val viewModel: HomeViewModel by viewModels()
    private val roleManager by lazy { getSystemService(RoleManager::class.java) }
    private var isDefaultHome by mutableStateOf(false)

    private val requestHomeRole =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { refreshDefaultHome() }

    /** A widget id allocated while it is being bound and set up; -1 when none. */
    private var pendingWidgetId = -1

    private val bindWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) configureWidget(pendingWidgetId) else cancelWidget()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        holdFirstFrameUntilReady()
        pendingWidgetId = savedInstanceState?.getInt(KEY_PENDING_WIDGET, -1) ?: -1

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val fontsVersion by viewModel.fontsVersion.collectAsStateWithLifecycle()
            val look = rememberLook(settings.style, viewModel.fontRepository, fontsVersion)

            // Status and navigation bar icons follow the theme: light icons on dark, dark on light.
            LaunchedEffect(look.dark) {
                val bars = if (look.dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }

            DroidLauncherTheme(look) {
                val apps by viewModel.apps.collectAsStateWithLifecycle()
                val info by viewModel.info.collectAsStateWithLifecycle()
                val mode by viewModel.mode.collectAsStateWithLifecycle()
                val query by viewModel.query.collectAsStateWithLifecycle()
                val backgroundImage by viewModel.backgroundImage.collectAsStateWithLifecycle()
                val showSettings by viewModel.settingsOpen.collectAsStateWithLifecycle()
                val iconVersion by viewModel.iconVersion.collectAsStateWithLifecycle()
                val style = settings.style
                val iconPx = with(LocalDensity.current) { style.iconSize.dp.roundToPx() }
                val tint = look.text.toArgb()
                var iconTarget by remember { mutableStateOf<AppEntry?>(null) }
                val pickIcon = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                    val app = iconTarget
                    if (uri != null && app != null) viewModel.setCustomIcon(app, uri)
                    iconTarget = null
                }
                val actions = remember(iconPx, style.iconStyle, style.iconPack, tint, iconVersion, settings.nudges) {
                    AppActions(
                        loadIcon = { app ->
                            viewModel.appRepository.icons.icon(app, iconPx, style.iconStyle, tint, style.iconPack)
                                ?.asImageBitmap()
                        },
                        isMainProfile = viewModel.appRepository::isMainProfile,
                        launch = viewModel::launch,
                        toggleFavorite = viewModel::toggleFavorite,
                        moveFavorite = viewModel::moveFavorite,
                        rename = viewModel::rename,
                        hide = { viewModel.setHidden(it, true) },
                        unhide = { viewModel.setHidden(it, false) },
                        isHidden = { it.key in viewModel.settings.value.hidden },
                        appInfo = viewModel.appRepository::openAppInfo,
                        changeIcon = { app ->
                            iconTarget = app
                            pickIcon.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        resetIcon = viewModel::resetIcon,
                        hasCustomIcon = viewModel.appRepository.icons::hasCustom,
                        addToFolder = { app, id -> viewModel.setInFolder(id, app, true) },
                        newFolderWith = { app, name -> viewModel.createFolder(name, app) },
                        removeFromFolder = { app, id -> viewModel.setInFolder(id, app, false) },
                        isDistracting = if (settings.nudges) {
                            { app: AppEntry -> app.key in viewModel.settings.value.distracting }
                        } else {
                            null
                        },
                        setDistracting = viewModel::setDistracting,
                    )
                }

                val searchableApps by viewModel.searchableApps.collectAsStateWithLifecycle()
                val folderActions = remember {
                    FolderActions(
                        toggleFavorite = { viewModel.toggleFolderFavorite(it.id) },
                        rename = { folder, name -> viewModel.renameFolder(folder.id, name) },
                        delete = { viewModel.deleteFolder(it.id) },
                    )
                }
                val musicControls = remember {
                    MusicControls(
                        onPlayPause = viewModel::musicPlayPause,
                        onNext = viewModel::musicNext,
                        onPrevious = viewModel::musicPrevious,
                        onOpen = viewModel::openPlayer,
                        onSeek = viewModel::musicSeek,
                    )
                }

                // Status bar hidden on the home screen when the theme asks; settings always shows it.
                val hideBar = style.hideStatusBar && !showSettings
                LaunchedEffect(hideBar) {
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    if (hideBar) {
                        controller.hide(WindowInsetsCompat.Type.statusBars())
                    } else {
                        controller.show(WindowInsetsCompat.Type.statusBars())
                    }
                }

                val nudge by viewModel.nudge.collectAsStateWithLifecycle()
                val widgetId = settings.widgetId
                // Custom widgets: arranging happens on the home screen, so starting it closes settings.
                val arranging by viewModel.arrangingWidgets.collectAsStateWithLifecycle()
                LaunchedEffect(arranging) { if (arranging && viewModel.settingsOpen.value) viewModel.setSettingsOpen(false) }
                val widgetData = rememberWidgetData(viewModel, settings)
                val boardActions = remember {
                    WidgetBoardActions(
                        open = viewModel::openCustomWidget,
                        design = { viewModel.showWidgetSheet(WidgetSheet.Design(it.id)) },
                        setArranging = viewModel::setArrangingWidgets,
                        place = viewModel::placeCustomWidget,
                        add = { viewModel.showWidgetSheet(WidgetSheet.Add) },
                    )
                }
                Box {
                    if (showSettings) {
                        SettingsScreen(
                            vm = viewModel,
                            isDefaultHome = isDefaultHome,
                            onRequestDefaultHome = ::requestDefaultHome,
                            onClose = { viewModel.setSettingsOpen(false) },
                            onPickWidget = ::pickWidget,
                        )
                    } else {
                        HomeScreen(
                            apps = apps,
                            searchableApps = searchableApps,
                            folderActions = folderActions,
                            settings = settings,
                            info = info,
                            mode = mode,
                            query = query,
                            actions = actions,
                            onGesture = { gesture -> if (viewModel.runGesture(gesture)) viewModel.setSettingsOpen(true) },
                            backgroundImage = backgroundImage,
                            showWelcome = !settings.onboarded,
                            isDefaultHome = isDefaultHome,
                            onRequestDefaultHome = ::requestDefaultHome,
                            onDismissWelcome = viewModel::dismissWelcome,
                            onModeChange = viewModel::setMode,
                            onQueryChange = viewModel::setQuery,
                            onOpenSettings = { viewModel.setSettingsOpen(true) },
                            onOpenWeather = viewModel::openWeather,
                            onOpenEvent = viewModel::openEvent,
                            onOpenNotification = viewModel::openNotification,
                            onDismissNotification = viewModel::dismissNotification,
                            musicControls = musicControls,
                            onReorderFavorites = viewModel::reorderFavorites,
                            onQuickAction = viewModel::runQuickAction,
                            widgetSlot = widgetId?.let { id ->
                                @Composable { HomeWidget(id, settings.widgetHeight, viewModel.widgets) }
                            },
                            widgetBoard = {
                                WidgetBoard(settings.customWidgets, widgetData, arranging, boardActions)
                            },
                            arrangingWidgets = arranging,
                        )
                    }
                    WidgetSheets(viewModel)
                    nudge?.let { n ->
                        NudgeScreen(
                            nudge = n,
                            seconds = settings.nudgeSeconds,
                            onOpen = viewModel::continueNudge,
                            onBack = viewModel::dismissNudge,
                        )
                    }
                }
            }
        }
    }

    /**
     * Keeps the window from drawing until settings and the app list are read (usually a few dozen
     * milliseconds), so the first frame is the real home screen rather than defaults that then
     * change. Never waits longer than [MAX_FIRST_FRAME_WAIT_MS], so a slow read can't block the home screen.
     */
    private fun holdFirstFrameUntilReady() {
        if (viewModel.ready.value) return
        val content = findViewById<View>(android.R.id.content)
        val since = SystemClock.uptimeMillis()
        content.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    val go = viewModel.ready.value || SystemClock.uptimeMillis() - since > MAX_FIRST_FRAME_WAIT_MS
                    if (go) {
                        content.viewTreeObserver.removeOnPreDrawListener(this)
                    } else {
                        // Ask for another frame so this check runs again.
                        content.postInvalidateOnAnimation()
                    }
                    return go
                }
            },
        )
    }

    override fun onStart() {
        super.onStart()
        // Widgets only update while the host listens.
        runCatching { viewModel.widgets.host.startListening() }
    }

    override fun onStop() {
        super.onStop()
        runCatching { viewModel.widgets.host.stopListening() }
        // Leaving for another app (or the screen going off) closes the pause screen, and the
        // launcher opens on the favorites next time rather than the A-Z list or search.
        viewModel.dismissNudge()
        if (!isChangingConfigurations) viewModel.backToFavorites()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_PENDING_WIDGET, pendingWidgetId)
    }

    /**
     * Places a widget: allocate an id, bind it (asking the user once per app when needed), let the
     * widget's own setup screen run if it has one, then save it as the home widget.
     */
    private fun pickWidget(info: AppWidgetProviderInfo) {
        cancelWidget()
        val widgets = viewModel.widgets
        val id = widgets.host.allocateAppWidgetId()
        pendingWidgetId = id
        if (widgets.manager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)) {
            configureWidget(id)
        } else {
            bindWidget.launch(
                Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile),
            )
        }
    }

    private fun configureWidget(id: Int) {
        val widgets = viewModel.widgets
        val info = widgets.info(id) ?: return cancelWidget()
        if (widgets.needsConfigure(info)) {
            val started = runCatching {
                widgets.host.startAppWidgetConfigureActivityForResult(this, id, 0, REQUEST_CONFIGURE_WIDGET, null)
            }.isSuccess
            if (started) return
        }
        finishWidget(id)
    }

    private fun finishWidget(id: Int) {
        viewModel.setWidget(id)
        pendingWidgetId = -1
    }

    private fun cancelWidget() {
        if (pendingWidgetId != -1) viewModel.widgets.delete(pendingWidgetId)
        pendingWidgetId = -1
    }

    // The widget setup screen can only be started through AppWidgetHost, which reports back here.
    @Deprecated("Needed for AppWidgetHost.startAppWidgetConfigureActivityForResult")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE_WIDGET && pendingWidgetId != -1) {
            if (resultCode == RESULT_OK) finishWidget(pendingWidgetId) else cancelWidget()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshDefaultHome()
        viewModel.refresh()
    }

    /** Pressing Home always lands on the favorites, closing settings, search and the A-Z list. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) viewModel.goHome()
    }

    private fun refreshDefaultHome() {
        isDefaultHome = roleManager.isRoleHeld(RoleManager.ROLE_HOME)
    }

    private fun requestDefaultHome() {
        if (roleManager.isRoleAvailable(RoleManager.ROLE_HOME) && !roleManager.isRoleHeld(RoleManager.ROLE_HOME)) {
            requestHomeRole.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
        } else {
            // Role dialog unavailable or already declined twice: fall back to the system picker.
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        }
    }

    private companion object {
        const val REQUEST_CONFIGURE_WIDGET = 0x0D1D
        const val KEY_PENDING_WIDGET = "pending_widget"
    }
}
