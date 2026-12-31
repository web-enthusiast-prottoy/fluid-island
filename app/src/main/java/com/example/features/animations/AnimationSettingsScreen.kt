package com.example.features.animations

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.model.*
import com.example.features.SettingsViewModel
import com.example.features.components.*

@Composable
fun AnimationSettingsScreen(
    viewModel: SettingsViewModel,
    settings: IslandSettings,
    onBack: () -> Unit
) {
    val anim = settings.animation
    val previewMode by viewModel.previewMode.collectAsState()

    Scaffold(
        topBar = {
            SettingsTopBar(
                title = "Animations & Haptics",
                onBack = onBack,
                onReset = { viewModel.resetSection("animations") }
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
                onSelectPreviewMode = viewModel::setPreviewMode
            )

            OutlinedButton(
                onClick = {
                    val next = if (previewMode == PreviewPresetMode.EXPANDED) PreviewPresetMode.COMPACT else PreviewPresetMode.EXPANDED
                    viewModel.setPreviewMode(next)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Replay Morph Transition")
            }

            SettingsSectionHeader("Motion Presets")
            SettingsGroup {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AnimationPreset.entries.chunked(3).forEach { rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowPresets.forEach { preset ->
                                FilterChip(
                                    selected = anim.preset == preset,
                                    onClick = {
                                        viewModel.updateSettings {
                                            it.copy(
                                                animation = it.animation.copy(
                                                    preset = preset,
                                                    stiffness = preset.stiffness,
                                                    dampingRatio = preset.dampingRatio,
                                                    speedScale = preset.speedScale,
                                                    contentFadeDurationMs = preset.contentFadeMs,
                                                    contentEntryDelayMs = preset.contentEntryDelayMs,
                                                    contentInitialScale = preset.initialScale
                                                )
                                            )
                                        }
                                    },
                                    label = { Text(preset.displayName, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            SettingsSectionHeader("Spring Physics Tuning")
            SettingsGroup {
                SettingsSliderRow(
                    title = "Spring stiffness",
                    value = anim.stiffness,
                    valueRange = 180f..1000f,
                    onValueChange = { v ->
                        viewModel.updateSettings { it.copy(animation = it.animation.copy(preset = AnimationPreset.CUSTOM, stiffness = v)) }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSliderRow(
                    title = "Damping ratio (lower = more bounce)",
                    value = anim.dampingRatio,
                    valueRange = 0.50f..1.0f,
                    formatValue = { String.format("%.2f", it) },
                    onValueChange = { v ->
                        viewModel.updateSettings { it.copy(animation = it.animation.copy(preset = AnimationPreset.CUSTOM, dampingRatio = v)) }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSliderRow(
                    title = "Animation speed scale",
                    value = anim.speedScale,
                    valueRange = 0.5f..1.8f,
                    formatValue = { String.format("%.2fx", it) },
                    onValueChange = { v ->
                        viewModel.updateSettings { it.copy(animation = it.animation.copy(preset = AnimationPreset.CUSTOM, speedScale = v)) }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSliderRow(
                    title = "Gesture drag resistance",
                    value = anim.gestureResistance,
                    valueRange = 0.1f..0.85f,
                    formatValue = { String.format("%.2f", it) },
                    onValueChange = { v ->
                        viewModel.updateSettings { it.copy(animation = it.animation.copy(gestureResistance = v)) }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSliderRow(
                    title = "Swipe-up dismiss threshold",
                    value = anim.swipeUpThresholdDp,
                    valueRange = 14f..54f,
                    unit = " dp",
                    onValueChange = { v ->
                        viewModel.updateSettings { it.copy(animation = it.animation.copy(swipeUpThresholdDp = v)) }
                    }
                )
            }

            SettingsSectionHeader("Haptics, Accessibility & Refresh Rate")
            SettingsGroup {
                SettingsSwitchRow(
                    title = "Haptic feedback on transitions",
                    checked = anim.hapticsEnabled,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(animation = it.animation.copy(hapticsEnabled = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Respect system reduced motion",
                    checked = anim.respectReducedMotion,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(animation = it.animation.copy(respectReducedMotion = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSegmentedRow(
                    title = "Preferred refresh rate",
                    options = RefreshRatePreference.entries,
                    selected = anim.refreshRatePreference,
                    label = {
                        when (it) {
                            RefreshRatePreference.AUTO -> "Auto"
                            RefreshRatePreference.HZ_60 -> "60 Hz"
                            RefreshRatePreference.HZ_120 -> "120 Hz"
                        }
                    },
                    onSelect = { pref -> viewModel.updateSettings { it.copy(animation = it.animation.copy(refreshRatePreference = pref)) } }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
