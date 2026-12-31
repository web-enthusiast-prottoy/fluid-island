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

            SettingsSectionHeader("Camera Cutout Detection")
            SettingsGroup {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = diagnostics.detectedCutoutSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Auto-detect DisplayCutout bounds",
                    subtitle = "Uses Android WindowInsets DisplayCutout when exposed",
                    checked = pos.autoDetectCamera,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(position = it.position.copy(autoDetectCamera = v)) } }
                )
            }

            SettingsSectionHeader("Drag & Fine Nudge Calibration")
            SettingsGroup {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .height(96.dp)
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
                                            verticalOffsetDp = (it.position.verticalOffsetDp + dragAmount.y * 0.2f).coerceIn(-40f, 120f)
                                        )
                                    )
                                }
                            }
                        }
                        .testTag("drag_calibration_pad"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Drag here to shift real overlay\nX: ${pos.horizontalOffsetDp.toInt()} dp   Y: ${pos.verticalOffsetDp.toInt()} dp",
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
                        onClick = { viewModel.updateSettings { it.copy(position = it.position.copy(horizontalOffsetDp = it.position.horizontalOffsetDp - 1f)) } },
                        modifier = Modifier.weight(1f)
                    ) { Text("X -1dp") }
                    OutlinedButton(
                        onClick = { viewModel.updateSettings { it.copy(position = it.position.copy(horizontalOffsetDp = it.position.horizontalOffsetDp + 1f)) } },
                        modifier = Modifier.weight(1f)
                    ) { Text("X +1dp") }
                    OutlinedButton(
                        onClick = { viewModel.updateSettings { it.copy(position = it.position.copy(verticalOffsetDp = it.position.verticalOffsetDp - 1f)) } },
                        modifier = Modifier.weight(1f)
                    ) { Text("Y -1dp") }
                    OutlinedButton(
                        onClick = { viewModel.updateSettings { it.copy(position = it.position.copy(verticalOffsetDp = it.position.verticalOffsetDp + 1f)) } },
                        modifier = Modifier.weight(1f)
                    ) { Text("Y +1dp") }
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

            SettingsSectionHeader("Vivo OriginOS Compatibility Mode")
            SettingsGroup {
                SettingsSegmentedRow(
                    title = "Placement & coexistence strategy",
                    options = CompatibilityMode.entries,
                    selected = pos.compatibilityMode,
                    label = { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
                    onSelect = { mode -> viewModel.updateSettings { it.copy(position = it.position.copy(compatibilityMode = mode)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Use Accessibility overlay backend (optional)",
                    subtitle = "Uses TYPE_ACCESSIBILITY_OVERLAY instead of TYPE_APPLICATION_OVERLAY. Never reads screen content.",
                    checked = settings.useAccessibilityBackend,
                    onCheckedChange = { v ->
                        viewModel.updateSettings { it.copy(useAccessibilityBackend = v) }
                        if (v) {
                            context.startActivity(viewModel.permissionManager.accessibilitySettingsIntent())
                        }
                    }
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
