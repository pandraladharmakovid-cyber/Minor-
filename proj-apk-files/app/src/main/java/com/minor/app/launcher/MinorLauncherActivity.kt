package com.minor.app.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.minor.app.MainActivity
import com.minor.app.di.AppContainer
import com.minor.app.guardian.AllowedApps
import com.minor.app.ui.theme.MinorTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A curated launcher, not Android device-owner lock task mode. */
class MinorLauncherActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val raw by AppContainer.get().prefs.allowedApps.collectAsState(initial = "")
            var apps by remember { mutableStateOf(emptyList<AllowedApps.Item>()) }
            var note by remember { mutableStateOf("") }
            LaunchedEffect(raw) {
                apps = withContext(Dispatchers.IO) {
                    val allowed = AllowedApps.parse(raw)
                    AllowedApps.installed(this@MinorLauncherActivity).filter { it.packageName in allowed }
                }
            }
            MinorTheme(parentMode = false) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Your apps 🌈", style = MaterialTheme.typography.headlineSmall)
                        Text("Only apps chosen in MINOR appear here. This launcher does not lock the device.")
                        OutlinedButton(onClick = { startActivity(Intent(this@MinorLauncherActivity, MainActivity::class.java)) }) { Text("Guardian controls") }
                        if (apps.isEmpty()) Text("No apps selected. A guardian can choose apps in Settings → Launcher apps.")
                        if (note.isNotBlank()) Text(note)
                        LazyVerticalGrid(columns = GridCells.Fixed(3), modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(apps, key = { it.packageName }) { app ->
                                ElevatedCard(Modifier.fillMaxWidth().clickable {
                                    val intent = packageManager.getLaunchIntentForPackage(app.packageName)
                                    if (intent == null) note = "App is no longer available."
                                    else try { startActivity(intent) } catch (_: Exception) { note = "Could not open app." }
                                }) {
                                    Box(Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(12.dp), contentAlignment = Alignment.Center) {
                                        Text(app.label, maxLines = 2)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
