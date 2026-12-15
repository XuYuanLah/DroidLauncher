package com.xuyuanlah.droidlauncher

import android.Manifest
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xuyuanlah.droidlauncher.data.HomeElement
import com.xuyuanlah.droidlauncher.notifications.NotificationPreviewService
import com.xuyuanlah.droidlauncher.ui.home.AppActions
import com.xuyuanlah.droidlauncher.ui.home.HomeGestures
import com.xuyuanlah.droidlauncher.ui.home.HomeScreen
import com.xuyuanlah.droidlauncher.ui.home.HomeViewModel
import com.xuyuanlah.droidlauncher.ui.home.ListMode
import com.xuyuanlah.droidlauncher.ui.settings.SettingsScreen
import com.xuyuanlah.droidlauncher.ui.theme.DroidLauncherTheme

class MainActivity : ComponentActivity() {

    private val viewModel: HomeViewModel by viewModels()
    private val roleManager by lazy { getSystemService(RoleManager::class.java) }
    private var isDefaultHome by mutableStateOf(false)

    private val requestHomeRole =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { refreshDefaultHome() }

    private val requestLocation =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.refresh() }

    private val requestCalendar =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            DroidLauncherTheme {
                val apps by viewModel.apps.collectAsStateWithLifecycle()
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val info by viewModel.info.collectAsStateWithLifecycle()
                val mode by viewModel.mode.collectAsStateWithLifecycle()
                val grants by viewModel.grants.collectAsStateWithLifecycle()
                val query by viewModel.query.collectAsStateWithLifecycle()
                val hiddenApps by viewModel.hiddenApps.collectAsStateWithLifecycle()
                var showSettings by rememberSaveable { mutableStateOf(false) }
                val iconPx = with(LocalDensity.current) { 32.dp.roundToPx() }
                val actions = remember(iconPx) {
                    AppActions(
                        loadIcon = { app -> viewModel.appRepository.icon(app, iconPx)?.asImageBitmap() },
                        isMainProfile = viewModel.appRepository::isMainProfile,
                        launch = viewModel::launch,
                        toggleFavorite = viewModel::toggleFavorite,
                        moveFavorite = viewModel::moveFavorite,
                        rename = viewModel::rename,
                        hide = { viewModel.setHidden(it, true) },
                        appInfo = viewModel.appRepository::openAppInfo,
                    )
                }
                val gestures = remember {
                    HomeGestures(
                        onSwipeUp = { viewModel.setMode(ListMode.Search) },
                        onSwipeDown = { viewModel.expandNotifications() },
                    )
                }

                if (showSettings) {
                    SettingsScreen(
                        settings = settings,
                        isDefaultHome = isDefaultHome,
                        grants = grants,
                        onSetVisible = { element, visible ->
                            viewModel.setVisible(element, visible)
                            // Ask for a line's permission only when the user turns that line on.
                            if (visible && element == HomeElement.Weather && settings.weatherCity == null &&
                                !grants.location
                            ) {
                                requestLocationAccess()
                            }
                            if (visible && element == HomeElement.NextEvent && !grants.calendar) requestCalendarAccess()
                            if (visible && element == HomeElement.Notification && !grants.notifications) {
                                openNotificationAccess()
                            }
                        },
                        onSetUse24Hour = viewModel::setUse24Hour,
                        onSetNotificationContent = viewModel::setNotificationContent,
                        onSetWeatherFahrenheit = viewModel::setWeatherFahrenheit,
                        onSetWeatherCity = viewModel::setWeatherCity,
                        onSearchCity = viewModel::searchCity,
                        onRequestLocation = ::requestLocationAccess,
                        onRequestCalendar = ::requestCalendarAccess,
                        onRequestNotifications = ::openNotificationAccess,
                        hiddenApps = hiddenApps,
                        onUnhide = { viewModel.setHidden(it, false) },
                        onRequestDefaultHome = ::requestDefaultHome,
                        onClose = { showSettings = false },
                    )
                } else {
                    HomeScreen(
                        apps = apps,
                        settings = settings,
                        info = info,
                        mode = mode,
                        query = query,
                        actions = actions,
                        gestures = gestures,
                        onModeChange = viewModel::setMode,
                        onQueryChange = viewModel::setQuery,
                        onOpenSettings = { showSettings = true },
                        onOpenWeather = viewModel::openWeather,
                        onOpenEvent = viewModel::openEvent,
                        onOpenNotification = viewModel::openNotification,
                        onDismissNotification = viewModel::dismissNotification,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshDefaultHome()
        viewModel.refresh()
    }

    /** Pressing Home while already on the home screen returns to the favorites. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) viewModel.setMode(ListMode.Favorites)
    }

    private fun refreshDefaultHome() {
        isDefaultHome = roleManager.isRoleHeld(RoleManager.ROLE_HOME)
    }

    private fun requestLocationAccess() {
        requestLocation.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
    }

    private fun requestCalendarAccess() {
        requestCalendar.launch(Manifest.permission.READ_CALENDAR)
    }

    /** Notification access has no runtime dialog; the user flips it in system settings. */
    private fun openNotificationAccess() {
        val component = ComponentName(this, NotificationPreviewService::class.java)
        val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())
        runCatching { startActivity(detail) }
            .onFailure { runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } }
    }

    private fun requestDefaultHome() {
        if (roleManager.isRoleAvailable(RoleManager.ROLE_HOME) && !roleManager.isRoleHeld(RoleManager.ROLE_HOME)) {
            requestHomeRole.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
        } else {
            // Role dialog unavailable or already declined twice: fall back to the system picker.
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        }
    }
}
