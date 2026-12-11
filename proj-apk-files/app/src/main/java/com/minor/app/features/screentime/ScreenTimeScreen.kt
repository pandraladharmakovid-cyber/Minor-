package com.minor.app.features.screentime

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.minor.app.di.AppContainer
import com.minor.app.domain.model.AppUsage
import com.minor.app.guardian.AllowedApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ScreenTimeScreen() {
    val context = LocalContext.current
    val container = AppContainer.get()
    val repo = container.screenTimeRepo
    val scope = rememberCoroutineScope()
    var usage by remember { mutableStateOf(emptyList<AppUsage>()) }
    var apps by remember { mutableStateOf(emptyList<AllowedApps.Item>()) }
    var limits by remember { mutableStateOf(emptyMap<String, Long>()) }
    var dailyLimit by remember { mutableIntStateOf(180) }
    var hasAccess by remember { mutableStateOf(repo.hasUsageAccess()) }
    var selected by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) { container.prefs.dailyLimit.collect { dailyLimit = it } }

    LaunchedEffect(refresh) {
        try {
            val result = withContext(Dispatchers.IO) {
                val access = repo.hasUsageAccess()
                val u = if (access) repo.todayUsage() else emptyList()
                Triple(access, u, AllowedApps.installed(context))
            }
            hasAccess = result.first; usage = result.second; apps = result.third
            limits = withContext(Dispatchers.IO) { repo.limits() }
        } catch (_: Exception) { message = "Could not load usage stats." }
    }

    val totalToday = usage.sumOf { it.minutesToday }

    LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Screen Time & App Limits", style = MaterialTheme.typography.headlineSmall) }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Today's Total Screen Time: ${totalToday / 60}h ${totalToday % 60}m ($totalToday min)",
                        style = MaterialTheme.typography.titleMedium)
                    Text(if (hasAccess) "Usage access: Active" else "Usage access: Required — tap Grant Usage Access below")
                    Text("Daily child-mode allowance: $dailyLimit minutes")
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!hasAccess) {
                    Button(onClick = {
                        try { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                        catch (_: Exception) { message = "Open Android Settings → Usage Access." }
                    }) { Text("Grant Usage Access") }
                }
                OutlinedButton(onClick = { refresh++ }) { Text("Refresh Stats") }
            }
        }
        item {
            Text("Overall daily limit (Child Mode): $dailyLimit min", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = dailyLimit.toFloat(),
                onValueChange = { dailyLimit = it.toInt() },
                onValueChangeFinished = { scope.launch(Dispatchers.IO) { container.prefs.setDailyLimit(dailyLimit) } },
                valueRange = 30f..480f,
                steps = 14
            )
        }
        item { Text("Per-App Daily Limit (enforced automatically)", style = MaterialTheme.typography.titleMedium) }
        item { Text("Selected app: ${apps.firstOrNull { it.packageName == selected }?.label ?: "Tap Select next to any app below"}") }
        item {
            OutlinedTextField(value = minutes, onValueChange = { minutes = it.filter { c -> c in '0'..'9' }.take(4) },
                label = { Text("Daily limit in minutes (1–1440)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val value = minutes.toLongOrNull()
                    if (selected.isBlank() || value == null || value !in 1L..1440L) {
                        message = "Select an app below and enter 1–1440 minutes."
                        return@Button
                    }
                    scope.launch {
                        try { withContext(Dispatchers.IO) { repo.setLimit(selected, value) }; message = "Saved $value min daily limit!"; refresh++ }
                        catch (_: Exception) { message = "Could not save limit." }
                    }
                }) { Text("Save Limit") }
                OutlinedButton(onClick = {
                    if (selected.isBlank()) { message = "Select an app first."; return@OutlinedButton }
                    scope.launch {
                        try { withContext(Dispatchers.IO) { repo.setLimit(selected, null) }; message = "Removed app limit."; refresh++ }
                        catch (_: Exception) { message = "Could not remove limit." }
                    }
                }) { Text("Clear Limit") }
            }
            if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.primary)
        }
        item { Text("Installed Apps", style = MaterialTheme.typography.titleMedium) }
        items(apps, key = { "app:${it.packageName}" }) { app ->
            val used = usage.firstOrNull { it.packageName == app.packageName }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(app.label)
                    Text(
                        "${if (hasAccess) "${used?.minutesToday ?: 0} min today" else "grant usage access"} • limit: ${limits[app.packageName]?.let { "$it min" } ?: "none"}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                TextButton(onClick = { selected = app.packageName; minutes = limits[app.packageName]?.toString() ?: "30" }) {
                    Text("Select")
                }
            }
        }
    }
}
