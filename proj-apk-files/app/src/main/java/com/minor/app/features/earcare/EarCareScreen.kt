package com.minor.app.features.earcare

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.minor.app.care.EarCareMonitor
import com.minor.app.di.AppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Background-persistent safe listening & headphone volume cap screen. */
@Composable
fun EarCareScreen() {
    val context = LocalContext.current
    val prefs = AppContainer.get().prefs
    val scope = rememberCoroutineScope()
    val snap by EarCareMonitor.state.collectAsState()

    LaunchedEffect(Unit) {
        while (true) {
            EarCareMonitor.tickFromBackground(context)
            delay(1000L)
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Ear Care · Safe Volume Guard", style = MaterialTheme.typography.headlineSmall)
        Text("Protects your child's hearing in the background across YouTube, Instagram, music, and games — automatically capping unsafe headphone volume and reminding them to take listening breaks.")

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Ear Care Protection", style = MaterialTheme.typography.titleMedium)
                    Switch(checked = snap.active, onCheckedChange = { on ->
                        scope.launch(Dispatchers.IO) { prefs.setEarCare(on) }
                    })
                }
                Text("Current media volume: ${snap.volumePct}%", style = MaterialTheme.typography.titleLarge)
                Text(if (snap.musicPlaying) "🎵 Media playback: active" else "Media playback: idle")
                Text(if (snap.headphonesConnected) "🎧 Headphones / earbuds connected" else "🔈 Speaker mode (no headphones detected)")
                Text("Loud-listening time tracked: ${snap.elapsedMs / 60_000L} min (${(snap.elapsedMs / 1000L) % 60}s)  •  Alerts: ${snap.warningsCount}")
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = snap.autoLower, onCheckedChange = { on ->
                scope.launch(Dispatchers.IO) { prefs.setEarAutoLower(on) }
            })
            Text("Automatically lower unsafe volume back to safe limit (${snap.thresholdPct}%)")
        }

        Text("Safe volume ceiling: ${snap.thresholdPct}% (WHO recommends <= 60–65% on headphones)")
        Slider(
            value = snap.thresholdPct.toFloat(),
            onValueChange = { v -> scope.launch(Dispatchers.IO) { prefs.setEarThreshold(v.toInt()) } },
            valueRange = 30f..85f,
            steps = 10
        )

        Text("Listening break reminder after ${snap.breakMinutes} minutes")
        Slider(
            value = snap.breakMinutes.toFloat(),
            onValueChange = { v -> scope.launch(Dispatchers.IO) { prefs.setEarBreakMin(v.toInt()) } },
            valueRange = 15f..90f,
            steps = 4
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { scope.launch(Dispatchers.IO) { prefs.setEarCare(!snap.active) } }) {
                Text(if (snap.active) "Pause Ear Care" else "Enable Ear Care")
            }
            OutlinedButton(onClick = { EarCareMonitor.resetTimer() }) { Text("Reset Timer") }
        }
    }
}
