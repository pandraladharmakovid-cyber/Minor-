package com.minor.app.features.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.minor.app.core.ProtectionDiagnostics
import com.minor.app.di.AppContainer
import com.minor.app.ui.animations.BouncyButton
import com.minor.app.ui.animations.ConfettiBurst
import com.minor.app.ui.components.SectionTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Guardian protection settings: AI sensitivity, YouTube/Instagram scanning, Web Filter, Launcher, Permissions. */
@Composable
fun SettingsScreen(
    onOpenWebFilter: () -> Unit,
    onOpenLauncherApps: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenSetup: () -> Unit
) {
    val container = AppContainer.get()
    val scope = rememberCoroutineScope()

    val protectionStatus by ProtectionDiagnostics.state.collectAsState()
    var visualScan by remember { mutableStateOf(true) }
    var sensitivity by remember { mutableIntStateOf(65) }
    var blockWords by remember { mutableStateOf(true) }
    var confetti by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) { container.prefs.visualScan.collect { visualScan = it } }
    LaunchedEffect(Unit) { container.prefs.sensitivity.collect { sensitivity = it } }
    LaunchedEffect(Unit) { container.prefs.blockWords.collect { blockWords = it } }

    Column(Modifier.fillMaxSize().padding(20.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Protection Settings ⚙️", style = MaterialTheme.typography.headlineSmall)

        SectionTitle("Permissions & System Health")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BouncyButton(onClick = onOpenSetup) { Text("Permission Checklist") }
            BouncyButton(onClick = onOpenDiagnostics) { Text("Diagnostics") }
        }

        SectionTitle("Adult Website & DNS Blocker")
        Text("950,000+ crawled adult domains + ML zero-day mirror blocker + Cloudflare Family DNS.")
        BouncyButton(onClick = onOpenWebFilter) { Text("Configure Web Filter") }

        SectionTitle("YouTube, Instagram & In-App Protection")
        Text("Scans screen frames (multi-region TFLite NSFW model) and captions/hashtags/URLs on-device to block sexual reels, shorts, search queries, and explicit pages automatically. Nothing leaves this phone.")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = visualScan, onCheckedChange = { v ->
                visualScan = v; scope.launch(Dispatchers.IO) { container.prefs.setVisualScan(v) }
            })
            Text("Enable on-device visual frame protection (YouTube / Instagram / Browsers)")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = blockWords, onCheckedChange = { v ->
                blockWords = v; scope.launch(Dispatchers.IO) { container.prefs.setBlockWords(v) }
            })
            Text("Enable crawl-trained sexual tag, URL & multilingual profanity blocker")
        }
        Text("Accessibility Shield: ${if (protectionStatus.connected) "Connected" else "Tap Permission Checklist to enable"}")
        Text("Vision Engine: ${protectionStatus.model}")
        Text("Lexical Engine: ${protectionStatus.textEngine}")
        Text("Frames analyzed: ${protectionStatus.screenshotCount} • Text/URL scans: ${protectionStatus.textScans} • Blocks: ${protectionStatus.shieldsRequested}",
            style = MaterialTheme.typography.bodySmall)

        SectionTitle("AI Sensitivity")
        Text("$sensitivity / 100 — higher catches borderline NSFW content more aggressively")
        Slider(value = sensitivity.toFloat(), onValueChange = { sensitivity = it.toInt() }, valueRange = 20f..100f)
        BouncyButton(onClick = {
            scope.launch(Dispatchers.IO) { container.prefs.setSensitivity(sensitivity) }
            confetti++
        }) { Text("Save Sensitivity") }

        SectionTitle("Kid-Safe Launcher Apps")
        Text("Choose which approved apps appear inside MINOR's Child Launcher.")
        BouncyButton(onClick = onOpenLauncherApps) { Text("Choose Allowed Apps") }
        Spacer(Modifier.height(24.dp))
    }
    ConfettiBurst(trigger = confetti)
}
