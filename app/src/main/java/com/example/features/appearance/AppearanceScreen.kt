package com.example.features.appearance

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.model.*
import com.example.features.SettingsViewModel
import com.example.features.components.*

@Composable
fun AppearanceScreen(
    viewModel: SettingsViewModel,
    settings: IslandSettings,
    onBack: () -> Unit
) {
    val previewMode by viewModel.previewMode.collectAsState()
    val app = settings.appearance

    Scaffold(
        topBar = {
            SettingsTopBar(
                title = "Appearance",
                onBack = onBack,
                onReset = { viewModel.resetSection("appearance") }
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

            SettingsSectionHeader("App Theme")
            SettingsGroup {
                SettingsSegmentedRow(
                    title = "Settings interface theme",
                    options = AppThemeMode.entries,
                    selected = settings.themeMode,
                    label = { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
                    onSelect = { mode -> viewModel.updateSettings { it.copy(themeMode = mode) } }
                )
            }

            SettingsSectionHeader("Dimensions & Radii")
            SettingsGroup {
                SettingsSliderRow(
                    title = "Idle width",
                    value = app.idleWidthDp,
                    valueRange = 150f..440f,
                    unit = " dp",
                    onValueChange = { v -> viewModel.updateSettings { it.copy(appearance = it.appearance.copy(idleWidthDp = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSliderRow(
                    title = "Idle height",
                    value = app.idleHeightDp,
                    valueRange = 26f..54f,
                    unit = " dp",
                    onValueChange = { v ->
                        viewModel.updateSettings {
                            it.copy(appearance = it.appearance.copy(idleHeightDp = v, idleCornerRadiusDp = it.appearance.idleCornerRadiusDp.coerceAtMost(v / 2f)))
                        }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSliderRow(
                    title = "Compact width",
                    value = app.compactWidthPercent,
                    valueRange = 60f..100f,
                    unit = "%",
                    onValueChange = { v -> viewModel.updateSettings { it.copy(appearance = it.appearance.copy(compactWidthPercent = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSliderRow(
                    title = "Compact height",
                    value = app.compactHeightDp,
                    valueRange = 28f..58f,
                    unit = " dp",
                    onValueChange = { v ->
                        viewModel.updateSettings {
                            it.copy(appearance = it.appearance.copy(compactHeightDp = v, compactCornerRadiusDp = it.appearance.compactCornerRadiusDp.coerceAtMost(v / 2f)))
                        }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSliderRow(
                    title = "Expanded width",
                    value = app.expandedWidthPercent,
                    valueRange = 70f..100f,
                    unit = "%",
                    onValueChange = { v -> viewModel.updateSettings { it.copy(appearance = it.appearance.copy(expandedWidthPercent = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSliderRow(
                    title = "Expanded corner radius",
                    value = app.expandedCornerRadiusDp,
                    valueRange = 12f..36f,
                    unit = " dp",
                    onValueChange = { v -> viewModel.updateSettings { it.copy(appearance = it.appearance.copy(expandedCornerRadiusDp = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSliderRow(
                    title = "Idle corner radius",
                    value = app.idleCornerRadiusDp,
                    valueRange = 4f..(app.idleHeightDp / 2f).coerceAtLeast(6f),
                    unit = " dp",
                    onValueChange = { v -> viewModel.updateSettings { it.copy(appearance = it.appearance.copy(idleCornerRadiusDp = v)) } }
                )
            }

            SettingsSectionHeader("Surface & Style")
            SettingsGroup {
                SettingsSliderRow(
                    title = "Background opacity",
                    value = app.opacity * 100f,
                    valueRange = 10f..100f,
                    unit = "%",
                    onValueChange = { v -> viewModel.updateSettings { it.copy(appearance = it.appearance.copy(opacity = v / 100f)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Show subtle border",
                    subtitle = "Disabled by default for pure iOS black look",
                    checked = app.showBorder,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(appearance = it.appearance.copy(showBorder = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Show drop shadow",
                    subtitle = "Disabled by default",
                    checked = app.showShadow,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(appearance = it.appearance.copy(showShadow = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Translucent glass preset (experimental)",
                    subtitle = "Replaces solid #000000 when enabled",
                    checked = app.glassPresetEnabled,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(appearance = it.appearance.copy(glassPresetEnabled = v)) } }
                )
            }

            SettingsSectionHeader("Typography, Icons & Spacing")
            SettingsGroup {
                SettingsSliderRow(
                    title = "Compact sender size",
                    value = app.senderFontSizeSp,
                    valueRange = 9f..16f,
                    unit = " sp",
                    onValueChange = { v -> viewModel.updateSettings { it.copy(appearance = it.appearance.copy(senderFontSizeSp = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSliderRow(
                    title = "Compact message size",
                    value = app.messageFontSizeSp,
                    valueRange = 9f..15f,
                    unit = " sp",
                    onValueChange = { v -> viewModel.updateSettings { it.copy(appearance = it.appearance.copy(messageFontSizeSp = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSliderRow(
                    title = "Compact icon size",
                    value = app.compactIconSizeDp,
                    valueRange = 16f..30f,
                    unit = " dp",
                    onValueChange = { v -> viewModel.updateSettings { it.copy(appearance = it.appearance.copy(compactIconSizeDp = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSliderRow(
                    title = "Camera clearance",
                    value = app.cameraClearanceDp,
                    valueRange = 2f..20f,
                    unit = " dp",
                    onValueChange = { v -> viewModel.updateSettings { it.copy(appearance = it.appearance.copy(cameraClearanceDp = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSegmentedRow(
                    title = "Icon shape",
                    options = IconShapeOption.entries,
                    selected = app.iconShape,
                    label = { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
                    onSelect = { shape -> viewModel.updateSettings { it.copy(appearance = it.appearance.copy(iconShape = shape)) } }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
