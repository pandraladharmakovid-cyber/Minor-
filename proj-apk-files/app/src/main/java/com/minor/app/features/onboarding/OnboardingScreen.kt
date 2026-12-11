package com.minor.app.features.onboarding

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.minor.app.di.AppContainer
import com.minor.app.ui.animations.BouncyButton
import com.minor.app.ui.animations.ConfettiBurst
import com.minor.app.ui.animations.StaggeredEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

data class PermStep(val title: String, val how: String, val done: Boolean, val open: (Context) -> Unit)

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var confetti by remember { mutableIntStateOf(0) }
    var refreshTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun accessibilityOn(): Boolean {
        val enabled = Settings.Secure.getString(
            ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        )
        return enabled?.contains("com.minor.app") == true
    }

    fun usageAccessOn(): Boolean {
        val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        @Suppress("DEPRECATION")
        val mode: Int = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            ctx.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    val steps = remember(refreshTick) {
        listOf(
            PermStep("Enable MINOR Protection", "Accessibility shield for YouTube, Instagram, browsers & app limits", false) {
                it.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            },
            PermStep("Display Over Other Apps", "Required for instant block shields & Eye/Ear Care banners", false) {
                it.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${it.packageName}")))
            },
            PermStep("Usage Access", "Enables Screen Time reports & per-app daily limits", false) {
                it.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            },
            PermStep("Guardian Notifications", "Safety alerts & active protection status", false) {
                it.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, it.packageName))
            }
        )
    }

    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text("Welcome to MINOR 🛡️", style = MaterialTheme.typography.headlineMedium)
        Text("Grant the permissions below so every protection module can safeguard this device.", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(16.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(steps.size) { i ->
                val s = steps[i]
                StaggeredEntry(index = i) {
                    ElevatedCard(shape = RoundedCornerShape(20), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            val done = when (i) {
                                0 -> accessibilityOn()
                                1 -> Settings.canDrawOverlays(ctx)
                                2 -> usageAccessOn()
                                else -> androidx.core.app.NotificationManagerCompat.from(ctx).areNotificationsEnabled()
                            }
                            val iconColor by animateColorAsState(
                                if (done) Color(0xFF00E5CC) else Color.Gray, label = "step")
                            Icon(
                                if (done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = null, tint = iconColor
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(s.title, style = MaterialTheme.typography.titleSmall)
                                Text(s.how, style = MaterialTheme.typography.bodySmall)
                            }
                            if (!done) {
                                BouncyButton(onClick = { s.open(ctx) }) { Text("Enable") }
                            }
                        }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
            BouncyButton(onClick = {
                scope.launch(Dispatchers.IO) { AppContainer.get().prefs.setOnboardingDone(true) }
                onDone()
            }) {
                Text("Open Guardian Dashboard →")
            }
        }
    }
    val allDone = accessibilityOn() && usageAccessOn() && Settings.canDrawOverlays(ctx)
    LaunchedEffect(allDone) { if (allDone) confetti++ }
    ConfettiBurst(trigger = confetti)
}
