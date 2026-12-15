package com.xuyuanlah.droidlauncher.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.xuyuanlah.droidlauncher.data.AppEntry
import com.xuyuanlah.droidlauncher.data.City
import com.xuyuanlah.droidlauncher.data.HomeElement
import com.xuyuanlah.droidlauncher.data.HomeSettings
import com.xuyuanlah.droidlauncher.ui.home.Grants

/** Settings: show or hide each home element (with the permission each needs), clock format, default-home setup. */
@Composable
fun SettingsScreen(
    settings: HomeSettings,
    isDefaultHome: Boolean,
    grants: Grants,
    onSetVisible: (HomeElement, Boolean) -> Unit,
    onSetUse24Hour: (Boolean) -> Unit,
    onSetNotificationContent: (Boolean) -> Unit,
    onSetWeatherFahrenheit: (Boolean) -> Unit,
    onSetWeatherCity: (City?) -> Unit,
    onSearchCity: suspend (String) -> List<City>,
    onRequestLocation: () -> Unit,
    onRequestCalendar: () -> Unit,
    onRequestNotifications: () -> Unit,
    hiddenApps: List<AppEntry>,
    onUnhide: (AppEntry) -> Unit,
    onRequestDefaultHome: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Settings", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = onClose) { Text("Done") }
            }

            if (!isDefaultHome) {
                TextButton(onClick = onRequestDefaultHome) { Text("Set DroidLauncher as the default home app") }
            }

            SectionTitle("Home screen")
            HomeElement.entries.forEach { element ->
                SwitchRow(element.label, element in settings.visible) { onSetVisible(element, it) }
                val on = element in settings.visible
                if (on && element == HomeElement.Weather && settings.weatherCity == null && !grants.location) {
                    GrantRow("Needs approximate location, or pick a city under Weather.", "Allow", onRequestLocation)
                }
                if (on && element == HomeElement.NextEvent && !grants.calendar) {
                    GrantRow("Needs calendar access to show today's next event.", "Allow", onRequestCalendar)
                }
                if (on && element == HomeElement.Notification && !grants.notifications) {
                    GrantRow(
                        "Needs Notification access. If Android says the setting is restricted, open " +
                            "App info, tap the menu and choose Allow restricted settings, then try again.",
                        "Open",
                        onRequestNotifications,
                    )
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            SectionTitle("Weather")
            SwitchRow("Fahrenheit (°F)", settings.weatherFahrenheit, onSetWeatherFahrenheit)
            CityPicker(settings.weatherCity, onSetWeatherCity, onSearchCity)
            Hint("Weather comes from Open-Meteo, the launcher's only network request.")

            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            SectionTitle("Notification preview")
            SwitchRow("Show sender and message", settings.notificationContent, onSetNotificationContent)
            Hint("Off shows only the app name and time.")

            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            SectionTitle("Hidden apps")
            if (hiddenApps.isEmpty()) Hint("None. Long press an app and choose Hide to keep it out of the list and search.")
            hiddenApps.forEach { app ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(app.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onUnhide(app) }) { Text("Show") }
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            SectionTitle("Clock")
            SwitchRow("24-hour time", settings.use24Hour, onSetUse24Hour)
        }
    }
}

/** Current location or a fixed city, found by name through Open-Meteo geocoding. */
@Composable
private fun CityPicker(city: City?, onSetCity: (City?) -> Unit, onSearch: suspend (String) -> List<City>) {
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<City>?>(null) }
    var searching by remember { mutableStateOf(false) }

    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "Location: ${city?.name ?: "current location"}",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        if (city != null) TextButton(onClick = { onSetCity(null) }) { Text("Use current") }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Fixed city") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            enabled = query.isNotBlank() && !searching,
            onClick = {
                searching = true
                scope.launch {
                    results = onSearch(query)
                    searching = false
                }
            },
        ) { Text("Search") }
    }
    results?.let { found ->
        if (found.isEmpty()) Hint("No places found, or no connection.")
        found.forEach { place ->
            Text(
                place.name,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onSetCity(place)
                        results = null
                        query = ""
                    }
                    .padding(vertical = 10.dp, horizontal = 8.dp),
            )
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
}

/** A missing permission under the switch that needs it, with the button that fixes it. */
@Composable
private fun GrantRow(reason: String, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            reason,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onClick) { Text(action) }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
