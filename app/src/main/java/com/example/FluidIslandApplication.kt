package com.example

import android.app.Application
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Intent
import com.example.core.diagnostics.DiagnosticsManager
import com.example.core.model.IslandAction
import com.example.core.model.IslandEvent
import com.example.core.model.IslandNotification
import com.example.core.model.IslandSettings
import com.example.core.model.IndicatorType
import com.example.core.permissions.PermissionManager
import com.example.core.preferences.SettingsRepository
import com.example.island.IslandStateEngine
import com.example.island.OverlayWindowController
import com.example.notifications.*
import com.example.providers.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class AppContainer(private val app: Application) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val settingsRepository = SettingsRepository(app)
    val permissionManager = PermissionManager(app)
    val diagnosticsManager = DiagnosticsManager(app)

    val notificationParser = NotificationParser(app)
    val notificationFilter = NotificationFilter()
    val notificationDeduplicator = NotificationDeduplicator()
    val notificationQueue = NotificationQueue()
    val notificationActionHandler = NotificationActionHandler(app)

    val overlayWindowController = OverlayWindowController(app, diagnosticsManager)

    var onCancelSystemNotification: ((String) -> Unit)? = null
    var pendingReplyTarget: Pair<IslandNotification, IslandAction>? = null

    lateinit var flashlightProvider: FlashlightProvider
        private set
    lateinit var mediaProvider: MediaProvider
        private set
    lateinit var timerProvider: TimerProvider
        private set
    lateinit var batteryProvider: BatteryProvider
        private set
    lateinit var networkProvider: NetworkProvider
        private set
    lateinit var bluetoothProvider: BluetoothProvider
        private set

    val stateEngine: IslandStateEngine = IslandStateEngine(
        filter = notificationFilter,
        deduplicator = notificationDeduplicator,
        queue = notificationQueue,
        diagnostics = diagnosticsManager,
        scope = appScope,
        onRequestOpenApp = { notif ->
            notificationActionHandler.openNotification(notif)
        },
        onRequestDismissSystemNotification = { key ->
            onCancelSystemNotification?.invoke(key)
        },
        onRequestToggleFlashlight = {
            flashlightProvider.toggle()
        },
        onRequestOpenSettings = {
            val intent = Intent(app, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            app.startActivity(intent)
        },
        onRequestShowQuickActions = { state ->
            // Expand compact notifications on long-press quick action request
            if (state is com.example.core.model.IslandState.Compact) {
                stateEngine.dispatch(IslandEvent.SwipeDown)
            }
        }
    )

    private var providersStarted = false

    init {
        batteryProvider = BatteryProvider(app) { battery ->
            stateEngine.dispatch(IslandEvent.BatteryChanged(battery))
        }
        networkProvider = NetworkProvider(app) { network ->
            stateEngine.dispatch(IslandEvent.NetworkChanged(network))
        }
        bluetoothProvider = BluetoothProvider(app) { bt ->
            stateEngine.dispatch(IslandEvent.BluetoothChanged(bt))
        }
        mediaProvider = MediaProvider(app) { music ->
            if (music != null) {
                stateEngine.dispatch(IslandEvent.ActivityUpdated(music))
            } else {
                stateEngine.dispatch(IslandEvent.ActivityRemoved("music"))
            }
        }
        flashlightProvider = FlashlightProvider(app) { isOn ->
            stateEngine.dispatch(IslandEvent.FlashlightChanged(isOn))
        }
        timerProvider = TimerProvider { timer ->
            if (timer != null) {
                stateEngine.dispatch(IslandEvent.ActivityUpdated(timer))
            } else {
                stateEngine.dispatch(IslandEvent.ActivityRemoved("timer"))
            }
        }

        appScope.launch {
            settingsRepository.settings.collectLatest { updated ->
                stateEngine.dispatch(IslandEvent.SettingsUpdated(updated))
                syncSpeedMonitoring(updated)
            }
        }
    }

    fun startSystemProviders() {
        if (providersStarted) return
        providersStarted = true
        batteryProvider.start()
        networkProvider.start()
        bluetoothProvider.start()
        flashlightProvider.start()
        if (permissionManager.refresh().notificationListenerGranted) {
            mediaProvider.start()
        }
        syncEnvironmentSnapshot()
        syncSpeedMonitoring(settingsRepository.settings.value)
    }

    fun stopSystemProviders() {
        if (!providersStarted) return
        providersStarted = false
        batteryProvider.stop()
        networkProvider.stop()
        bluetoothProvider.stop()
        flashlightProvider.stop()
        mediaProvider.stop()
    }

    fun syncEnvironmentSnapshot() {
        val kg = app.getSystemService(KeyguardManager::class.java)
        val nm = app.getSystemService(NotificationManager::class.java)
        val dnd = nm?.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        val landscape = app.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        stateEngine.dispatch(
            IslandEvent.EnvironmentChanged(
                isScreenLocked = kg?.isKeyguardLocked ?: false,
                isDoNotDisturb = dnd,
                isLandscape = landscape
            )
        )
    }

    fun syncSpeedMonitoring(settings: IslandSettings, screenOn: Boolean = true) {
        val speedEnabled = IndicatorType.NETWORK_SPEED in settings.indicators.enabledIndicators &&
            (IndicatorType.NETWORK_SPEED in settings.indicators.leftIndicators ||
                IndicatorType.NETWORK_SPEED in settings.indicators.rightIndicators)
        networkProvider.updateSpeedMonitoring(
            enabled = speedEnabled && settings.enabled,
            screenOn = screenOn,
            intervalMs = settings.indicators.networkSpeedIntervalMs
        )
    }

    fun onAccessibilityServiceChanged(wm: android.view.WindowManager?) {
        overlayWindowController.registerAccessibilityWindowManager(wm)
        permissionManager.refresh()
        if (wm != null) {
            appScope.launch {
                settingsRepository.update { cur ->
                    if (cur.useAccessibilityBackend) cur else cur.copy(useAccessibilityBackend = true)
                }
                if (settingsRepository.settings.value.enabled) {
                    com.example.services.IslandOverlayService.start(app)
                }
            }
        }
    }
}

class FluidIslandApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.startSystemProviders()
    }
}
