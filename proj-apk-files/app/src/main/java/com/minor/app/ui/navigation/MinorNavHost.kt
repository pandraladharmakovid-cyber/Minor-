package com.minor.app.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.minor.app.features.dashboard.GuardianDashboardScreen
import com.minor.app.features.diagnostics.DiagnosticsScreen
import com.minor.app.features.earcare.EarCareScreen
import com.minor.app.features.eyecare.EyeCareScreen
import com.minor.app.features.onboarding.OnboardingScreen
import com.minor.app.features.profiles.ProfilesScreen
import com.minor.app.features.screentime.ScreenTimeScreen
import com.minor.app.features.security.SecurityScreen
import com.minor.app.features.settings.SettingsScreen
import com.minor.app.features.webfilter.WebFilterScreen
import com.minor.app.guardian.LauncherAppsScreen

/** All routes with smooth slide-fade transitions between screens. */
object Routes {
    const val ONBOARDING = "onboarding"
    const val DASHBOARD = "dashboard"
    const val SCREEN_TIME = "screentime"
    const val EYE_CARE = "eyecare"
    const val EAR_CARE = "earcare"
    const val SECURITY = "security"
    const val PROFILES = "profiles"
    const val SETTINGS = "settings"
    const val WEB_FILTER = "web_filter"
    const val LAUNCHER_APPS = "launcher_apps"
    const val DIAGNOSTICS = "diagnostics"
}

@Composable
fun MinorNavHost(startOnboarding: Boolean) {
    val nav = rememberNavController()
    val animIn = slideInHorizontally(tween(320)) { it / 5 } + fadeIn(tween(320))
    val animOut = slideOutHorizontally(tween(320)) { -it / 5 } + fadeOut(tween(320))

    NavHost(nav, startDestination = if (startOnboarding) Routes.ONBOARDING else Routes.DASHBOARD,
        enterTransition = { animIn }, exitTransition = { animOut },
        popEnterTransition = { animIn }, popExitTransition = { animOut }) {

        composable(Routes.ONBOARDING) {
            OnboardingScreen(onDone = { nav.navigate(Routes.DASHBOARD) { popUpTo(0) } })
        }
        composable(Routes.DASHBOARD) {
            GuardianDashboardScreen(
                onOpenWebFilter = { nav.navigate(Routes.WEB_FILTER) },
                onOpenScreenTime = { nav.navigate(Routes.SCREEN_TIME) },
                onOpenEyeCare = { nav.navigate(Routes.EYE_CARE) },
                onOpenEarCare = { nav.navigate(Routes.EAR_CARE) },
                onOpenSecurity = { nav.navigate(Routes.SECURITY) },
                onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                onOpenProfiles = { nav.navigate(Routes.PROFILES) },
                onOpenDiagnostics = { nav.navigate(Routes.DIAGNOSTICS) }
            )
        }
        composable(Routes.SCREEN_TIME) { ScreenTimeScreen() }
        composable(Routes.EYE_CARE) { EyeCareScreen() }
        composable(Routes.EAR_CARE) { EarCareScreen() }
        composable(Routes.SECURITY) { SecurityScreen() }
        composable(Routes.PROFILES) { ProfilesScreen() }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onOpenWebFilter = { nav.navigate(Routes.WEB_FILTER) },
                onOpenLauncherApps = { nav.navigate(Routes.LAUNCHER_APPS) },
                onOpenDiagnostics = { nav.navigate(Routes.DIAGNOSTICS) },
                onOpenSetup = { nav.navigate(Routes.ONBOARDING) }
            )
        }
        composable(Routes.WEB_FILTER) { WebFilterScreen() }
        composable(Routes.LAUNCHER_APPS) { LauncherAppsScreen() }
        composable(Routes.DIAGNOSTICS) { DiagnosticsScreen() }
    }
}
