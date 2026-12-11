package com.minor.app.guardian

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.minor.app.di.AppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LauncherAppsScreen() {
    val context = LocalContext.current
    val prefs = AppContainer.get().prefs
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf(emptyList<AllowedApps.Item>()) }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var loaded by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        try {
            val result = withContext(Dispatchers.IO) { AllowedApps.installed(context) to AllowedApps.get(prefs) }
            apps = result.first; selected = result.second; loaded = true
        } catch (_: Exception) { msg = "Could not load app list." }
    }
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text("Launcher apps", style = MaterialTheme.typography.headlineSmall)
        Text("Only selected apps appear in MINOR's launcher. This is not system-wide app blocking. Android Home/Recents, Settings and other launchers may still be accessible.")
        Button(enabled = loaded, onClick = {
            val snapshot = selected
            scope.launch {
                try { withContext(Dispatchers.IO) { AllowedApps.save(prefs, snapshot) }; msg = "Saved ${snapshot.size} selections." }
                catch (_: Exception) { msg = "Could not save selections." }
            }
        }) { Text("Save selected apps") }
        if (msg.isNotEmpty()) Text(msg)
        LazyColumn(Modifier.weight(1f)) {
            items(apps, key = { it.packageName }) { app ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = app.packageName in selected, onCheckedChange = { on ->
                        selected = if (on) selected + app.packageName else selected - app.packageName
                    })
                    Column { Text(app.label); Text(app.packageName, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}
