package com.example.features.positioning

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.diagnostics.DiagnosticsSnapshot
import com.example.core.model.*
import com.example.features.SettingsViewModel
import com.example.features.components.*

@Composable
fun PositioningScreen(
    viewModel: SettingsViewModel,
    settings: IslandSettings,
    diagnostics: DiagnosticsSnapshot,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val previewMode by viewModel.previewMode.collectAsState()
    val pos = settings.position

    Scaffold(
        topBar = {
            SettingsTopBar(
                title = "Position & Calibration",
                onBack = onBack,
                onReset = { viewModel.resetSection("position") }
            )
        },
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
            LiveIslandPreviewCard(
                settings = settings,
                systemStatus = SystemStatus(),
                previewMode = previewMode,
                onSelectPreviewMode = viewModel::setPreviewMode,
                showCalibrationGuide = true
            )

            SettingsSectionHeader("Top Position & Notch Placement")
            SettingsGroup {
                SettingsSliderRow(
                    title = "Top position (vertical offset)",
                    subtitle = "Move notch up (-dp) or down (+dp). Switch off status bar cover below to move the outer pill edge freely.",
                    value = pos.verticalOffsetDp,
                    valueRange = -24f..80f,
                    unit = " dp",
                    onValueChange = { v ->
                        viewModel.updateSettings { it.copy(position = it.position.copy(verticalOffsetDp = v)) }
                    },
                    testTag = "top_position_slider"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSliderRow(
                    title = "Horizontal position (X offset)",
                    value = pos.horizontalOffsetDp,
                    valueRange = -40f..40f,
                    unit = " dp",
                    onValueChange = { v ->
                        viewModel.updateSettings { it.copy(position = it.position.copy(horizontalOffsetDp = v)) }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .height(88.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                viewModel.updateSettings {
                                    it.copy(
                                        position = it.position.copy(
                                            horizontalOffsetDp = (it.position.horizontalOffsetDp + dragAmount.x * 0.2f).coerceIn(-80f, 80f),
                                            verticalOffsetDp = (it.position.verticalOffsetDp + dragAmount.y * 0.2f).coerceIn(-24f, 80f)
                                        )
                                    )
                                }
                            }
                        }
                        .testTag("drag_calibration_pad"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Drag here to shift real overlay\nX: ${pos.horizontalOffsetDp.toInt()} dp   Top Y: ${pos.verticalOffsetDp.toInt()} dp",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.updateSettings { it.copy(position = it.position.copy(verticalOffsetDp = (it.position.verticalOffsetDp - 1f).coerceIn(-24f, 80f))) } },
                        modifier = Modifier.weight(1f)
                    ) { Text("Up 1dp", maxLines = 1) }
                    OutlinedButton(
                        onClick = { viewModel.updateSettings { it.copy(position = it.position.copy(verticalOffsetDp = (it.position.verticalOffsetDp + 1f).coerceIn(-24f, 80f))) } },
                        modifier = Modifier.weight(1f)
                    ) { Text("Down 1dp", maxLines = 1) }
                    OutlinedButton(
                        onClick = { viewModel.updateSettings { it.copy(position = it.position.copy(horizontalOffsetDp = 0f, verticalOffsetDp = 0f)) } },
                        modifier = Modifier.weight(1f)
                    ) { Text("Center 0", maxLines = 1) }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSliderRow(
                    title = "Camera exclusion width",
                    value = pos.cameraExclusionWidthDp,
                    valueRange = 18f..68f,
                    unit = " dp",
                    onValueChange = { v -> viewModel.updateSettings { it.copy(position = it.position.copy(cameraExclusionWidthDp = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSliderRow(
                    title = "Safe screen margin",
                    value = pos.safeMarginDp,
                    valueRange = 0f..24f,
                    unit = " dp",
                    onValueChange = { v -> viewModel.updateSettings { it.copy(position = it.position.copy(safeMarginDp = v)) } }
                )
            }

            SettingsSectionHeader("Status Bar Layer & Hiding Native Icons")
            SettingsGroup {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Current layer: ${diagnostics.activeBackend.label}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (diagnostics.activeBackend == com.example.core.diagnostics.OverlayBackendStatus.ACCESSIBILITY_OVERLAY) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                    Text(
                        text = diagnostics.detectedCutoutSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Above-status-bar layer (Accessibility)",
                    subtitle = "Draws IN FRONT of clock, network & battery using TYPE_ACCESSIBILITY_OVERLAY. Never reads screen content.",
                    checked = settings.useAccessibilityBackend,
                    onCheckedChange = { v ->
                        viewModel.updateSettings { it.copy(useAccessibilityBackend = v) }
                        if (v) {
                            viewModel.permissionManager.launchSafely(
                                viewModel.permissionManager.accessibilitySettingsIntent()
                            )
                        }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Cover full status bar on alerts & activities",
                    subtitle = "Expands black bar edge-to-edge from top 0dp so native clock, network & battery icons stay hidden underneath",
                    checked = pos.coverStatusBarDuringAlerts,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(position = it.position.copy(coverStatusBarDuringAlerts = v)) } },
                    testTag = "cover_status_bar_alerts_switch"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Full-width Idle status bar replacement",
                    subtitle = "Hides native Vivo status bar in Idle mode and shows only Fluid Island's own indicators & optional clock",
                    checked = pos.coverStatusBarInIdle,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(position = it.position.copy(coverStatusBarInIdle = v)) } },
                    testTag = "cover_status_bar_idle_switch"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Hide incoming notification icon from top bar",
                    subtitle = "Clears native status bar notification icon immediately when shown in Fluid Island",
                    checked = settings.notifications.autoClearNativeNotificationOnShow,
                    onCheckedChange = { v ->
                        viewModel.updateSettings { it.copy(notifications = it.notifications.copy(autoClearNativeNotificationOnShow = v)) }
                    },
                    testTag = "auto_clear_native_notif_switch"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            viewModel.permissionManager.launchSafely(
                                viewModel.permissionManager.statusBarNotificationSettingsIntent()
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Vivo Status Bar Settings", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.permissionManager.launchSafely(
                                viewModel.permissionManager.accessibilitySettingsIntent()
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Accessibility Settings", maxLines = 1)
                    }
                }
            }

            SettingsSectionHeader("Camera & Compatibility Mode")
            SettingsGroup {
                SettingsSwitchRow(
                    title = "Auto-detect DisplayCutout bounds",
                    subtitle = "Uses Android WindowInsets DisplayCutout when exposed",
                    checked = pos.autoDetectCamera,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(position = it.position.copy(autoDetectCamera = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSegmentedRow(
                    title = "Placement & coexistence strategy",
                    options = CompatibilityMode.entries,
                    selected = pos.compatibilityMode,
                    label = { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
                    onSelect = { mode -> viewModel.updateSettings { it.copy(position = it.position.copy(compatibilityMode = mode)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Hide in landscape orientation",
                    checked = pos.hideInLandscape,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(position = it.position.copy(hideInLandscape = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Hide in fullscreen apps",
                    checked = pos.hideInFullscreen,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(position = it.position.copy(hideInFullscreen = v)) } }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
