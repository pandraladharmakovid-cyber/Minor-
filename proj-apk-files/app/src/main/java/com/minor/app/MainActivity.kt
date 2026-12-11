package com.minor.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.minor.app.di.AppContainer
import com.minor.app.guardian.GuardianGate
import com.minor.app.ui.animations.CloudTransition
import com.minor.app.ui.navigation.MinorNavHost
import com.minor.app.ui.theme.MinorTheme

/** Guardian entry activity protected by salted Guardian PIN on every foreground session. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            val prefs = AppContainer.get().prefs
            var unlocked by remember { mutableStateOf(false) }
            var cloudPlaying by remember { mutableStateOf(false) }
            var previousChild by remember { mutableStateOf<Boolean?>(null) }
            val child by prefs.childMode.collectAsState(initial = false)
            val onboardingDone by prefs.onboardingDone.collectAsState(initial = false)
            DisposableEffect(Unit) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_STOP) unlocked = false
                }
                lifecycle.addObserver(observer)
                onDispose { lifecycle.removeObserver(observer) }
            }
            LaunchedEffect(child) {
                if (previousChild == true && !child) cloudPlaying = true
                previousChild = child
            }
            MinorTheme(parentMode = true) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize()) {
                        if (unlocked) MinorNavHost(startOnboarding = !onboardingDone)
                        else GuardianGate(onUnlocked = {
                            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) unlocked = true
                        })
                        if (cloudPlaying && unlocked) CloudTransition(Modifier.fillMaxSize()) { cloudPlaying = false }
                    }
                }
            }
        }
    }
}
