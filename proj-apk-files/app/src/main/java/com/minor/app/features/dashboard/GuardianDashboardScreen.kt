package com.minor.app.features.dashboard

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.minor.app.care.EarCareMonitor
import com.minor.app.care.EyeSessionState
import com.minor.app.core.ProtectionBus
import com.minor.app.core.ProtectionDiagnostics
import com.minor.app.di.AppContainer
import com.minor.app.domain.model.EventType
import com.minor.app.filter.FilterState
import com.minor.app.launcher.MinorLauncherActivity
import com.minor.app.ui.animations.BouncyButton
import com.minor.app.ui.animations.PulsingShield
import com.minor.app.ui.animations.StaggeredEntry
import com.minor.app.ui.components.StatCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Guardian Home Dashboard: live shield, module controls, real-time counters, and protection feed. */
@Composable
fun GuardianDashboardScreen(
    onOpenWebFilter: () -> Unit,
    onOpenScreenTime: () -> Unit,
    onOpenEyeCare: () -> Unit,
    onOpenEarCare: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenDiagnostics: () -> Unit
) {
    val container = AppContainer.get()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var blocks by remember { mutableIntStateOf(0) }
    var words by remember { mutableIntStateOf(0) }
    var intruders by remember { mutableIntStateOf(0) }
    var events by remember { mutableStateOf(listOf<com.minor.app.domain.model.ProtectionEvent>()) }
    var childMode by remember { mutableStateOf(false) }
    var protectionOn by remember { mutableStateOf(true) }

    val dns by FilterState.state.collectAsState()
    val eye by EyeSessionState.state.collectAsState()
    val ear by EarCareMonitor.state.collectAsState()
    val vision by ProtectionDiagnostics.state.collectAsState()

    LaunchedEffect(Unit) {
        val s = container.eventLog.todayStats()
        blocks = s.first; words = s.second; intruders = s.third
        events = container.eventLog.readRecent(30)
    }
    LaunchedEffect(Unit) { container.prefs.childMode.collect { childMode = it } }
    LaunchedEffect(Unit) { container.prefs.protectionOn.collect { protectionOn = it } }

    DisposableEffect(Unit) {
        val job = kotlinx.coroutines.CoroutineScope(Dispatchers.Default).launch {
            ProtectionBus.events.collect {
                val s = container.eventLog.todayStats()
                blocks = s.first; words = s.second; intruders = s.third
                events = container.eventLog.readRecent(30)
            }
        }
        onDispose { job.cancel() }
    }

    LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                PulsingShield(active = protectionOn)
                Text(
                    if (protectionOn) "MINOR v3 Protection Active" else "MINOR Protection Paused",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Master Shield", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.width(8.dp))
                        Switch(checked = protectionOn, onCheckedChange = { on ->
                            protectionOn = on
                            scope.launch(Dispatchers.IO) { container.prefs.setProtectionOn(on) }
                        })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Child Launcher", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.width(8.dp))
                        Switch(checked = childMode, onCheckedChange = { on ->
                            childMode = on
                            scope.launch(Dispatchers.IO) { container.prefs.setChildMode(on) }
                            if (on) ctx.startActivity(Intent(ctx, MinorLauncherActivity::class.java))
                        })
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Live Module Status", style = MaterialTheme.typography.titleSmall)
                    Text("• In-App & Social AI Shield: ${if (vision.connected) "Active" else "Enable in Accessibility"}", style = MaterialTheme.typography.bodySmall)
                    Text("• Adult Domain DNS Filter: ${dns.phase}", style = MaterialTheme.typography.bodySmall)
                    Text("• Eye Care (<30 cm guard): ${if (eye.active) eye.phase else "Tap Eye Care to start"}", style = MaterialTheme.typography.bodySmall)
                    Text("• Ear Care (Safe Volume): ${if (ear.active) "Active (${ear.thresholdPct}% cap)" else "Off"}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Visual Blocks", blocks, "", Icons.Default.GppGood, Modifier.weight(1f))
                StatCard("Web & Text Blocks", words, "", Icons.Default.Warning, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Intruders", intruders, "", Icons.Default.Security, Modifier.weight(1f))
                StatCard("Modules", 8, " active", Icons.Default.Schedule, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                BouncyButton(onClick = onOpenWebFilter, modifier = Modifier.weight(1f)) { Text("Web Filter") }
                BouncyButton(onClick = onOpenEyeCare, modifier = Modifier.weight(1f)) { Text("Eye Care") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                BouncyButton(onClick = onOpenEarCare, modifier = Modifier.weight(1f)) { Text("Ear Care") }
                BouncyButton(onClick = onOpenScreenTime, modifier = Modifier.weight(1f)) { Text("Screen Time") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                BouncyButton(onClick = onOpenSecurity, modifier = Modifier.weight(1f)) { Text("Security") }
                BouncyButton(onClick = onOpenProfiles, modifier = Modifier.weight(1f)) { Text("Guardian PIN") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                BouncyButton(onClick = onOpenSettings, modifier = Modifier.weight(1f)) { Text("Settings") }
                BouncyButton(onClick = onOpenDiagnostics, modifier = Modifier.weight(1f)) { Text("Diagnostics") }
            }
        }
        item { Section("Live Protection Feed") }
        items(events.take(15)) { e -> StaggeredEntry(index = events.indexOf(e)) { EventRow(e) } }
    }
}

@Composable
private fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun EventRow(e: com.minor.app.domain.model.ProtectionEvent) {
    ElevatedCard(shape = RoundedCornerShape(16), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                when (e.type) {
                    EventType.IMAGE_BLURRED, EventType.VIDEO_PAUSED -> Icons.Default.GppGood
                    EventType.WORD_BLOCKED -> Icons.Default.Warning
                    EventType.INTRUDER -> Icons.Default.Security
                    else -> Icons.Default.Schedule
                }, contentDescription = null
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                val label = when (e.type) {
                    EventType.IMAGE_BLURRED -> "Visual NSFW shield"
                    EventType.WORD_BLOCKED -> "Adult domain / explicit text blocked"
                    EventType.EYE_WARNING -> "Eye-distance alert"
                    EventType.EAR_WARNING -> "Safe-volume alert"
                    EventType.TIME_LIMIT -> "Screen-time limit enforced"
                    EventType.INTRUDER -> "Intruder PIN attempt"
                    else -> e.type.name.lowercase().replace('_', ' ')
                }
                Text("$label • ${e.sourceApp.substringAfterLast('.')}", style = MaterialTheme.typography.bodyMedium)
                if (e.detail.isNotBlank())
                    Text(e.detail, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
        }
    }
}
