package com.example.core.model

import android.app.PendingIntent
import android.graphics.Bitmap

data class BatteryState(
    val percentage: Int = -1,
    val isCharging: Boolean = false,
    val isFull: Boolean = false,
    val temperatureCelsius: Float? = null,
    val remainingChargeMinutes: Int? = null,
    val isBatterySaver: Boolean = false
)

enum class NetworkGeneration {
    NONE,
    G2,
    G3,
    G4,
    G5,
    G5_PLUS
}

data class NetworkState(
    val isCellularRegistered: Boolean = false,
    val cellularLevel: Int = -1, // 0..4 or -1 unavailable
    val secondarySimLevel: Int = -1,
    val generation: NetworkGeneration = NetworkGeneration.NONE,
    val isMobileDataActive: Boolean = false,
    val isWifiConnected: Boolean = false,
    val wifiLevel: Int = -1, // 0..4 or -1 unavailable
    val isVpnActive: Boolean = false,
    val isAirplaneMode: Boolean = false,
    val downloadBytesPerSec: Long = -1L,
    val uploadBytesPerSec: Long = -1L
)

data class BluetoothState(
    val isEnabled: Boolean = false,
    val connectedDeviceName: String? = null,
    val connectedBatteryPercent: Int? = null,
    val connectedCount: Int = 0
)

data class SystemStatus(
    val battery: BatteryState = BatteryState(),
    val network: NetworkState = NetworkState(),
    val bluetooth: BluetoothState = BluetoothState(),
    val isFlashlightOn: Boolean = false,
    val isScreenLocked: Boolean = false,
    val isScreenOff: Boolean = false,
    val isDoNotDisturbActive: Boolean = false,
    val isLandscape: Boolean = false,
    val isFullscreen: Boolean = false,
    val isScreenRecording: Boolean = false
)

data class IslandAction(
    val id: String,
    val title: String,
    val actionIntent: PendingIntent?,
    val supportsInlineReply: Boolean = false,
    val remoteInputResultKey: String? = null,
    val isDestructive: Boolean = false
)

data class IslandNotification(
    val key: String,
    val packageName: String,
    val appName: String,
    val sender: String?,
    val title: String?,
    val message: String?,
    val postedAt: Long,
    val conversationId: String?,
    val channelId: String?,
    val groupKey: String?,
    val priority: Int,
    val category: String?,
    val isSensitive: Boolean,
    val isOngoing: Boolean,
    val isGroupSummary: Boolean,
    val isSilent: Boolean,
    val appIconBitmap: Bitmap? = null,
    val largeIconBitmap: Bitmap? = null,
    val accentColor: Int? = null,
    val contentIntent: PendingIntent? = null,
    val actions: List<IslandAction> = emptyList(),
    val fingerprint: String = "",
    val isSimulated: Boolean = false
) {
    fun displaySender(mode: SenderDisplayMode): String? {
        val raw = sender?.takeIf { it.isNotBlank() } ?: title?.takeIf { it.isNotBlank() } ?: return null
        return when (mode) {
            SenderDisplayMode.FULL_NAME -> raw
            SenderDisplayMode.FIRST_NAME -> raw.trim().substringBefore(' ')
            SenderDisplayMode.HIDDEN -> null
        }
    }
}

sealed interface ActivityModel {
    val id: String
    val priority: Int
    val label: String

    data class Music(
        override val id: String = "music",
        override val priority: Int = 50,
        val packageName: String,
        val trackTitle: String,
        val artist: String,
        val isPlaying: Boolean,
        val positionMs: Long,
        val durationMs: Long,
        val albumArt: Bitmap? = null,
        val canSkipPrevious: Boolean = true,
        val canSkipNext: Boolean = true
    ) : ActivityModel {
        override val label: String = trackTitle
    }

    data class Charging(
        override val id: String = "charging",
        override val priority: Int = 20,
        val percentage: Int,
        val remainingMinutes: Int? = null,
        val temperatureCelsius: Float? = null
    ) : ActivityModel {
        override val label: String = "Charging $percentage%"
    }

    data class Flashlight(
        override val id: String = "flashlight",
        override val priority: Int = 35,
        val isOn: Boolean
    ) : ActivityModel {
        override val label: String = if (isOn) "Flashlight on" else "Flashlight off"
    }

    data class Timer(
        override val id: String = "timer",
        override val priority: Int = 60,
        val title: String,
        val remainingSeconds: Long,
        val totalSeconds: Long,
        val isRunning: Boolean
    ) : ActivityModel {
        override val label: String = title
    }

    data class BluetoothDevice(
        override val id: String = "bluetooth",
        override val priority: Int = 30,
        val deviceName: String,
        val batteryPercent: Int?
    ) : ActivityModel {
        override val label: String = deviceName
    }

    data class Call(
        override val id: String = "call",
        override val priority: Int = 95,
        val callerName: String,
        val isIncoming: Boolean,
        val elapsedSeconds: Long,
        val notificationKey: String? = null,
        val actions: List<IslandAction> = emptyList(),
        val contentIntent: PendingIntent? = null
    ) : ActivityModel {
        override val label: String = callerName
    }

    data class Navigation(
        override val id: String = "navigation",
        override val priority: Int = 70,
        val directionText: String,
        val distanceText: String,
        val packageName: String,
        val contentIntent: PendingIntent? = null
    ) : ActivityModel {
        override val label: String = directionText
    }

    data class Progress(
        override val id: String,
        override val priority: Int = 45,
        val kind: Kind,
        val title: String,
        val subtitle: String?,
        val progressPercent: Int?,
        val packageName: String,
        val contentIntent: PendingIntent? = null,
        val actions: List<IslandAction> = emptyList()
    ) : ActivityModel {
        enum class Kind { DOWNLOAD, SCREEN_RECORDING, DELIVERY, RIDE, SPORTS, GENERIC }
        override val label: String = title
    }
}

sealed interface IslandState {
    data class Idle(val systemStatus: SystemStatus) : IslandState

    data class Compact(
        val notification: IslandNotification,
        val systemStatus: SystemStatus,
        val queueCount: Int = 0
    ) : IslandState

    data class Expanded(
        val notification: IslandNotification,
        val systemStatus: SystemStatus,
        val queueCount: Int = 0
    ) : IslandState

    data class LiveActivity(
        val activity: ActivityModel,
        val systemStatus: SystemStatus,
        val expanded: Boolean = false
    ) : IslandState

    data class MultipleActivities(
        val primary: ActivityModel,
        val secondary: ActivityModel,
        val systemStatus: SystemStatus,
        val expanded: Boolean = false
    ) : IslandState

    data class Hidden(
        val reason: HiddenReason,
        val systemStatus: SystemStatus
    ) : IslandState

    enum class HiddenReason {
        DISABLED,
        PAUSED,
        LOCK_SCREEN,
        LANDSCAPE,
        FULLSCREEN,
        SLEEP_PROFILE
    }
}

sealed interface IslandEvent {
    data class NotificationReceived(val notification: IslandNotification) : IslandEvent
    data class NotificationRemoved(val key: String) : IslandEvent
    data class BatteryChanged(val battery: BatteryState) : IslandEvent
    data class NetworkChanged(val network: NetworkState) : IslandEvent
    data class BluetoothChanged(val bluetooth: BluetoothState) : IslandEvent
    data class FlashlightChanged(val isOn: Boolean) : IslandEvent
    data class ActivityUpdated(val activity: ActivityModel) : IslandEvent
    data class ActivityRemoved(val activityId: String) : IslandEvent
    data class EnvironmentChanged(
        val isScreenLocked: Boolean? = null,
        val isScreenOff: Boolean? = null,
        val isDoNotDisturb: Boolean? = null,
        val isLandscape: Boolean? = null,
        val isFullscreen: Boolean? = null,
        val isScreenRecording: Boolean? = null
    ) : IslandEvent
    data class SettingsUpdated(val settings: IslandSettings) : IslandEvent

    data object Tap : IslandEvent
    data object DoubleTap : IslandEvent
    data object LongPress : IslandEvent
    data object SwipeUp : IslandEvent
    data object SwipeDown : IslandEvent
    data object SwipeLeft : IslandEvent
    data object SwipeRight : IslandEvent
    data object Timeout : IslandEvent
    data object ClearSensitiveMemory : IslandEvent
    data object ReconcileAfterReconnect : IslandEvent
}
