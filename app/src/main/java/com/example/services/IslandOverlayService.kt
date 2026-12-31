package com.example.services

import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.FluidIslandApplication
import com.example.MainActivity
import com.example.R
import com.example.core.model.IslandEvent
import com.example.core.model.IslandState
import com.example.island.InteractiveHitTarget
import com.example.island.IslandInteractionListener
import com.example.notifications.NotificationActionHandler
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.combine

class IslandOverlayService : Service(), IslandInteractionListener {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var renderJob: Job? = null
    private var screenReceiverRegistered = false

    private val appContainer
        get() = (application as FluidIslandApplication).container

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val c = appContainer
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    c.syncSpeedMonitoring(c.settingsRepository.settings.value, screenOn = false)
                    c.stateEngine.dispatch(IslandEvent.EnvironmentChanged(isScreenOff = true))
                }
                Intent.ACTION_SCREEN_ON -> {
                    c.syncSpeedMonitoring(c.settingsRepository.settings.value, screenOn = true)
                    c.syncEnvironmentSnapshot()
                    c.stateEngine.dispatch(IslandEvent.EnvironmentChanged(isScreenOff = false))
                }
                Intent.ACTION_USER_PRESENT -> {
                    c.syncEnvironmentSnapshot()
                    c.stateEngine.dispatch(IslandEvent.EnvironmentChanged(isScreenLocked = false, isScreenOff = false))
                }
                NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> {
                    c.syncEnvironmentSnapshot()
                }
                Intent.ACTION_TIME_TICK,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED -> {
                    c.overlayWindowController.refreshClock()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val c = appContainer
        c.diagnosticsManager.setServiceRunning(true)
        c.startSystemProviders()
        startForegroundCompat()
        registerScreenReceiver()
        attachAndObserve()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val c = appContainer
        c.permissionManager.refresh()
        c.overlayWindowController.attachIfPermitted(
            settings = c.settingsRepository.settings.value,
            interactionListener = this
        )
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val c = appContainer
        val isLandscape = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        c.overlayWindowController.refreshConfiguration()
        c.stateEngine.dispatch(IslandEvent.EnvironmentChanged(isLandscape = isLandscape))
    }

    override fun onDestroy() {
        super.onDestroy()
        renderJob?.cancel()
        serviceScope.cancel()
        if (screenReceiverRegistered) {
            runCatching { unregisterReceiver(screenReceiver) }
            screenReceiverRegistered = false
        }
        val c = appContainer
        c.overlayWindowController.detach()
        c.diagnosticsManager.setServiceRunning(false)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onGestureEvent(event: IslandEvent) {
        appContainer.stateEngine.dispatch(event)
    }

    override fun onInteractiveHit(target: InteractiveHitTarget, state: IslandState) {
        val c = appContainer
        when (target) {
            is InteractiveHitTarget.NotificationAction -> {
                val notif = (state as? IslandState.Expanded)?.notification ?: return
                when (c.notificationActionHandler.executeAction(notif, target.action)) {
                    is NotificationActionHandler.ActionOutcome.RequiresReplyText -> {
                        c.pendingReplyTarget = notif to target.action
                        val replyIntent = Intent(this, InlineReplyActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        startActivity(replyIntent)
                    }
                    is NotificationActionHandler.ActionOutcome.Success -> {
                        c.stateEngine.dispatch(IslandEvent.SwipeUp)
                    }
                    is NotificationActionHandler.ActionOutcome.Failed -> Unit
                }
            }
            InteractiveHitTarget.OpenNotification -> {
                val notif = (state as? IslandState.Expanded)?.notification ?: return
                c.notificationActionHandler.openNotification(notif)
                c.stateEngine.dispatch(IslandEvent.SwipeUp)
            }
            InteractiveHitTarget.MediaPrevious -> c.mediaProvider.skipToPrevious()
            InteractiveHitTarget.MediaPlayPause -> c.mediaProvider.togglePlayPause()
            InteractiveHitTarget.MediaNext -> c.mediaProvider.skipToNext()
            InteractiveHitTarget.TimerPlayPause -> c.timerProvider.togglePauseResume()
            InteractiveHitTarget.TimerStop -> c.timerProvider.stopTimer()
            InteractiveHitTarget.FlashlightToggle -> c.flashlightProvider.toggle()
        }
    }

    private fun attachAndObserve() {
        val c = appContainer
        renderJob?.cancel()
        renderJob = serviceScope.launch {
            combine(
                c.stateEngine.state,
                c.settingsRepository.settings,
                c.overlayWindowController.accessibilityAvailable
            ) { state, settings, _ -> state to settings }
                .collect { (state, settings) ->
                    c.overlayWindowController.attachIfPermitted(settings, this@IslandOverlayService)
                    c.overlayWindowController.render(state, settings)
                }
        }
    }

    private fun registerScreenReceiver() {
        if (screenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        screenReceiverRegistered = true
    }

    private fun startForegroundCompat() {
        val channelId = "fluid_island_overlay_channel"
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                channelId,
                getString(R.string.fgs_channel_name),
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = getString(R.string.fgs_channel_desc)
                setShowBadge(false)
            }
            nm?.createNotificationChannel(channel)
        }

        val tapIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.fgs_notification_title))
            .setContentText(getString(R.string.fgs_notification_body))
            .setContentIntent(tapIntent)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val NOTIFICATION_ID = 4201

        fun start(context: Context) {
            val intent = Intent(context, IslandOverlayService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= 26) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, IslandOverlayService::class.java))
        }
    }
}
