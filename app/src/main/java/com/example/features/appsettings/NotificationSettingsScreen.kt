package com.example.features.appsettings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.model.*
import com.example.features.SettingsViewModel
import com.example.features.components.*

@Composable
fun NotificationSettingsScreen(
    viewModel: SettingsViewModel,
    settings: IslandSettings,
    onNavigateToAppRules: () -> Unit,
    onBack: () -> Unit
) {
    val n = settings.notifications
    val previewMode by viewModel.previewMode.collectAsState()

    Scaffold(
        topBar = {
            SettingsTopBar(
                title = "Notifications",
                onBack = onBack,
                onReset = { viewModel.resetSection("notifications") }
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
                previewMode = if (previewMode == PreviewPresetMode.IDLE) PreviewPresetMode.COMPACT else previewMode,
                onSelectPreviewMode = viewModel::setPreviewMode
            )

            SettingsSectionHeader("Per-App Overrides")
            SettingsGroup {
                SettingsSwitchRow(
                    title = "Enable all eligible installed apps",
                    subtitle = "Disable to select specific apps only",
                    checked = n.enableAllApps,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(notifications = it.notifications.copy(enableAllApps = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsNavigationRow(
                    title = "App-specific rules",
                    subtitle = "${n.perAppOverrides.size} custom overrides configured",
                    icon = Icons.Outlined.Apps,
                    onClick = onNavigateToAppRules,
                    testTag = "nav_app_rules"
                )
            }

            SettingsSectionHeader("Arrival & Durations")
            SettingsGroup {
                SettingsSliderRow(
                    title = "Compact duration",
                    value = n.compactDurationSeconds.toFloat(),
                    valueRange = 2f..60f,
                    unit = " s",
                    onValueChange = { v -> viewModel.updateSettings { it.copy(notifications = it.notifications.copy(compactDurationSeconds = v.toInt())) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSliderRow(
                    title = "Expanded auto-timeout (0 = manual dismiss)",
                    value = n.expandedDurationSeconds.toFloat(),
                    valueRange = 0f..90f,
                    unit = " s",
                    onValueChange = { v -> viewModel.updateSettings { it.copy(notifications = it.notifications.copy(expandedDurationSeconds = v.toInt())) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Persistent notifications until swiped up",
                    checked = n.persistentMode,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(notifications = it.notifications.copy(persistentMode = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Auto-expand on arrival",
                    subtitle = "Off by default; notifications arrive in compact mode",
                    checked = n.autoExpand,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(notifications = it.notifications.copy(autoExpand = v)) } }
                )
            }

            SettingsSectionHeader("Content & Privacy Formatting")
            SettingsGroup {
                SettingsSegmentedRow(
                    title = "Sender name display",
                    options = SenderDisplayMode.entries,
                    selected = n.senderDisplayMode,
                    label = {
                        when (it) {
                            SenderDisplayMode.FULL_NAME -> "Full"
                            SenderDisplayMode.FIRST_NAME -> "First"
                            SenderDisplayMode.HIDDEN -> "Hidden"
                        }
                    },
                    onSelect = { m -> viewModel.updateSettings { it.copy(notifications = it.notifications.copy(senderDisplayMode = m)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Show app icon",
                    checked = n.showAppIcon,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(notifications = it.notifications.copy(showAppIcon = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Show app name in compact mode",
                    subtitle = "Hidden by default per iOS Dynamic Island style",
                    checked = n.showAppNameInCompact,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(notifications = it.notifications.copy(showAppNameInCompact = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Show message preview",
                    checked = n.showMessagePreview,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(notifications = it.notifications.copy(showMessagePreview = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSliderRow(
                    title = "Compact preview character limit",
                    value = n.previewMaxChars.toFloat(),
                    valueRange = 10f..64f,
                    unit = " ch",
                    onValueChange = { v ->
                        val chars = v.toInt()
                        viewModel.updateSettings {
                            it.copy(
                                notifications = it.notifications.copy(previewMaxChars = chars),
                                appearance = it.appearance.copy(compactMaxChars = chars)
                            )
                        }
                    }
                )
            }

            SettingsSectionHeader("Queue, Grouping & Behavior")
            SettingsGroup {
                SettingsSegmentedRow(
                    title = "Multiple pending items",
                    options = QueueBehavior.entries,
                    selected = n.queueBehavior,
                    label = { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
                    onSelect = { qb -> viewModel.updateSettings { it.copy(notifications = it.notifications.copy(queueBehavior = qb)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSegmentedRow(
                    title = "Repeated updates from same sender",
                    options = RepeatedUpdateBehavior.entries,
                    selected = n.repeatedUpdateBehavior,
                    label = { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
                    onSelect = { rb -> viewModel.updateSettings { it.copy(notifications = it.notifications.copy(repeatedUpdateBehavior = rb)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Ignore silent notifications",
                    checked = n.ignoreSilentNotifications,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(notifications = it.notifications.copy(ignoreSilentNotifications = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Respect Do Not Disturb",
                    checked = n.respectDoNotDisturb,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(notifications = it.notifications.copy(respectDoNotDisturb = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Hide native status bar icon on arrival",
                    subtitle = "Clears incoming notification from top bar & shade immediately when shown in Fluid Island",
                    checked = n.autoClearNativeNotificationOnShow,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(notifications = it.notifications.copy(autoClearNativeNotificationOnShow = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Also dismiss system notification on swipe up",
                    subtitle = "Off by default (dismisses Fluid Island preview only)",
                    checked = n.dismissSystemNotification,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(notifications = it.notifications.copy(dismissSystemNotification = v)) } }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
