package com.example.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.features.SettingsViewModel
import com.example.features.animations.AnimationSettingsScreen
import com.example.features.appearance.AppearanceScreen
import com.example.features.appsettings.AppRulesScreen
import com.example.features.appsettings.NotificationSettingsScreen
import com.example.features.dashboard.DashboardScreen
import com.example.features.gestures.GestureSettingsScreen
import com.example.features.liveactivities.LiveActivitiesScreen
import com.example.features.onboarding.OnboardingScreen
import com.example.features.positioning.PositioningScreen
import com.example.features.privacy.PrivacyBackupScreen
import com.example.features.profiles.VisibilityProfilesScreen
import com.example.features.systemindicators.IndicatorsScreen

object Routes {
    const val ONBOARDING = "onboarding"
    const val DASHBOARD = "dashboard"
    const val APPEARANCE = "appearance"
    const val POSITIONING = "positioning"
    const val INDICATORS = "indicators"
    const val NOTIFICATIONS = "notifications"
    const val APP_RULES = "app_rules"
    const val ANIMATIONS = "animations"
    const val GESTURES = "gestures"
    const val LIVE_ACTIVITIES = "live_activities"
    const val PROFILES = "profiles"
    const val PRIVACY_BACKUP = "privacy_backup"
}

@Composable
fun FluidIslandNavHost(
    viewModel: SettingsViewModel,
    navController: NavHostController = rememberNavController()
) {
    val settings by viewModel.settings.collectAsState()
    val health by viewModel.permissionHealth.collectAsState()
    val diagnostics by viewModel.diagnostics.collectAsState()
    val islandState by viewModel.islandState.collectAsState()

    val startDestination = remember {
        if (settings.onboardingCompleted) Routes.DASHBOARD else Routes.ONBOARDING
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(
                    viewModel = viewModel,
                    settings = settings,
                    health = health,
                    islandState = islandState,
                    onFinish = {
                        navController.navigate(Routes.DASHBOARD) {
                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                        }
                    }
                )
            }

            composable(Routes.DASHBOARD) {
                DashboardScreen(
                    viewModel = viewModel,
                    settings = settings,
                    health = health,
                    diagnostics = diagnostics,
                    islandState = islandState,
                    onNavigate = { route -> navController.navigate(route) }
                )
            }

            composable(Routes.APPEARANCE) {
                AppearanceScreen(
                    viewModel = viewModel,
                    settings = settings,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.POSITIONING) {
                PositioningScreen(
                    viewModel = viewModel,
                    settings = settings,
                    diagnostics = diagnostics,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.INDICATORS) {
                IndicatorsScreen(
                    viewModel = viewModel,
                    settings = settings,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.NOTIFICATIONS) {
                NotificationSettingsScreen(
                    viewModel = viewModel,
                    settings = settings,
                    onNavigateToAppRules = { navController.navigate(Routes.APP_RULES) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.APP_RULES) {
                AppRulesScreen(
                    viewModel = viewModel,
                    settings = settings,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.ANIMATIONS) {
                AnimationSettingsScreen(
                    viewModel = viewModel,
                    settings = settings,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.GESTURES) {
                GestureSettingsScreen(
                    viewModel = viewModel,
                    settings = settings,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.LIVE_ACTIVITIES) {
                LiveActivitiesScreen(
                    viewModel = viewModel,
                    settings = settings,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.PROFILES) {
                VisibilityProfilesScreen(
                    viewModel = viewModel,
                    settings = settings,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.PRIVACY_BACKUP) {
                PrivacyBackupScreen(
                    viewModel = viewModel,
                    settings = settings,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
