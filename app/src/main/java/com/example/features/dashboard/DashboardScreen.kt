package com.example.features.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.diagnostics.DiagnosticsSnapshot
import com.example.core.model.IslandSettings
import com.example.core.model.IslandState
import com.example.core.model.SystemStatus
import com.example.core.permissions.PermissionHealth
import com.example.features.SettingsViewModel
import com.example.features.components.*
import com.example.navigation.Routes

@Composable
fun DashboardScreen(
    viewModel: SettingsViewModel,
    settings: IslandSettings,
    health: PermissionHealth,
    diagnostics: DiagnosticsSnapshot,
    islandState: IslandState,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val previewMode by viewModel.previewMode.collectAsState()
    val banner by viewModel.statusBanner.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(banner) {
        banner?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.dismissBanner()
        }
    }

    val systemStatus = when (islandState) {
        is IslandState.Idle -> islandState.systemStatus
        is IslandState.Compact -> islandState.systemStatus
        is IslandState.Expanded -> islandState.systemStatus
        is IslandState.LiveActivity -> islandState.systemStatus
        is IslandState.MultipleActivities -> islandState.systemStatus
        is IslandState.Hidden -> islandState.systemStatus
    }

    Scaffold(
        topBar = { SettingsTopBar(title = "Fluid Island") },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Master toggle & Quick Pause
            SettingsGroup {
                SettingsSwitchRow(
                    title = "Enable Fluid Island",
                    subtitle = if (settings.quickPausedUntilMs > System.currentTimeMillis()) {
                        "Quick paused temporarily"
                    } else if (diagnostics.serviceRunning) {
                        "Overlay active (${diagnostics.activeBackend.label})"
                    } else {
                        "Overlay service stopped"
                    },
                    checked = settings.enabled,
                    onCheckedChange = viewModel::toggleMasterEnabled,
                    testTag = "master_enable_switch"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isPaused = settings.quickPausedUntilMs > System.currentTimeMillis()
                    OutlinedButton(
                        onClick = { viewModel.quickPause(if (isPaused) 0 else 15) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_pause_button")
                    ) {
                        Text(if (isPaused) "Resume Now" else "Pause 15m", maxLines = 1)
                    }
                    Button(
                        onClick = { viewModel.sendTestNotification() },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_notification_button")
                    ) {
                        Text("Test Alert", maxLines = 1)
                    }
                }
            }

            // Live Interactive Canvas Preview
            LiveIslandPreviewCard(
                settings = settings,
                systemStatus = systemStatus,
                previewMode = previewMode,
                onSelectPreviewMode = viewModel::setPreviewMode
            )

            // Health & Permissions
            SettingsSectionHeader("Service & Permission Health")
            val aboveStatusBarActive = health.accessibilityServiceEnabled && settings.useAccessibilityBackend
            if (!aboveStatusBarActive) {
                SettingsGroup {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Fix Status Bar Overlap (Vivo OriginOS)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = "Standard overlay draws behind clock, network, and battery icons. Enable Fluid Island in Accessibility Settings so the island renders IN FRONT of the status bar (never reads screen content). If blocked on Android 13+, tap App Info -> 3-dot menu -> Allow restricted settings first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    viewModel.updateSettings { it.copy(useAccessibilityBackend = true) }
                                    viewModel.permissionManager.launchSafely(
                                        viewModel.permissionManager.accessibilitySettingsIntent()
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("fix_overlap_accessibility_button")
                            ) {
                                Text("Enable Above-Bar Layer", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.permissionManager.launchSafely(
                                        viewModel.permissionManager.appDetailsSettingsIntent()
                                    )
                                }
                            ) {
                                Text("App Info", maxLines = 1)
                            }
                        }
                    }
                }
            }
            SettingsGroup {
                HealthRow(
                    label = "Overlay permission",
                    ok = health.coreOverlayReady,
                    actionLabel = if (health.coreOverlayReady) "Ready" else "Grant",
                    onAction = { context.startActivity(viewModel.permissionManager.overlaySettingsIntent()) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                HealthRow(
                    label = "Above-status-bar layer",
                    ok = aboveStatusBarActive,
                    actionLabel = if (aboveStatusBarActive) "Above bar" else "Fix Overlap",
                    onAction = {
                        viewModel.updateSettings { it.copy(useAccessibilityBackend = true) }
                        viewModel.permissionManager.launchSafely(
                            viewModel.permissionManager.accessibilitySettingsIntent()
                        )
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                HealthRow(
                    label = "Notification listener",
                    ok = health.notificationListenerGranted,
                    actionLabel = if (health.notificationListenerGranted) "Connected" else "Enable",
                    onAction = { context.startActivity(viewModel.permissionManager.notificationListenerSettingsIntent()) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                HealthRow(
                    label = "Battery optimization",
                    ok = health.ignoringBatteryOptimizations,
                    actionLabel = if (health.ignoringBatteryOptimizations) "Unrestricted" else "Optimize",
                    onAction = { context.startActivity(viewModel.permissionManager.batteryOptimizationSettingsIntent()) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.restartOverlayService() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Restart Service", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { viewModel.startBuiltInTimer(180L, "Focus Timer") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("3m Timer", maxLines = 1)
                    }
                }
            }

            // Customization Sections
            SettingsSectionHeader("Customization")
            SettingsGroup {
                SettingsNavigationRow(
                    title = "Appearance",
                    subtitle = "Dimensions, corner radius, colors, typography, icons",
                    icon = Icons.Outlined.Palette,
                    onClick = { onNavigate(Routes.APPEARANCE) },
                    testTag = "nav_appearance"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsNavigationRow(
                    title = "Position & Calibration",
                    subtitle = "Camera cutout alignment, offsets, Vivo compatibility mode",
                    icon = Icons.Outlined.CenterFocusStrong,
                    onClick = { onNavigate(Routes.POSITIONING) },
                    testTag = "nav_positioning",
                    trailingBadge = settings.position.compatibilityMode.name.lowercase().replaceFirstChar { it.uppercase() }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsNavigationRow(
                    title = "System Indicators",
                    subtitle = "Reorder cellular, Wi-Fi, 5G, battery & charging icons",
                    icon = Icons.Outlined.SignalCellularAlt,
                    onClick = { onNavigate(Routes.INDICATORS) },
                    testTag = "nav_indicators"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsNavigationRow(
                    title = "Notifications & Per-App Rules",
                    subtitle = "Arrival duration, truncation, queue, per-app overrides",
                    icon = Icons.Outlined.Notifications,
                    onClick = { onNavigate(Routes.NOTIFICATIONS) },
                    testTag = "nav_notifications"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsNavigationRow(
                    title = "Animations & Haptics",
                    subtitle = "Spring stiffness, damping, presets, reduced motion",
                    icon = Icons.Outlined.Animation,
                    onClick = { onNavigate(Routes.ANIMATIONS) },
                    testTag = "nav_animations",
                    trailingBadge = settings.animation.preset.displayName
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsNavigationRow(
                    title = "Gestures",
                    subtitle = "Tap, double tap, long press, directional swipes",
                    icon = Icons.Outlined.TouchApp,
                    onClick = { onNavigate(Routes.GESTURES) },
                    testTag = "nav_gestures"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsNavigationRow(
                    title = "Live Activities",
                    subtitle = "Music, timer, flashlight, Bluetooth, calls, progress",
                    icon = Icons.Outlined.Equalizer,
                    onClick = { onNavigate(Routes.LIVE_ACTIVITIES) },
                    testTag = "nav_live_activities"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsNavigationRow(
                    title = "Visibility & Profiles",
                    subtitle = "Gaming, Work, Driving, Sleep, Privacy & auto-triggers",
                    icon = Icons.Outlined.Layers,
                    onClick = { onNavigate(Routes.PROFILES) },
                    testTag = "nav_profiles",
                    trailingBadge = settings.activeProfile.displayName
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsNavigationRow(
                    title = "Privacy, Backup & Diagnostics",
                    subtitle = "Lock screen redaction, JSON import/export, diagnostics",
                    icon = Icons.Outlined.Security,
                    onClick = { onNavigate(Routes.PRIVACY_BACKUP) },
                    testTag = "nav_privacy"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsNavigationRow(
                    title = "Guided Setup Wizard",
                    subtitle = "Re-run onboarding & Vivo OriginOS setup checklist",
                    icon = Icons.Outlined.Tune,
                    onClick = { onNavigate(Routes.ONBOARDING) },
                    testTag = "nav_onboarding"
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun HealthRow(
    label: String,
    ok: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatusDot(active = ok)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onAction) {
            Text(actionLabel)
        }
    }
}
