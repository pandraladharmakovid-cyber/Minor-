package com.minor.app.features.diagnostics

import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.minor.app.care.EarCareMonitor
import com.minor.app.care.EyeSessionState
import com.minor.app.core.ProtectionDiagnostics
import com.minor.app.di.AppContainer
import com.minor.app.filter.FilterState
import com.minor.app.filter.RuleStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** System health & privacy status overview for MINOR v3. */
@Composable
fun DiagnosticsScreen() {
    val context = LocalContext.current
    val container = AppContainer.get()
    val vision by ProtectionDiagnostics.state.collectAsState()
    val eye by EyeSessionState.state.collectAsState()
    val ear by EarCareMonitor.state.collectAsState()
    val dns by FilterState.state.collectAsState()
    val scope = rememberCoroutineScope()
    var usage by remember { mutableStateOf(container.screenTimeRepo.hasUsageAccess()) }
    var overlays by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var confirm by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("System Diagnostics & Privacy", style = MaterialTheme.typography.headlineSmall)
        Text("Real-time engine status across all MINOR v3 protection modules. All visual, camera, and text analysis executes 100% offline on this device.")
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Accessibility Shield: ${if (vision.connected) "Active" else "Not enabled"}")
                Text("Visual NSFW Scanner: ${if (vision.visualEnabled) "Enabled" else "Paused"} (${vision.model})")
                Text("Text & Social Classifier: ${vision.textEngine}")
                Text("Crawled Domain Database: ${"%,d".format(RuleStore.bundledCount(context))} domains loaded")
                Text("DNS Web Filter: ${dns.phase} — ${dns.note}")
                Text("Eye Care Session: ${eye.phase} — ${eye.detail}")
                Text("Ear Care Guard: ${if (ear.active) "Active (${ear.thresholdPct}% limit)" else "Paused"}")
                Text("Usage Stats Permission: ${if (usage) "Granted" else "Not granted"}")
                Text("Overlay Shield Permission: ${if (overlays) "Granted" else "Not granted"}")
            }
        }
        OutlinedButton(onClick = {
            usage = container.screenTimeRepo.hasUsageAccess()
            overlays = Settings.canDrawOverlays(context)
        }) { Text("Refresh Permissions") }

        Text("Local Event History", style = MaterialTheme.typography.titleLarge)
        Text("Event logs are stored locally on this phone with app package names and timestamps — no screenshots, camera frames, or private messages are ever saved or uploaded.")
        if (!confirm) OutlinedButton(onClick = { confirm = true }) { Text("Clear Event History…") }
        else {
            Text("Clear all local MINOR protection logs?")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    confirm = false
                    scope.launch {
                        notice = try {
                            if (withContext(Dispatchers.IO) { container.eventLog.deleteAllEventLogs() })
                                "Event history cleared."
                            else "Could not clear all log files."
                        } catch (_: Exception) { "Could not clear logs." }
                    }
                }) { Text("Confirm Clear") }
                OutlinedButton(onClick = { confirm = false }) { Text("Cancel") }
            }
        }
        if (notice.isNotBlank()) Text(notice, color = MaterialTheme.colorScheme.primary)
    }
}
