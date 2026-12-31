package com.example.core.permissions

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.services.IslandAccessibilityService
import com.example.services.IslandNotificationService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PermissionHealth(
    val overlayGranted: Boolean = false,
    val notificationListenerGranted: Boolean = false,
    val accessibilityServiceEnabled: Boolean = false,
    val postNotificationsGranted: Boolean = true,
    val readPhoneStateGranted: Boolean = false,
    val bluetoothConnectGranted: Boolean = false,
    val cameraGranted: Boolean = false,
    val ignoringBatteryOptimizations: Boolean = false
) {
    val coreOverlayReady: Boolean get() = overlayGranted || accessibilityServiceEnabled
    val coreNotificationsReady: Boolean get() = notificationListenerGranted
}

class PermissionManager(private val context: Context) {

    private val _health = MutableStateFlow(readCurrentHealth())
    val health: StateFlow<PermissionHealth> = _health.asStateFlow()

    fun refresh(): PermissionHealth {
        val updated = readCurrentHealth()
        _health.value = updated
        return updated
    }

    private fun readCurrentHealth(): PermissionHealth {
        val overlay = Settings.canDrawOverlays(context)
        val listenerEnabled = NotificationManagerCompat
            .getEnabledListenerPackages(context)
            .contains(context.packageName)

        val accessibilityEnabled = isAccessibilityServiceEnabled()

        val postNotif = if (Build.VERSION.SDK_INT >= 33) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true

        val phoneState = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

        val btConnect = if (Build.VERSION.SDK_INT >= 31) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else true

        val camera = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        val powerManager = context.getSystemService(PowerManager::class.java)
        val batteryOptIgnored = powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false

        return PermissionHealth(
            overlayGranted = overlay,
            notificationListenerGranted = listenerEnabled,
            accessibilityServiceEnabled = accessibilityEnabled,
            postNotificationsGranted = postNotif,
            readPhoneStateGranted = phoneState,
            bluetoothConnectGranted = btConnect,
            cameraGranted = camera,
            ignoringBatteryOptimizations = batteryOptIgnored
        )
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val am = context.getSystemService(AccessibilityManager::class.java) ?: return false
        val target = ComponentName(context, IslandAccessibilityService::class.java).flattenToShortString()
        val enabled = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        return enabled.any { it.resolveInfo?.serviceInfo?.let { si -> ComponentName(si.packageName, si.name).flattenToShortString() == target } == true }
    }

    fun overlaySettingsIntent(): Intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}")
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun notificationListenerSettingsIntent(): Intent {
        val intent = if (Build.VERSION.SDK_INT >= 30) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).apply {
                putExtra(
                    Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    ComponentName(context, IslandNotificationService::class.java).flattenToString()
                )
            }
        } else {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }
        return intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun notificationListenerListIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun accessibilitySettingsIntent(): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun appDetailsSettingsIntent(): Intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:${context.packageName}")
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun batteryOptimizationSettingsIntent(): Intent =
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun notificationPolicySettingsIntent(): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun statusBarNotificationSettingsIntent(): Intent {
        val candidates = listOf(
            Intent("android.settings.STATUS_BAR_SETTINGS"),
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
            Intent(Settings.ACTION_DISPLAY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        val pm = context.packageManager
        val chosen = candidates.firstOrNull { pm.resolveActivity(it, 0) != null }
            ?: Intent(Settings.ACTION_SETTINGS)
        return chosen.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun launchSafely(intent: Intent) {
        runCatching { context.startActivity(intent) }
            .onFailure {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
    }
}
