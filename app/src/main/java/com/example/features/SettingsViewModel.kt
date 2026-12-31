package com.example.features

import android.app.Application
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FluidIslandApplication
import com.example.core.diagnostics.DiagnosticsSnapshot
import com.example.core.model.*
import com.example.core.permissions.PermissionHealth
import com.example.features.components.PreviewPresetMode
import com.example.services.IslandOverlayService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class InstalledAppInfo(
    val packageName: String,
    val appName: String
)

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as FluidIslandApplication).container
    val settingsRepo = container.settingsRepository
    val permissionManager = container.permissionManager
    val diagnosticsManager = container.diagnosticsManager

    val settings: StateFlow<IslandSettings> = settingsRepo.settings
    val islandState: StateFlow<IslandState> = container.stateEngine.state
    val permissionHealth: StateFlow<PermissionHealth> = permissionManager.health
    val diagnostics: StateFlow<DiagnosticsSnapshot> = diagnosticsManager.snapshot

    private val _previewMode = MutableStateFlow(PreviewPresetMode.IDLE)
    val previewMode: StateFlow<PreviewPresetMode> = _previewMode.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        loadInstalledApps()
    }

    fun setPreviewMode(mode: PreviewPresetMode) {
        _previewMode.value = mode
    }

    fun refreshPermissions() {
        val h = permissionManager.refresh()
        if (h.coreOverlayReady && settings.value.enabled) {
            IslandOverlayService.start(getApplication())
        }
    }

    fun toggleMasterEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.update { it.copy(enabled = enabled, quickPausedUntilMs = 0L) }
            if (enabled && permissionManager.refresh().coreOverlayReady) {
                IslandOverlayService.start(getApplication())
            } else if (!enabled) {
                IslandOverlayService.stop(getApplication())
            }
        }
    }

    fun quickPause(minutes: Int) {
        viewModelScope.launch {
            val until = if (minutes <= 0) 0L else System.currentTimeMillis() + minutes * 60_000L
            settingsRepo.update { it.copy(quickPausedUntilMs = until) }
        }
    }

    fun restartOverlayService() {
        val ctx = getApplication<Application>()
        IslandOverlayService.stop(ctx)
        if (settings.value.enabled && permissionManager.refresh().coreOverlayReady) {
            IslandOverlayService.start(ctx)
            _statusBanner.value = "Overlay service restarted"
        } else {
            _statusBanner.value = "Overlay permission required to start service"
        }
    }

    fun sendTestNotification() {
        val ctx = getApplication<Application>()
        val iconBmp = runCatching {
            val drawable = ctx.packageManager.getApplicationIcon(ctx.packageName)
            drawableToBitmap(drawable, 72)
        }.getOrNull()

        val testNotif = IslandNotification(
            key = "test_preview_${System.currentTimeMillis()}",
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            sender = "Tanvir Ahmed",
            title = "Tanvir Ahmed",
            message = "Test notification: Free tomorrow at 5 PM?",
            postedAt = System.currentTimeMillis(),
            conversationId = "test_conv",
            channelId = "test_channel",
            groupKey = null,
            priority = 4,
            category = "msg",
            isSensitive = false,
            isOngoing = false,
            isGroupSummary = false,
            isSilent = false,
            appIconBitmap = iconBmp,
            isSimulated = true
        )
        container.stateEngine.dispatch(IslandEvent.NotificationReceived(testNotif))
        _previewMode.value = PreviewPresetMode.COMPACT
        _statusBanner.value = "Test event dispatched to island"
    }

    fun startBuiltInTimer(seconds: Long = 300L, title: String = "Focus Timer") {
        container.timerProvider.startTimer(title, seconds)
    }

    fun toggleBuiltInTimer() {
        container.timerProvider.togglePauseResume()
    }

    fun stopBuiltInTimer() {
        container.timerProvider.stopTimer()
    }

    fun toggleFlashlight() {
        container.flashlightProvider.toggle()
    }

    fun clearSensitiveMemory() {
        container.stateEngine.dispatch(IslandEvent.ClearSensitiveMemory)
        _statusBanner.value = "Cleared in-memory notification queue"
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            settingsRepo.update { it.copy(onboardingCompleted = true) }
            if (settings.value.enabled && permissionManager.refresh().coreOverlayReady) {
                IslandOverlayService.start(getApplication())
            }
        }
    }

    fun updateSettings(transform: (IslandSettings) -> IslandSettings) {
        viewModelScope.launch {
            settingsRepo.update(transform)
        }
    }

    fun applyProfile(preset: ProfilePreset) {
        viewModelScope.launch {
            settingsRepo.applyProfile(preset)
        }
    }

    fun exportSettingsJson(): String = settingsRepo.exportJson()

    fun importSettingsJson(raw: String) {
        viewModelScope.launch {
            settingsRepo.importJson(raw)
                .onSuccess { _statusBanner.value = "Configuration imported" }
                .onFailure { _statusBanner.value = "Import rejected: ${it.message}" }
        }
    }

    fun exportRedactedDiagnostics(): String =
        diagnosticsManager.exportRedactedReport(permissionManager.refresh())

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun resetSection(section: String) {
        viewModelScope.launch {
            when (section) {
                "appearance" -> settingsRepo.resetAppearance()
                "position" -> settingsRepo.resetPosition()
                "indicators" -> settingsRepo.resetIndicators()
                "notifications" -> settingsRepo.resetNotifications()
                "animations" -> settingsRepo.resetAnimations()
                "gestures" -> settingsRepo.resetGestures()
                "visibility" -> settingsRepo.resetVisibility()
                "privacy" -> settingsRepo.resetPrivacy()
                "factory" -> settingsRepo.factoryReset()
            }
            _statusBanner.value = "Reset $section to defaults"
        }
    }

    private fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val pm = getApplication<Application>().packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            val selfPkg = getApplication<Application>().packageName
            val list = resolved
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == selfPkg) return@mapNotNull null
                    val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                    InstalledAppInfo(pkg, label)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.appName.lowercase() }
            _installedApps.value = list
        }
    }

    private fun drawableToBitmap(drawable: Drawable, size: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) return drawable.bitmap
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(c)
        return bmp
    }
}
