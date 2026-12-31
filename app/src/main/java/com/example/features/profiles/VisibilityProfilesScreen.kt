package com.example.features.profiles

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.model.IslandSettings
import com.example.core.model.ProfilePreset
import com.example.features.SettingsViewModel
import com.example.features.components.*

@Composable
fun VisibilityProfilesScreen(
    viewModel: SettingsViewModel,
    settings: IslandSettings,
    onBack: () -> Unit
) {
    val vis = settings.visibility
    val prof = settings.profileConfig

    Scaffold(
        topBar = {
            SettingsTopBar(
                title = "Visibility & Profiles",
                onBack = onBack,
                onReset = { viewModel.resetSection("visibility") }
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
            SettingsSectionHeader("Active Profile")
            SettingsGroup {
                ProfilePreset.entries.forEachIndexed { idx, preset ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val selected = settings.activeProfile == preset
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .clickable { viewModel.applyProfile(preset) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.displayName,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = preset.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selected) {
                            Icon(Icons.Filled.Check, contentDescription = "Active", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            SettingsSectionHeader("Automatic Profile Triggers")
            SettingsGroup {
                SettingsSwitchRow(
                    title = "Activate on Do Not Disturb",
                    checked = prof.autoActivateOnDnd,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(profileConfig = it.profileConfig.copy(autoActivateOnDnd = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Activate on Battery Saver",
                    checked = prof.autoActivateOnBatterySaver,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(profileConfig = it.profileConfig.copy(autoActivateOnBatterySaver = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Activate while charging",
                    checked = prof.autoActivateOnCharging,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(profileConfig = it.profileConfig.copy(autoActivateOnCharging = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Schedule time window",
                    subtitle = "${prof.startHour}:00 - ${prof.endHour}:00",
                    checked = prof.autoActivateTimeWindowEnabled,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(profileConfig = it.profileConfig.copy(autoActivateTimeWindowEnabled = v)) } }
                )
            }

            SettingsSectionHeader("Screen & App Visibility")
            SettingsGroup {
                SettingsSwitchRow(
                    title = "Show on Home screen",
                    checked = vis.showOnHomeScreen,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(visibility = it.visibility.copy(showOnHomeScreen = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Show in normal apps",
                    checked = vis.showInNormalApps,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(visibility = it.visibility.copy(showInNormalApps = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Show in fullscreen apps",
                    checked = vis.showInFullscreen,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(visibility = it.visibility.copy(showInFullscreen = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Show in landscape orientation",
                    checked = vis.showInLandscape,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(visibility = it.visibility.copy(showInLandscape = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Show on lock screen",
                    subtitle = "Disabled by default for privacy",
                    checked = vis.showOnLockScreen,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(visibility = it.visibility.copy(showOnLockScreen = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Reduce motion in Battery Saver",
                    checked = vis.reduceInBatterySaver,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(visibility = it.visibility.copy(reduceInBatterySaver = v)) } }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
