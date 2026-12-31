package com.example.features.appsettings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.model.IslandSettings
import com.example.core.model.PerAppOverride
import com.example.features.InstalledAppInfo
import com.example.features.SettingsViewModel
import com.example.features.components.SettingsSwitchRow
import com.example.features.components.SettingsTopBar

@Composable
fun AppRulesScreen(
    viewModel: SettingsViewModel,
    settings: IslandSettings,
    onBack: () -> Unit
) {
    val apps by viewModel.installedApps.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var editingApp by remember { mutableStateOf<InstalledAppInfo?>(null) }

    val filtered = remember(apps, searchQuery) {
        if (searchQuery.isBlank()) apps
        else apps.filter {
            it.appName.contains(searchQuery, ignoreCase = true) ||
                it.packageName.contains(searchQuery, ignoreCase = true)
        }
    }

    Scaffold(
        topBar = { SettingsTopBar(title = "Per-App Rules", onBack = onBack) },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search installed apps...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("app_search_input")
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    val rule = settings.resolveAppRule(app.packageName, isScreenLocked = false)
                    val hasOverride = app.packageName in settings.notifications.perAppOverrides

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 60.dp)
                            .clickable { editingApp = app }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.appName,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = buildString {
                                    append(if (hasOverride) "Custom rule" else "Inherits global")
                                    if (rule.isSensitiveApp) append(" • Sensitive")
                                    if (rule.autoExpand) append(" • Auto-expand")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hasOverride) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { enabled ->
                                viewModel.updateSettings { s ->
                                    val existing = s.notifications.perAppOverrides[app.packageName]
                                        ?: PerAppOverride(app.packageName)
                                    val updatedMap = s.notifications.perAppOverrides + (app.packageName to existing.copy(enabled = enabled))
                                    s.copy(notifications = s.notifications.copy(perAppOverrides = updatedMap))
                                }
                            }
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }

    editingApp?.let { target ->
        PerAppOverrideDialog(
            app = target,
            current = settings.notifications.perAppOverrides[target.packageName] ?: PerAppOverride(target.packageName),
            globalDuration = settings.notifications.compactDurationSeconds,
            onSave = { updated ->
                viewModel.updateSettings { s ->
                    val map = s.notifications.perAppOverrides + (target.packageName to updated)
                    s.copy(notifications = s.notifications.copy(perAppOverrides = map))
                }
                editingApp = null
            },
            onResetToGlobal = {
                viewModel.updateSettings { s ->
                    val map = s.notifications.perAppOverrides - target.packageName
                    s.copy(notifications = s.notifications.copy(perAppOverrides = map))
                }
                editingApp = null
            },
            onDismiss = { editingApp = null }
        )
    }
}

@Composable
private fun PerAppOverrideDialog(
    app: InstalledAppInfo,
    current: PerAppOverride,
    globalDuration: Int,
    onSave: (PerAppOverride) -> Unit,
    onResetToGlobal: () -> Unit,
    onDismiss: () -> Unit
) {
    var enabled by remember { mutableStateOf(current.enabled ?: true) }
    var duration by remember { mutableStateOf((current.compactDurationSeconds ?: globalDuration).toFloat()) }
    var showSender by remember { mutableStateOf(current.showSender ?: true) }
    var showMessage by remember { mutableStateOf(current.showMessagePreview ?: true) }
    var autoExpand by remember { mutableStateOf(current.autoExpand ?: false) }
    var isSensitive by remember { mutableStateOf(current.isSensitiveApp) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(app.appName, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SettingsSwitchRow("Allow on Island", checked = enabled, onCheckedChange = { enabled = it })
                SettingsSwitchRow("Show sender name", checked = showSender, onCheckedChange = { showSender = it })
                SettingsSwitchRow("Show message preview", checked = showMessage, onCheckedChange = { showMessage = it })
                SettingsSwitchRow("Auto-expand", checked = autoExpand, onCheckedChange = { autoExpand = it })
                SettingsSwitchRow("Sensitive / banking redaction", checked = isSensitive, onCheckedChange = { isSensitive = it })
                Text("Compact duration: ${duration.toInt()}s", style = MaterialTheme.typography.bodySmall)
                Slider(value = duration, onValueChange = { duration = it }, valueRange = 2f..60f)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        current.copy(
                            enabled = enabled,
                            compactDurationSeconds = duration.toInt(),
                            showSender = showSender,
                            showMessagePreview = showMessage,
                            autoExpand = autoExpand,
                            isSensitiveApp = isSensitive
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onResetToGlobal) { Text("Use Global") }
        }
    )
}
