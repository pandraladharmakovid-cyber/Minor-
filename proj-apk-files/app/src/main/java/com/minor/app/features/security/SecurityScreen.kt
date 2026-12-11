package com.minor.app.features.security

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.minor.app.di.AppContainer
import com.minor.app.services.AdminReceiver

@Composable
fun SecurityScreen() {
    val context = LocalContext.current
    val manager = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    val component = remember { ComponentName(context, AdminReceiver::class.java) }
    var active by remember { mutableStateOf(manager.isAdminActive(component)) }
    var intrudersToday by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }

    val adminLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        active = manager.isAdminActive(component)
        message = if (active) "Device Admin & Intruder Protection enabled!" else "Device Admin was not activated."
    }

    LaunchedEffect(Unit) {
        intrudersToday = AppContainer.get().eventLog.todayStats().third
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Security & Intruder Protection", style = MaterialTheme.typography.headlineSmall)
        Text("Protects MINOR against unauthorized tampering, logs wrong Guardian PIN attempts, and records lockscreen intruder attempts when Device Admin is active.")

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (active) "🛡️ Device Admin Protection: ACTIVE" else "Device Admin Protection: OFF",
                    style = MaterialTheme.typography.titleMedium)
                Text("Intruder attempts detected today: $intrudersToday")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!active) {
                Button(onClick = {
                    try {
                        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, component)
                            putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                                "Enable MINOR Device Admin to deter unauthorized uninstallation and detect wrong lockscreen PIN attempts.")
                        }
                        adminLauncher.launch(intent)
                    } catch (_: Exception) {
                        message = "Open Android Settings → Security → Device admin apps to enable MINOR."
                    }
                }) { Text("Enable Device Admin") }
            } else {
                OutlinedButton(onClick = {
                    try {
                        manager.removeActiveAdmin(component)
                        active = manager.isAdminActive(component)
                        message = "Device Admin disabled."
                    } catch (_: Exception) {
                        message = "Open Android Settings → Device admin apps to disable."
                    }
                }) { Text("Disable Device Admin") }
            }
            OutlinedButton(onClick = {
                active = manager.isAdminActive(component)
                intrudersToday = AppContainer.get().eventLog.todayStats().third
            }) { Text("Refresh") }
        }
        if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.primary)
    }
}
