package com.example.features.privacy

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.core.model.IslandSettings
import com.example.features.SettingsViewModel
import com.example.features.components.*

@Composable
fun PrivacyBackupScreen(
    viewModel: SettingsViewModel,
    settings: IslandSettings,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val pr = settings.privacy
    var showDiagnosticsDialog by remember { mutableStateOf(false) }
    var showFactoryResetConfirm by remember { mutableStateOf(false) }
    val banner by viewModel.statusBanner.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(banner) {
        banner?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.dismissBanner()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(viewModel.exportSettingsJson().toByteArray(Charsets.UTF_8))
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val text = input.bufferedReader().readText()
                viewModel.importSettingsJson(text)
            }
        }
    }

    Scaffold(
        topBar = {
            SettingsTopBar(
                title = "Privacy, Backup & Diagnostics",
                onBack = onBack,
                onReset = { viewModel.resetSection("privacy") }
            )
        },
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
            SettingsSectionHeader("On-Device Privacy")
            SettingsGroup {
                SettingsSwitchRow(
                    title = "Show previews on lock screen",
                    subtitle = "Hidden by default",
                    checked = pr.showOnLockScreen,
                    onCheckedChange = { v ->
                        viewModel.updateSettings {
                            it.copy(
                                privacy = it.privacy.copy(showOnLockScreen = v),
                                visibility = it.visibility.copy(showOnLockScreen = v)
                            )
                        }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Redact OTP & sensitive notifications",
                    checked = pr.redactSensitiveContent,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(privacy = it.privacy.copy(redactSensitiveContent = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Filter identified banking apps",
                    subtitle = "Hides message body for financial apps by default",
                    checked = pr.filterBankingApps,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(privacy = it.privacy.copy(filterBankingApps = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.clearSensitiveMemory() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clear_memory_button")
                    ) {
                        Text("Clear In-Memory Notification Queue")
                    }
                }
            }

            SettingsSectionHeader("Configuration Backup (Settings Only)")
            SettingsGroup {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Exports validated preferences (v${IslandSettings.CURRENT_SCHEMA_VERSION}). Notification text and action handles are never exported.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { exportLauncher.launch("fluid-island-settings.json") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_json_button")
                        ) { Text("Export JSON") }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_json_button")
                        ) { Text("Import JSON") }
                    }
                }
            }

            SettingsSectionHeader("Redacted Diagnostics & Reset")
            SettingsGroup {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showDiagnosticsDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("view_diagnostics_button")
                    ) {
                        Text("View Redacted Diagnostics")
                    }
                    Button(
                        onClick = { showFactoryResetConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("factory_reset_button")
                    ) {
                        Text("Factory Reset All Settings")
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showDiagnosticsDialog) {
        val report = remember { viewModel.exportRedactedDiagnostics() }
        AlertDialog(
            onDismissRequest = { showDiagnosticsDialog = false },
            title = { Text("Redacted Diagnostics") },
            text = {
                Text(
                    text = report,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )
            },
            confirmButton = {
                TextButton(onClick = { showDiagnosticsDialog = false }) { Text("Close") }
            }
        )
    }

    if (showFactoryResetConfirm) {
        AlertDialog(
            onDismissRequest = { showFactoryResetConfirm = false },
            title = { Text("Factory Reset?") },
            text = { Text("Restores all Fluid Island appearance, calibration, indicator, and notification rules to defaults.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.resetSection("factory")
                        showFactoryResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showFactoryResetConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
