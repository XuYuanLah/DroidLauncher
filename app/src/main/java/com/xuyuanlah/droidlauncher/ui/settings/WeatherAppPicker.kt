package com.xuyuanlah.droidlauncher.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xuyuanlah.droidlauncher.data.HomeSettings
import com.xuyuanlah.droidlauncher.ui.home.HomeViewModel

/** "Tap opens": the app a weather tap launches. Automatic finds an installed weather app by name. */
@Composable
fun WeatherAppRow(vm: HomeViewModel, settings: HomeSettings) {
    val apps by vm.searchableApps.collectAsStateWithLifecycle()
    var choosing by remember { mutableStateOf(false) }
    val chosen = settings.style.weatherApp
    // Recomputed whenever settings or the app list change, since both feed the choice.
    val opens = remember(settings, apps) { vm.weatherAppLabel() }
    val value = when {
        chosen != null && apps.any { it.key == chosen } -> opens ?: "Web forecast"
        else -> "Automatic · " + (opens ?: "web forecast")
    }
    NavRow("Tap opens", value) { choosing = true }
    Hint("Tapping the weather opens this app's forecast. With no weather app, it searches the web for one.")

    if (choosing) {
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text("Open which app?") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    PickRow("Automatic" + if (chosen == null) "  ✓" else "") {
                        vm.updateStyle { it.copy(weatherApp = null) }
                        choosing = false
                    }
                    apps.forEach { app ->
                        PickRow(app.label + if (app.key == chosen) "  ✓" else "") {
                            vm.updateStyle { it.copy(weatherApp = app.key) }
                            choosing = false
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosing = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun PickRow(label: String, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
    )
}
