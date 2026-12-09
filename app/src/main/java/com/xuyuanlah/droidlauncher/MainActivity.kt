package com.xuyuanlah.droidlauncher

import android.app.role.RoleManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            DroidLauncherTheme {
                val apps by viewModel.apps.collectAsStateWithLifecycle()
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val info by viewModel.info.collectAsStateWithLifecycle()
                val mode by viewModel.mode.collectAsStateWithLifecycle()
                var showSettings by rememberSaveable { mutableStateOf(false) }
                val iconPx = with(LocalDensity.current) { 32.dp.roundToPx() }

                if (showSettings) {
                    SettingsScreen(
                        settings = settings,
                        isDefaultHome = isDefaultHome,
                        onSetVisible = viewModel::setVisible,
                        onSetUse24Hour = viewModel::setUse24Hour,
                        onRequestDefaultHome = ::requestDefaultHome,
                        onClose = { showSettings = false },
                    )
                } else {
                    HomeScreen(
                        apps = apps,
                        settings = settings,
                        info = info,
                        mode = mode,
                        onModeChange = viewModel::setMode,
                        loadIcon = { app -> viewModel.appRepository.icon(app, iconPx)?.asImageBitmap() },
                        isMainProfile = viewModel.appRepository::isMainProfile,
                        onLaunch = viewModel::launch,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onAppInfo = viewModel.appRepository::openAppInfo,
                        onOpenSettings = { showSettings = true },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshDefaultHome()
    }

    /** Pressing Home while already on the home screen returns to the favorites. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) viewModel.setMode(ListMode.Favorites)
    }

    private fun refreshDefaultHome() {
        isDefaultHome = roleManager.isRoleHeld(RoleManager.ROLE_HOME)
    }

    private fun requestDefaultHome() {
        if (roleManager.isRoleAvailable(RoleManager.ROLE_HOME) && !roleManager.isRoleHeld(RoleManager.ROLE_HOME)) {
            requestHomeRole.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
        } else {
            // Role dialog unavailable or already declined twice: fall back to the system picker.
            startActivity(Intent(android.provider.Settings.ACTION_HOME_SETTINGS))
        }
    }
}
