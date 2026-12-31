package com.example.features.liveactivities

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.model.IslandSettings
import com.example.features.SettingsViewModel
import com.example.features.components.*

@Composable
fun LiveActivitiesScreen(
    viewModel: SettingsViewModel,
    settings: IslandSettings,
    onBack: () -> Unit
) {
    val l = settings.liveActivities

    Scaffold(
        topBar = { SettingsTopBar(title = "Live Activities", onBack = onBack) },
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
            SettingsSectionHeader("Quick Activity Controls")
            SettingsGroup {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.startBuiltInTimer(300L, "Focus Timer") },
                        modifier = Modifier.weight(1f)
                    ) { Text("5m Timer", maxLines = 1) }
                    OutlinedButton(
                        onClick = { viewModel.toggleBuiltInTimer() },
                        modifier = Modifier.weight(1f)
                    ) { Text("Pause/Play", maxLines = 1) }
                    OutlinedButton(
                        onClick = { viewModel.stopBuiltInTimer() },
                        modifier = Modifier.weight(1f)
                    ) { Text("Stop", maxLines = 1) }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.toggleFlashlight() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Toggle Flashlight")
                    }
                }
            }

            SettingsSectionHeader("Supported Activity Providers")
            SettingsGroup {
                SettingsSwitchRow(
                    title = "Enable Live Activities",
                    checked = l.enabled,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(liveActivities = it.liveActivities.copy(enabled = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Simultaneous secondary bubble",
                    subtitle = "Displays a second compact bubble beside the main pill when space allows",
                    checked = l.enableSecondaryBubble,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(liveActivities = it.liveActivities.copy(enableSecondaryBubble = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Music & media (MediaSession)",
                    subtitle = "Spotify, YouTube Music, and active audio players",
                    checked = l.enableMusic,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(liveActivities = it.liveActivities.copy(enableMusic = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Decorative playback waveform",
                    subtitle = "Animated bars when music is playing (not audio-reactive)",
                    checked = l.showDecorativePlaybackVisualizer,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(liveActivities = it.liveActivities.copy(showDecorativePlaybackVisualizer = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Charging connection alert",
                    checked = l.enableCharging,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(liveActivities = it.liveActivities.copy(enableCharging = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Built-in countdown timer",
                    checked = l.enableTimer,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(liveActivities = it.liveActivities.copy(enableTimer = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Flashlight indicator",
                    checked = l.enableFlashlight,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(liveActivities = it.liveActivities.copy(enableFlashlight = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Bluetooth audio connection",
                    checked = l.enableBluetooth,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(liveActivities = it.liveActivities.copy(enableBluetooth = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Ongoing calls (notification-exposed)",
                    checked = l.enableCalls,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(liveActivities = it.liveActivities.copy(enableCalls = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Turn-by-turn navigation",
                    checked = l.enableNavigation,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(liveActivities = it.liveActivities.copy(enableNavigation = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Downloads, deliveries, rides & sports",
                    subtitle = "Uses only ongoing notification metadata exposed by apps",
                    checked = l.enableThirdPartyProgress,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(liveActivities = it.liveActivities.copy(enableThirdPartyProgress = v, enableDownloads = v)) } }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
