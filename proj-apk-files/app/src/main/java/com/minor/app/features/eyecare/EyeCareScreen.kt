package com.minor.app.features.eyecare

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.minor.app.care.EyeCalibration
import com.minor.app.care.EyeCareService
import com.minor.app.care.EyeSessionState

@Composable
fun EyeCareScreen() {
    val context = LocalContext.current
    val state by EyeSessionState.state.collectAsState()
    var accepted by remember { mutableStateOf(true) }
    var referenceCm by remember { mutableFloatStateOf(30f) }
    var calibration by remember { mutableStateOf(EyeCalibration.load(context)) }
    var message by remember { mutableStateOf("") }

    fun startEyeService() {
        try {
            EyeSessionState.update { it.copy(phase = "Starting", detail = "Opening front camera") }
            ContextCompat.startForegroundService(context, Intent(context, EyeCareService::class.java).setAction(EyeCareService.ACTION_START))
            message = "Eye-care distance monitor started! Switch to any app — MINOR will warn if held closer than 30 cm."
        } catch (e: Exception) {
            EyeSessionState.update { it.copy(phase = "Error", active = false, detail = "Camera service could not start") }
            message = "Start failed: ${e.javaClass.simpleName}"
        }
    }

    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startEyeService()
        else message = "Camera permission is required for eye-distance detection."
    }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        message = if (granted) "Notification alerts enabled." else "Allow overlay permission to display banners over other apps."
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Eye Care · Safe Viewing Distance", style = MaterialTheme.typography.headlineSmall)
        Text("Automatically warns with an on-screen banner and gentle vibration whenever the phone is held closer than 30 cm to your child's eyes. Works across YouTube, games, and browsers. All camera frames are processed strictly on-device and never stored.")

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Status: ${state.phase}", style = MaterialTheme.typography.titleMedium)
                Text(state.detail)
                Text("Too-close alerts triggered: ${state.warnings}", style = MaterialTheme.typography.bodySmall)
                Text(if (calibration == null) "Mode: Automatic camera-optics distance (ready immediately)"
                     else "Mode: Fine-tuned (${calibration!!.referenceCm} cm reference, ${calibration!!.rotation}°)")
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = accepted, onCheckedChange = { accepted = it })
            Text("Allow local front-camera distance monitoring while screen is on.")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (!accepted) { message = "Please enable the camera consent checkbox above."; return@Button }
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                    cameraPermission.launch(Manifest.permission.CAMERA); return@Button
                }
                startEyeService()
            }, enabled = !state.active) { Text("Start Eye Care") }
            OutlinedButton(onClick = {
                context.stopService(Intent(context, EyeCareService::class.java))
                EyeSessionState.update { it.copy(active = false, phase = "Stopped", detail = "Stopped by guardian", fraction = 0f) }
            }) { Text("Stop") }
        }
        if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.primary)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!Settings.canDrawOverlays(context)) {
                OutlinedButton(onClick = {
                    try { context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))) }
                    catch (_: Exception) { message = "Allow 'Display over other apps' in Android Settings." }
                }) { Text("Enable Banner Overlay") }
            }
            if (Build.VERSION.SDK_INT >= 33) {
                OutlinedButton(onClick = { notifications.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("Enable Alert Notifications") }
            }
        }

        Text("Optional fine-tuning", style = MaterialTheme.typography.titleMedium)
        Text("Eye Care works automatically out of the box. Optionally hold the phone at ${referenceCm.toInt()} cm while facing the camera and tap Fine-tune for device-specific precision.")
        Slider(value = referenceCm, onValueChange = { referenceCm = it }, valueRange = 25f..60f, steps = 6)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val age = SystemClock.elapsedRealtime() - state.lastFaceAt
                if (!state.active || state.fraction <= 0f || age !in 0L..2500L) {
                    message = "Start Eye Care first and face the front camera in normal light."
                } else try {
                    EyeCalibration.save(context, state.fraction, state.rotation, referenceCm.toInt())
                    calibration = EyeCalibration.load(context)
                    message = "Saved ${referenceCm.toInt()} cm fine-tuning!"
                } catch (_: Exception) { message = "Could not save fine-tuning." }
            }) { Text("Fine-tune at ${referenceCm.toInt()} cm") }
            if (calibration != null) {
                OutlinedButton(onClick = {
                    runCatching { EyeCalibration.clear(context); calibration = null; message = "Switched back to automatic distance mode." }
                }) { Text("Use Automatic Mode") }
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}
