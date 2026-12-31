package com.example.features.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.model.*
import com.example.island.CutoutInfo
import com.example.island.FluidIslandView
import com.example.island.InteractiveHitTarget
import com.example.island.IslandInteractionListener

enum class PreviewPresetMode(val label: String) {
    IDLE("Idle"),
    COMPACT("Compact"),
    EXPANDED("Expanded"),
    MUSIC("Music"),
    TIMER("Timer")
}

@Composable
fun LiveIslandPreviewCard(
    settings: IslandSettings,
    systemStatus: SystemStatus,
    previewMode: PreviewPresetMode,
    onSelectPreviewMode: (PreviewPresetMode) -> Unit,
    showCalibrationGuide: Boolean = false,
    modifier: Modifier = Modifier
) {
    var localState by remember { mutableStateOf<IslandState>(IslandState.Idle(systemStatus)) }

    val sampleIcon = remember { createPreviewAppBitmap(AndroidColor.rgb(37, 211, 102), "W") }
    val sampleAlbum = remember { createPreviewAppBitmap(AndroidColor.rgb(29, 185, 84), "♪") }

    val sampleNotification = remember(sampleIcon) {
        IslandNotification(
            key = "preview_whatsapp_1",
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            sender = "Tanvir Ahmed",
            title = "Tanvir Ahmed",
            message = "Bro, are you free tomorrow? Let's meet at 5 PM.",
            postedAt = System.currentTimeMillis(),
            conversationId = "tanvir",
            channelId = "messages",
            groupKey = null,
            priority = 4,
            category = "msg",
            isSensitive = false,
            isOngoing = false,
            isGroupSummary = false,
            isSilent = false,
            appIconBitmap = sampleIcon,
            actions = listOf(
                IslandAction("reply", "Reply", null, supportsInlineReply = true, remoteInputResultKey = "key_reply"),
                IslandAction("read", "Mark read", null)
            ),
            isSimulated = true
        )
    }

    val effectiveSystem = remember(systemStatus) {
        if (systemStatus.battery.percentage >= 0) systemStatus
        else SystemStatus(
            battery = BatteryState(percentage = 86, isCharging = true),
            network = NetworkState(
                isCellularRegistered = true,
                cellularLevel = 4,
                generation = NetworkGeneration.G5,
                isWifiConnected = true,
                wifiLevel = 3
            )
        )
    }

    LaunchedEffect(previewMode, effectiveSystem) {
        localState = when (previewMode) {
            PreviewPresetMode.IDLE -> IslandState.Idle(effectiveSystem)
            PreviewPresetMode.COMPACT -> IslandState.Compact(sampleNotification, effectiveSystem, queueCount = 1)
            PreviewPresetMode.EXPANDED -> IslandState.Expanded(sampleNotification, effectiveSystem, queueCount = 1)
            PreviewPresetMode.MUSIC -> IslandState.LiveActivity(
                activity = ActivityModel.Music(
                    packageName = "com.spotify.music",
                    trackTitle = "Midnight City",
                    artist = "M83",
                    isPlaying = true,
                    positionMs = 94_000L,
                    durationMs = 243_000L,
                    albumArt = sampleAlbum
                ),
                systemStatus = effectiveSystem,
                expanded = false
            )
            PreviewPresetMode.TIMER -> IslandState.LiveActivity(
                activity = ActivityModel.Timer(
                    title = "Focus Timer",
                    remainingSeconds = 245L,
                    totalSeconds = 600L,
                    isRunning = true
                ),
                systemStatus = effectiveSystem,
                expanded = false
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "LIVE RENDERER PREVIEW",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Tap or swipe up inside preview",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Simulated device bezel area hosting the genuine FluidIslandView Canvas renderer
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (localState is IslandState.Expanded || (localState is IslandState.LiveActivity && (localState as IslandState.LiveActivity).expanded)) 216.dp else 84.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF151922))
        ) {
            val density = androidx.compose.ui.platform.LocalDensity.current.density
            val previewW = (maxWidth.value * density).toInt().coerceAtLeast(300)
            val previewH = (maxHeight.value * density).toInt().coerceAtLeast(100)

            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("live_island_preview_canvas"),
                factory = { ctx ->
                    FluidIslandView(ctx, showCalibrationGuide = showCalibrationGuide).apply {
                        interactionListener = object : IslandInteractionListener {
                            override fun onGestureEvent(event: IslandEvent) {
                                when (event) {
                                    IslandEvent.Tap -> {
                                        if (localState is IslandState.Compact) {
                                            onSelectPreviewMode(PreviewPresetMode.EXPANDED)
                                        } else if (localState is IslandState.LiveActivity) {
                                            val cur = localState as IslandState.LiveActivity
                                            localState = cur.copy(expanded = !cur.expanded)
                                        }
                                    }
                                    IslandEvent.SwipeUp -> onSelectPreviewMode(PreviewPresetMode.IDLE)
                                    IslandEvent.SwipeDown -> {
                                        if (localState is IslandState.Compact) {
                                            onSelectPreviewMode(PreviewPresetMode.EXPANDED)
                                        }
                                    }
                                    else -> Unit
                                }
                            }

                            override fun onInteractiveHit(target: InteractiveHitTarget, state: IslandState) {
                                if (target == InteractiveHitTarget.OpenNotification) {
                                    onSelectPreviewMode(PreviewPresetMode.IDLE)
                                }
                            }
                        }
                    }
                },
                update = { view ->
                    val cutout = CutoutInfo(
                        hasCutout = true,
                        centerXPx = previewW / 2f,
                        topPx = 12f * density,
                        widthPx = 28f * density,
                        heightPx = 28f * density,
                        statusBarHeightPx = 36f * density
                    )
                    view.updateDisplayMetrics(previewW, previewH, cutout)
                    view.renderState(localState, settings, snap = false)
                }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PreviewPresetMode.entries.forEach { mode ->
                val selected = previewMode == mode
                FilterChip(
                    selected = selected,
                    onClick = { onSelectPreviewMode(mode) },
                    label = {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    },
                    modifier = Modifier.testTag("preview_mode_${mode.name.lowercase()}")
                )
            }
        }
    }
}

private fun createPreviewAppBitmap(color: Int, glyph: String): Bitmap {
    val bmp = Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    canvas.drawRoundRect(0f, 0f, 72f, 72f, 18f, 18f, paint)
    val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = AndroidColor.WHITE
        textSize = 36f
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    canvas.drawText(glyph, 36f, 48f, txt)
    return bmp
}
