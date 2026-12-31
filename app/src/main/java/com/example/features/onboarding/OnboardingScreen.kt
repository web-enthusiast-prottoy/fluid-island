package com.example.features.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.model.IslandSettings
import com.example.core.model.IslandState
import com.example.core.model.SystemStatus
import com.example.core.permissions.PermissionHealth
import com.example.features.SettingsViewModel
import com.example.features.components.*

@Composable
fun OnboardingScreen(
    viewModel: SettingsViewModel,
    settings: IslandSettings,
    health: PermissionHealth,
    islandState: IslandState,
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    val totalSteps = 9
    val previewMode by viewModel.previewMode.collectAsState()

    val runtimePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissions()
    }

    Scaffold(
        topBar = {
            SettingsTopBar(title = "Setup Fluid Island (${step + 1}/$totalSteps)")
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LinearProgressIndicator(
                progress = { (step + 1) / totalSteps.toFloat() },
                modifier = Modifier.fillMaxWidth()
            )

            when (step) {
                0 -> {
                    Text(
                        text = "Native-Feel Dynamic Island for Vivo X200 Pro",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Solid black pill anchored around your front camera. Real system indicators when idle, compact alerts on arrival, tap to expand, swipe up to dismiss.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LiveIslandPreviewCard(
                        settings = settings,
                        systemStatus = SystemStatus(),
                        previewMode = previewMode,
                        onSelectPreviewMode = viewModel::setPreviewMode
                    )
                }

                1 -> {
                    PermissionStepCard(
                        title = "Notification Access",
                        description = "Required to read WhatsApp, Messenger, Gmail, and app notifications locally on-device. Fluid Island never logs or transmits message content.",
                        granted = health.notificationListenerGranted,
                        primaryButtonLabel = if (health.notificationListenerGranted) "Granted" else "Open Notification Access",
                        onPrimaryClick = { context.startActivity(viewModel.permissionManager.notificationListenerSettingsIntent()) },
                        secondaryNote = "If Android 13+ blocks the toggle for sideloaded APKs, tap App Info below -> 3-dot menu -> Allow restricted settings.",
                        onAppInfoClick = { context.startActivity(viewModel.permissionManager.appDetailsSettingsIntent()) }
                    )
                }

                2 -> {
                    PermissionStepCard(
                        title = "System Overlay Access",
                        description = "Allows Fluid Island to render above apps around the front camera cutout.",
                        granted = health.overlayGranted,
                        primaryButtonLabel = if (health.overlayGranted) "Overlay Granted" else "Grant Overlay Permission",
                        onPrimaryClick = { context.startActivity(viewModel.permissionManager.overlaySettingsIntent()) },
                        secondaryNote = "Important for Vivo OriginOS: Grant Accessibility Overlay Layer below so the island renders ABOVE clock, network, and battery icons (never reads screen content). If blocked on Android 13+, tap App Info -> 3-dot menu -> Allow restricted settings first.",
                        onAppInfoClick = { context.startActivity(viewModel.permissionManager.appDetailsSettingsIntent()) }
                    )
                    PermissionStepCard(
                        title = "Above-Status-Bar Layer (Recommended)",
                        description = "Places Fluid Island above Vivo's status bar icons so network and battery indicators don't draw on top of the island.",
                        granted = health.accessibilityServiceEnabled,
                        primaryButtonLabel = if (health.accessibilityServiceEnabled) "Above-Bar Layer Active" else "Open Accessibility Settings",
                        onPrimaryClick = {
                            viewModel.updateSettings { it.copy(useAccessibilityBackend = true) }
                            viewModel.permissionManager.launchSafely(
                                viewModel.permissionManager.accessibilitySettingsIntent()
                            )
                        },
                        secondaryNote = "Find 'Fluid Island' in Installed/Downloaded Services and enable it.",
                        onAppInfoClick = { context.startActivity(viewModel.permissionManager.appDetailsSettingsIntent()) }
                    )
                }

                3 -> {
                    Text(
                        text = "Camera Cutout Calibration",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Fine-tune horizontal and vertical alignment around your Vivo X200 Pro hole-punch camera.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LiveIslandPreviewCard(
                        settings = settings,
                        systemStatus = SystemStatus(),
                        previewMode = previewMode,
                        onSelectPreviewMode = viewModel::setPreviewMode,
                        showCalibrationGuide = true
                    )
                    SettingsGroup {
                        SettingsSliderRow(
                            title = "Idle width",
                            value = settings.appearance.idleWidthDp,
                            valueRange = 165f..260f,
                            unit = " dp",
                            onValueChange = { v -> viewModel.updateSettings { it.copy(appearance = it.appearance.copy(idleWidthDp = v)) } }
                        )
                        SettingsSliderRow(
                            title = "Camera exclusion zone",
                            value = settings.position.cameraExclusionWidthDp,
                            valueRange = 20f..64f,
                            unit = " dp",
                            onValueChange = { v -> viewModel.updateSettings { it.copy(position = it.position.copy(cameraExclusionWidthDp = v)) } }
                        )
                    }
                }

                4 -> {
                    Text(
                        text = "System Indicator Permissions",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Optional permissions let Fluid Island display real cellular signal bars, 4G/5G type, Bluetooth device battery, and foreground service status.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            val perms = buildList {
                                add(Manifest.permission.READ_PHONE_STATE)
                                if (Build.VERSION.SDK_INT >= 31) add(Manifest.permission.BLUETOOTH_CONNECT)
                                if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
                            }.toTypedArray()
                            runtimePermLauncher.launch(perms)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Grant Optional Indicator Permissions")
                    }
                    SettingsGroup {
                        SettingsSwitchRow(
                            title = "Phone state (5G & signal bars)",
                            checked = health.readPhoneStateGranted,
                            onCheckedChange = {}
                        )
                        SettingsSwitchRow(
                            title = "Bluetooth device status",
                            checked = health.bluetoothConnectGranted,
                            onCheckedChange = {}
                        )
                    }
                }

                5 -> {
                    Text(
                        text = "Vivo OriginOS Optimization",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    SettingsGroup {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("1. Native Origin Island: Open Settings -> Notifications & status bar -> Origin Island to disable duplicate native reminders if desired.", style = MaterialTheme.typography.bodySmall)
                            Text("2. Background Power: Allow High Background Power Consumption and Autostart for Fluid Island in Vivo iManager / Battery settings.", style = MaterialTheme.typography.bodySmall)
                            Text("3. Duplicate Banners: Disable floating heads-up banners per app in Android Notification settings while keeping shade history intact.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    OutlinedButton(
                        onClick = { context.startActivity(viewModel.permissionManager.batteryOptimizationSettingsIntent()) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open Battery Optimization Settings")
                    }
                }

                6 -> {
                    Text(
                        text = "Application Selection",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    SettingsGroup {
                        SettingsSwitchRow(
                            title = "Enable all eligible installed apps",
                            subtitle = "Inherit global compact arrival & privacy rules",
                            checked = settings.notifications.enableAllApps,
                            onCheckedChange = { v ->
                                viewModel.updateSettings { it.copy(notifications = it.notifications.copy(enableAllApps = v)) }
                            }
                        )
                        SettingsSwitchRow(
                            title = "Redact banking & OTP previews",
                            subtitle = "Hide sensitive codes and banking message bodies",
                            checked = settings.privacy.redactSensitiveContent,
                            onCheckedChange = { v ->
                                viewModel.updateSettings { it.copy(privacy = it.privacy.copy(redactSensitiveContent = v)) }
                            }
                        )
                    }
                }

                7 -> {
                    Text(
                        text = "Test Fluid Island",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Dispatch a sample WhatsApp-style event to verify compact arrival, tap-to-expand, and swipe-up dismissal.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { viewModel.sendTestNotification() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_test_button")
                    ) {
                        Text("Send Test Notification")
                    }
                    LiveIslandPreviewCard(
                        settings = settings,
                        systemStatus = SystemStatus(),
                        previewMode = previewMode,
                        onSelectPreviewMode = viewModel::setPreviewMode
                    )
                }

                8 -> {
                    Text(
                        text = "Ready to Activate",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    SettingsGroup {
                        SettingsSwitchRow(
                            title = "Overlay permission",
                            checked = health.coreOverlayReady,
                            onCheckedChange = {}
                        )
                        SettingsSwitchRow(
                            title = "Notification listener",
                            checked = health.notificationListenerGranted,
                            onCheckedChange = {}
                        )
                    }
                    Button(
                        onClick = {
                            viewModel.completeOnboarding()
                            onFinish()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_activate_button")
                    ) {
                        Text("Activate & Open Dashboard")
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (step > 0) {
                    OutlinedButton(onClick = { step-- }) {
                        Text("Previous")
                    }
                } else {
                    TextButton(
                        onClick = {
                            viewModel.completeOnboarding()
                            onFinish()
                        },
                        modifier = Modifier.testTag("onboarding_skip_button")
                    ) {
                        Text("Skip for now")
                    }
                }

                if (step < totalSteps - 1) {
                    Button(
                        onClick = {
                            viewModel.refreshPermissions()
                            step++
                        },
                        modifier = Modifier.testTag("onboarding_next_button")
                    ) {
                        Text("Next")
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionStepCard(
    title: String,
    description: String,
    granted: Boolean,
    primaryButtonLabel: String,
    onPrimaryClick: () -> Unit,
    secondaryNote: String,
    onAppInfoClick: () -> Unit
) {
    SettingsGroup {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                    contentDescription = null,
                    tint = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onPrimaryClick, modifier = Modifier.fillMaxWidth()) {
                Text(primaryButtonLabel)
            }
            Text(secondaryNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onAppInfoClick) {
                Text("Open System Settings / App Info")
            }
        }
    }
}
