package com.example.features.systemindicators

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.model.*
import com.example.features.SettingsViewModel
import com.example.features.components.*

@Composable
fun IndicatorsScreen(
    viewModel: SettingsViewModel,
    settings: IslandSettings,
    onBack: () -> Unit
) {
    val ind = settings.indicators

    Scaffold(
        topBar = {
            SettingsTopBar(
                title = "System Indicators",
                onBack = onBack,
                onReset = { viewModel.resetSection("indicators") }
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
                previewMode = PreviewPresetMode.IDLE,
                onSelectPreviewMode = {}
            )

            SettingsSectionHeader("Left Side Order (Camera Left)")
            IndicatorSideList(
                items = ind.leftIndicators,
                enabledSet = ind.enabledIndicators,
                onToggle = { type -> toggleIndicator(viewModel, type) },
                onMoveUp = { idx -> moveIndicator(viewModel, true, idx, -1) },
                onMoveDown = { idx -> moveIndicator(viewModel, true, idx, +1) },
                onSwapSide = { type -> swapSide(viewModel, type, fromLeft = true) }
            )

            SettingsSectionHeader("Right Side Order (Camera Right)")
            IndicatorSideList(
                items = ind.rightIndicators,
                enabledSet = ind.enabledIndicators,
                onToggle = { type -> toggleIndicator(viewModel, type) },
                onMoveUp = { idx -> moveIndicator(viewModel, false, idx, -1) },
                onMoveDown = { idx -> moveIndicator(viewModel, false, idx, +1) },
                onSwapSide = { type -> swapSide(viewModel, type, fromLeft = false) }
            )

            SettingsSectionHeader("Add Unassigned Indicators")
            val assigned = (ind.leftIndicators + ind.rightIndicators).toSet()
            val unassigned = IndicatorType.entries.filter { it !in assigned }
            if (unassigned.isNotEmpty()) {
                SettingsGroup {
                    unassigned.forEachIndexed { i, type ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(type.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = {
                                viewModel.updateSettings {
                                    it.copy(
                                        indicators = it.indicators.copy(
                                            leftIndicators = it.indicators.leftIndicators + type,
                                            enabledIndicators = it.indicators.enabledIndicators + type
                                        )
                                    )
                                }
                            }) { Text("+ Left") }
                            TextButton(onClick = {
                                viewModel.updateSettings {
                                    it.copy(
                                        indicators = it.indicators.copy(
                                            rightIndicators = it.indicators.rightIndicators + type,
                                            enabledIndicators = it.indicators.enabledIndicators + type
                                        )
                                    )
                                }
                            }) { Text("+ Right") }
                        }
                    }
                }
            }

            SettingsSectionHeader("Battery & Network Policy")
            SettingsGroup {
                SettingsSwitchRow(
                    title = "Show battery percentage",
                    checked = ind.showBatteryPercentage,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(indicators = it.indicators.copy(showBatteryPercentage = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Green battery fill while charging",
                    checked = ind.chargingGreenFill,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(indicators = it.indicators.copy(chargingGreenFill = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    title = "Show cellular alongside Wi-Fi",
                    checked = ind.wifiCoexistenceShowCellular,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(indicators = it.indicators.copy(wifiCoexistenceShowCellular = v)) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSliderRow(
                    title = "Low battery amber threshold",
                    value = ind.lowBatteryThreshold.toFloat(),
                    valueRange = 10f..35f,
                    unit = "%",
                    onValueChange = { v -> viewModel.updateSettings { it.copy(indicators = it.indicators.copy(lowBatteryThreshold = v.toInt())) } }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun IndicatorSideList(
    items: List<IndicatorType>,
    enabledSet: Set<IndicatorType>,
    onToggle: (IndicatorType) -> Unit,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit,
    onSwapSide: (IndicatorType) -> Unit
) {
    SettingsGroup {
        items.forEachIndexed { index, type ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = type in enabledSet,
                    onCheckedChange = { onToggle(type) }
                )
                Text(
                    text = type.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onMoveUp(index) }, enabled = index > 0) {
                    Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { onMoveDown(index) }, enabled = index < items.lastIndex) {
                    Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { onSwapSide(type) }) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = "Move to other side", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

private fun toggleIndicator(viewModel: SettingsViewModel, type: IndicatorType) {
    viewModel.updateSettings { s ->
        val next = s.indicators.enabledIndicators.toMutableSet()
        if (type in next) next.remove(type) else next.add(type)
        s.copy(indicators = s.indicators.copy(enabledIndicators = next))
    }
}

private fun moveIndicator(viewModel: SettingsViewModel, left: Boolean, idx: Int, delta: Int) {
    viewModel.updateSettings { s ->
        val list = (if (left) s.indicators.leftIndicators else s.indicators.rightIndicators).toMutableList()
        val target = idx + delta
        if (idx in list.indices && target in list.indices) {
            val item = list.removeAt(idx)
            list.add(target, item)
        }
        s.copy(
            indicators = if (left) s.indicators.copy(leftIndicators = list)
            else s.indicators.copy(rightIndicators = list)
        )
    }
}

private fun swapSide(viewModel: SettingsViewModel, type: IndicatorType, fromLeft: Boolean) {
    viewModel.updateSettings { s ->
        val left = s.indicators.leftIndicators.toMutableList()
        val right = s.indicators.rightIndicators.toMutableList()
        if (fromLeft) {
            left.remove(type)
            if (type !in right) right.add(type)
        } else {
            right.remove(type)
            if (type !in left) left.add(type)
        }
        s.copy(indicators = s.indicators.copy(leftIndicators = left, rightIndicators = right))
    }
}
