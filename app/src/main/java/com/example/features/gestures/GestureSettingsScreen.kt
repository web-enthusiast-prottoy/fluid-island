package com.example.features.gestures

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
fun GestureSettingsScreen(
    viewModel: SettingsViewModel,
    settings: IslandSettings,
    onBack: () -> Unit
) {
    val g = settings.gestures
    var activeTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Compact", "Expanded", "Idle", "Activity", "Swipes")

    Scaffold(
        topBar = {
            SettingsTopBar(
                title = "Gestures",
                onBack = onBack,
                onReset = { viewModel.resetSection("gestures") }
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
            PrimaryTabRow(selectedTabIndex = activeTab) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        text = { Text(label, maxLines = 1) }
                    )
                }
            }

            SettingsGroup {
                when (activeTab) {
                    0 -> {
                        GesturePickerRow("Single tap", g.compactTap) { a -> viewModel.updateSettings { it.copy(gestures = it.gestures.copy(compactTap = a)) } }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        GesturePickerRow("Double tap", g.compactDoubleTap) { a -> viewModel.updateSettings { it.copy(gestures = it.gestures.copy(compactDoubleTap = a)) } }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        GesturePickerRow("Long press", g.compactLongPress) { a -> viewModel.updateSettings { it.copy(gestures = it.gestures.copy(compactLongPress = a)) } }
                    }
                    1 -> {
                        GesturePickerRow("Single tap", g.expandedTap) { a -> viewModel.updateSettings { it.copy(gestures = it.gestures.copy(expandedTap = a)) } }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        GesturePickerRow("Double tap", g.expandedDoubleTap) { a -> viewModel.updateSettings { it.copy(gestures = it.gestures.copy(expandedDoubleTap = a)) } }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        GesturePickerRow("Long press", g.expandedLongPress) { a -> viewModel.updateSettings { it.copy(gestures = it.gestures.copy(expandedLongPress = a)) } }
                    }
                    2 -> {
                        GesturePickerRow("Single tap", g.idleTap) { a -> viewModel.updateSettings { it.copy(gestures = it.gestures.copy(idleTap = a)) } }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        GesturePickerRow("Double tap", g.idleDoubleTap) { a -> viewModel.updateSettings { it.copy(gestures = it.gestures.copy(idleDoubleTap = a)) } }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        GesturePickerRow("Long press", g.idleLongPress) { a -> viewModel.updateSettings { it.copy(gestures = it.gestures.copy(idleLongPress = a)) } }
                    }
                    3 -> {
                        GesturePickerRow("Single tap", g.activityTap) { a -> viewModel.updateSettings { it.copy(gestures = it.gestures.copy(activityTap = a)) } }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        GesturePickerRow("Long press", g.activityLongPress) { a -> viewModel.updateSettings { it.copy(gestures = it.gestures.copy(activityLongPress = a)) } }
                    }
                    4 -> {
                        GesturePickerRow("Swipe up", g.swipeUp) { a -> viewModel.updateSettings { it.copy(gestures = it.gestures.copy(swipeUp = a)) } }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        GesturePickerRow("Swipe down", g.swipeDown) { a -> viewModel.updateSettings { it.copy(gestures = it.gestures.copy(swipeDown = a)) } }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        GesturePickerRow("Swipe left", g.swipeLeft) { a -> viewModel.updateSettings { it.copy(gestures = it.gestures.copy(swipeLeft = a)) } }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        GesturePickerRow("Swipe right", g.swipeRight) { a -> viewModel.updateSettings { it.copy(gestures = it.gestures.copy(swipeRight = a)) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun GesturePickerRow(
    label: String,
    selected: GestureAction,
    onSelect: (GestureAction) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .clickable { expanded = true }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(selected.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            GestureAction.entries.forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.label) },
                    onClick = {
                        onSelect(action)
                        expanded = false
                    }
                )
            }
        }
    }
}
