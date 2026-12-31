package com.example.core.diagnostics

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.SystemClock
import android.view.Display
import com.example.core.permissions.PermissionHealth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OverlayBackendStatus(val label: String) {
    NONE("Not attached"),
    APPLICATION_OVERLAY("TYPE_APPLICATION_OVERLAY"),
    ACCESSIBILITY_OVERLAY("TYPE_ACCESSIBILITY_OVERLAY"),
    IN_APP_PREVIEW("In-app preview only")
}

data class DiagnosticsSnapshot(
    val serviceRunning: Boolean = false,
    val serviceStartedElapsedMs: Long = 0L,
    val listenerConnected: Boolean = false,
    val activeBackend: OverlayBackendStatus = OverlayBackendStatus.NONE,
    val lastEventTimestampMs: Long = 0L,
    val processedNotificationCount: Long = 0L,
    val suppressedNotificationCount: Long = 0L,
    val activeQueueDepth: Int = 0,
    val detectedCutoutSummary: String = "Not measured yet",
    val displayRefreshRateHz: Float = 60f,
    val lastErrorCode: String? = null
) {
    fun uptimeSeconds(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Long {
        if (!serviceRunning || serviceStartedElapsedMs <= 0L) return 0L
        return ((nowElapsedMs - serviceStartedElapsedMs) / 1000L).coerceAtLeast(0L)
    }
}

class DiagnosticsManager(private val context: Context) {

    private val _snapshot = MutableStateFlow(
        DiagnosticsSnapshot(displayRefreshRateHz = readDisplayRefreshRate())
    )
    val snapshot: StateFlow<DiagnosticsSnapshot> = _snapshot.asStateFlow()

    fun setServiceRunning(running: Boolean) {
        _snapshot.value = _snapshot.value.copy(
            serviceRunning = running,
            serviceStartedElapsedMs = if (running) SystemClock.elapsedRealtime() else 0L
        )
    }

    fun setListenerConnected(connected: Boolean) {
        _snapshot.value = _snapshot.value.copy(listenerConnected = connected)
    }

    fun setActiveBackend(backend: OverlayBackendStatus) {
        _snapshot.value = _snapshot.value.copy(activeBackend = backend)
    }

    fun recordNotificationProcessed(queueDepth: Int) {
        val current = _snapshot.value
        _snapshot.value = current.copy(
            processedNotificationCount = current.processedNotificationCount + 1,
            activeQueueDepth = queueDepth,
            lastEventTimestampMs = System.currentTimeMillis()
        )
    }

    fun recordNotificationSuppressed() {
        val current = _snapshot.value
        _snapshot.value = current.copy(
            suppressedNotificationCount = current.suppressedNotificationCount + 1,
            lastEventTimestampMs = System.currentTimeMillis()
        )
    }

    fun updateQueueDepth(depth: Int) {
        _snapshot.value = _snapshot.value.copy(activeQueueDepth = depth)
    }

    fun setCutoutSummary(summary: String) {
        _snapshot.value = _snapshot.value.copy(
            detectedCutoutSummary = summary,
            displayRefreshRateHz = readDisplayRefreshRate()
        )
    }

    fun recordError(code: String?) {
        _snapshot.value = _snapshot.value.copy(lastErrorCode = code)
    }

    fun exportRedactedReport(health: PermissionHealth): String {
        val snap = _snapshot.value
        return buildString {
            appendLine("=== Fluid Island Redacted Diagnostics ===")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Build Fingerprint: ${Build.DISPLAY}")
            appendLine("Display Refresh Rate: ${snap.displayRefreshRateHz} Hz")
            appendLine("Cutout: ${snap.detectedCutoutSummary}")
            appendLine("Service Running: ${snap.serviceRunning} (uptime=${snap.uptimeSeconds()}s)")
            appendLine("Overlay Backend: ${snap.activeBackend.label}")
            appendLine("Notification Listener Connected: ${snap.listenerConnected}")
            appendLine("Permissions -> Overlay=${health.overlayGranted}, Listener=${health.notificationListenerGranted}, Accessibility=${health.accessibilityServiceEnabled}, PhoneState=${health.readPhoneStateGranted}, Bluetooth=${health.bluetoothConnectGranted}, BatteryOptIgnored=${health.ignoringBatteryOptimizations}")
            appendLine("Counters -> Processed=${snap.processedNotificationCount}, Suppressed=${snap.suppressedNotificationCount}, QueueDepth=${snap.activeQueueDepth}")
            appendLine("Last Error Code: ${snap.lastErrorCode ?: "NONE"}")
            appendLine("Privacy Guarantee: Zero notification content, sender names, or action tokens included.")
        }
    }

    private fun readDisplayRefreshRate(): Float {
        val dm = context.getSystemService(DisplayManager::class.java)
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        return display?.refreshRate ?: 60f
    }
}
