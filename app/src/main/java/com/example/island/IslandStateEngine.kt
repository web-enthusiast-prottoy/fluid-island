package com.example.island

import com.example.core.diagnostics.DiagnosticsManager
import com.example.core.model.*
import com.example.notifications.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class IslandStateEngine(
    private val filter: NotificationFilter,
    private val deduplicator: NotificationDeduplicator,
    private val queue: NotificationQueue,
    private val diagnostics: DiagnosticsManager? = null,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val onRequestOpenApp: (IslandNotification) -> Unit = {},
    private val onRequestDismissSystemNotification: (String) -> Unit = {},
    private val onRequestToggleFlashlight: () -> Unit = {},
    private val onRequestOpenSettings: () -> Unit = {},
    private val onRequestShowQuickActions: (IslandState) -> Unit = {}
) {
    private val eventChannel = Channel<IslandEvent>(Channel.UNLIMITED)

    private var settings = IslandSettings()
    private var systemStatus = SystemStatus()
    private val activeActivities = linkedMapOf<String, ActivityModel>()
    private var timeoutJob: Job? = null

    private val _state = MutableStateFlow<IslandState>(IslandState.Idle(systemStatus))
    val state: StateFlow<IslandState> = _state.asStateFlow()

    init {
        scope.launch {
            for (event in eventChannel) {
                processEvent(event)
            }
        }
    }

    fun dispatch(event: IslandEvent) {
        eventChannel.trySend(event)
    }

    suspend fun dispatchAndWait(event: IslandEvent) {
        processEvent(event)
    }

    private fun processEvent(event: IslandEvent) {
        when (event) {
            is IslandEvent.SettingsUpdated -> {
                settings = event.settings
                queue.setMaxCapacity(settings.notifications.queueLimit)
                reconcileCurrentState()
            }

            is IslandEvent.BatteryChanged -> {
                systemStatus = systemStatus.copy(battery = event.battery)
                updateChargingActivity(event.battery)
                refreshSystemStatusInState()
            }

            is IslandEvent.NetworkChanged -> {
                systemStatus = systemStatus.copy(network = event.network)
                refreshSystemStatusInState()
            }

            is IslandEvent.BluetoothChanged -> {
                systemStatus = systemStatus.copy(bluetooth = event.bluetooth)
                updateBluetoothActivity(event.bluetooth)
                refreshSystemStatusInState()
            }

            is IslandEvent.FlashlightChanged -> {
                systemStatus = systemStatus.copy(isFlashlightOn = event.isOn)
                if (event.isOn && settings.liveActivities.enabled && settings.liveActivities.enableFlashlight) {
                    activeActivities["flashlight"] = ActivityModel.Flashlight(isOn = true)
                } else {
                    activeActivities.remove("flashlight")
                }
                refreshSystemStatusInState()
            }

            is IslandEvent.ActivityUpdated -> {
                if (isActivityTypeEnabled(event.activity)) {
                    activeActivities[event.activity.id] = event.activity
                } else {
                    activeActivities.remove(event.activity.id)
                }
                val current = _state.value
                if (current is IslandState.Idle || current is IslandState.LiveActivity || current is IslandState.MultipleActivities) {
                    _state.value = resolveDefaultVisibleState()
                }
            }

            is IslandEvent.ActivityRemoved -> {
                activeActivities.remove(event.activityId)
                val current = _state.value
                if (current is IslandState.LiveActivity || current is IslandState.MultipleActivities) {
                    _state.value = resolveDefaultVisibleState()
                }
            }

            is IslandEvent.EnvironmentChanged -> {
                val prevLocked = systemStatus.isScreenLocked
                systemStatus = systemStatus.copy(
                    isScreenLocked = event.isScreenLocked ?: systemStatus.isScreenLocked,
                    isScreenOff = event.isScreenOff ?: systemStatus.isScreenOff,
                    isDoNotDisturbActive = event.isDoNotDisturb ?: systemStatus.isDoNotDisturbActive,
                    isLandscape = event.isLandscape ?: systemStatus.isLandscape,
                    isFullscreen = event.isFullscreen ?: systemStatus.isFullscreen,
                    isScreenRecording = event.isScreenRecording ?: systemStatus.isScreenRecording
                )
                if (!prevLocked && systemStatus.isScreenLocked && !settings.privacy.showOnLockScreen) {
                    clearSensitiveState()
                }
                reconcileCurrentState()
            }

            is IslandEvent.NotificationReceived -> handleIncomingNotification(event.notification)

            is IslandEvent.NotificationRemoved -> {
                queue.removeByKey(event.key)
                activeActivities.values.removeAll {
                    (it is ActivityModel.Call && it.notificationKey == event.key) ||
                        it.id.endsWith(event.key)
                }
                diagnostics?.updateQueueDepth(queue.size())
                val current = _state.value
                if ((current is IslandState.Compact && current.notification.key == event.key) ||
                    (current is IslandState.Expanded && current.notification.key == event.key)
                ) {
                    cancelTimeout()
                    _state.value = resolveDefaultVisibleState()
                } else if (current is IslandState.LiveActivity || current is IslandState.MultipleActivities) {
                    _state.value = resolveDefaultVisibleState()
                }
            }

            IslandEvent.Tap -> handleGestureAction(resolveGestureAction(GestureDecision.TAP))
            IslandEvent.DoubleTap -> handleGestureAction(resolveGestureAction(GestureDecision.DOUBLE_TAP))
            IslandEvent.LongPress -> handleGestureAction(resolveGestureAction(GestureDecision.LONG_PRESS))
            IslandEvent.SwipeUp -> handleGestureAction(settings.gestures.swipeUp)
            IslandEvent.SwipeDown -> handleGestureAction(settings.gestures.swipeDown)
            IslandEvent.SwipeLeft -> handleGestureAction(settings.gestures.swipeLeft)
            IslandEvent.SwipeRight -> handleGestureAction(settings.gestures.swipeRight)

            IslandEvent.Timeout -> {
                val current = _state.value
                if (current is IslandState.Compact || current is IslandState.Expanded) {
                    val next = if (settings.notifications.queueBehavior == QueueBehavior.CYCLE) {
                        queue.pollNext(clockMs())
                    } else null
                    diagnostics?.updateQueueDepth(queue.size())
                    if (next != null) {
                        presentNotification(next, forceExpand = false)
                    } else {
                        _state.value = resolveDefaultVisibleState()
                    }
                }
            }

            IslandEvent.ClearSensitiveMemory -> {
                clearSensitiveState()
                reconcileCurrentState()
            }

            IslandEvent.ReconcileAfterReconnect -> {
                reconcileCurrentState()
            }
        }
    }

    private fun handleIncomingNotification(raw: IslandNotification) {
        if (hiddenReason() != null) {
            diagnostics?.recordNotificationSuppressed()
            return
        }

        val decision = filter.evaluate(raw, settings, systemStatus)
        val formatted = filter.applyFormatting(raw, decision, settings)
        if (formatted == null) {
            diagnostics?.recordNotificationSuppressed()
            return
        }

        val current = _state.value
        val activeNotif = when (current) {
            is IslandState.Compact -> current.notification
            is IslandState.Expanded -> current.notification
            else -> null
        }

        val dedup = deduplicator.process(
            incoming = formatted,
            currentActive = activeNotif,
            queuedItems = queue.snapshot(),
            repeatedBehavior = settings.notifications.repeatedUpdateBehavior,
            nowMs = clockMs()
        )

        if (dedup.outcome == DeduplicationOutcome.DUPLICATE_IGNORE) {
            diagnostics?.recordNotificationSuppressed()
            return
        }

        val item = dedup.notification
        val autoExpand = (decision as? FilterDecision.Allow)?.rule?.autoExpand ?: settings.notifications.autoExpand

        when (current) {
            is IslandState.Expanded -> {
                if (dedup.outcome == DeduplicationOutcome.UPDATE_IN_PLACE ||
                    dedup.outcome == DeduplicationOutcome.MERGED_WITH_EXISTING
                ) {
                    _state.value = current.copy(notification = item, queueCount = queue.size())
                } else {
                    queue.enqueue(item, clockMs())
                    _state.value = current.copy(queueCount = queue.size())
                }
            }

            is IslandState.Compact -> {
                if (dedup.outcome == DeduplicationOutcome.UPDATE_IN_PLACE ||
                    dedup.outcome == DeduplicationOutcome.MERGED_WITH_EXISTING ||
                    settings.notifications.queueBehavior == QueueBehavior.REPLACE
                ) {
                    presentNotification(item, forceExpand = autoExpand)
                } else {
                    queue.enqueue(item, clockMs())
                    _state.value = current.copy(queueCount = queue.size())
                }
            }

            else -> {
                presentNotification(item, forceExpand = autoExpand)
            }
        }
        diagnostics?.recordNotificationProcessed(queue.size())
    }

    private fun presentNotification(notification: IslandNotification, forceExpand: Boolean) {
        queue.recordDisplayed(notification)
        if (!notification.isSimulated && settings.notifications.autoClearNativeNotificationOnShow) {
            onRequestDismissSystemNotification(notification.key)
        }
        val shouldExpand = forceExpand ||
            settings.notifications.defaultArrivalState == NotificationArrivalState.EXPANDED
        if (shouldExpand) {
            _state.value = IslandState.Expanded(notification, systemStatus, queue.size())
            scheduleTimeout(settings.notifications.expandedDurationSeconds)
        } else {
            _state.value = IslandState.Compact(notification, systemStatus, queue.size())
            val ruleDuration = settings.resolveAppRule(notification.packageName, systemStatus.isScreenLocked).compactDurationSeconds
            scheduleTimeout(ruleDuration)
        }
    }

    private fun resolveGestureAction(decision: GestureDecision): GestureAction {
        val g = settings.gestures
        return when (_state.value) {
            is IslandState.Idle -> when (decision) {
                GestureDecision.TAP -> g.idleTap
                GestureDecision.DOUBLE_TAP -> g.idleDoubleTap
                GestureDecision.LONG_PRESS -> g.idleLongPress
                else -> GestureAction.NONE
            }
            is IslandState.Compact -> when (decision) {
                GestureDecision.TAP -> g.compactTap
                GestureDecision.DOUBLE_TAP -> g.compactDoubleTap
                GestureDecision.LONG_PRESS -> g.compactLongPress
                else -> GestureAction.NONE
            }
            is IslandState.Expanded -> when (decision) {
                GestureDecision.TAP -> g.expandedTap
                GestureDecision.DOUBLE_TAP -> g.expandedDoubleTap
                GestureDecision.LONG_PRESS -> g.expandedLongPress
                else -> GestureAction.NONE
            }
            is IslandState.LiveActivity, is IslandState.MultipleActivities -> when (decision) {
                GestureDecision.TAP -> g.activityTap
                GestureDecision.LONG_PRESS -> g.activityLongPress
                else -> GestureAction.NONE
            }
            is IslandState.Hidden -> GestureAction.NONE
        }
    }

    private fun handleGestureAction(action: GestureAction) {
        val current = _state.value
        when (action) {
            GestureAction.NONE -> Unit

            GestureAction.EXPAND -> {
                when (current) {
                    is IslandState.Compact -> {
                        _state.value = IslandState.Expanded(current.notification, systemStatus, queue.size())
                        scheduleTimeout(settings.notifications.expandedDurationSeconds)
                    }
                    is IslandState.LiveActivity -> {
                        _state.value = current.copy(expanded = true)
                    }
                    is IslandState.MultipleActivities -> {
                        _state.value = current.copy(expanded = true)
                    }
                    else -> Unit
                }
            }

            GestureAction.COLLAPSE -> {
                when (current) {
                    is IslandState.Expanded -> {
                        _state.value = IslandState.Compact(current.notification, systemStatus, queue.size())
                        scheduleTimeout(settings.notifications.compactDurationSeconds)
                    }
                    is IslandState.LiveActivity -> _state.value = current.copy(expanded = false)
                    is IslandState.MultipleActivities -> _state.value = current.copy(expanded = false)
                    else -> Unit
                }
            }

            GestureAction.DISMISS, GestureAction.TEMPORARILY_HIDE -> {
                cancelTimeout()
                when (current) {
                    is IslandState.Compact -> {
                        if (settings.notifications.dismissSystemNotification) {
                            onRequestDismissSystemNotification(current.notification.key)
                        }
                        // Restore Idle (or previous LiveActivity) immediately without reopening queued items
                        _state.value = resolveDefaultVisibleState()
                    }
                    is IslandState.Expanded -> {
                        if (settings.notifications.dismissSystemNotification) {
                            onRequestDismissSystemNotification(current.notification.key)
                        }
                        _state.value = resolveDefaultVisibleState()
                    }
                    is IslandState.LiveActivity -> {
                        if (current.expanded) {
                            _state.value = current.copy(expanded = false)
                        } else {
                            _state.value = IslandState.Idle(systemStatus)
                        }
                    }
                    is IslandState.MultipleActivities -> {
                        if (current.expanded) {
                            _state.value = current.copy(expanded = false)
                        } else {
                            _state.value = IslandState.Idle(systemStatus)
                        }
                    }
                    else -> Unit
                }
            }

            GestureAction.OPEN_APP -> {
                when (current) {
                    is IslandState.Compact -> onRequestOpenApp(current.notification)
                    is IslandState.Expanded -> onRequestOpenApp(current.notification)
                    else -> Unit
                }
            }

            GestureAction.NEXT_NOTIFICATION -> {
                val next = queue.pollNext(clockMs())
                diagnostics?.updateQueueDepth(queue.size())
                if (next != null) {
                    presentNotification(next, forceExpand = current is IslandState.Expanded)
                }
            }

            GestureAction.PREVIOUS_NOTIFICATION -> {
                val active = when (current) {
                    is IslandState.Compact -> current.notification
                    is IslandState.Expanded -> current.notification
                    else -> null
                } ?: return
                val prev = queue.previousFrom(active) ?: return
                presentNotification(prev, forceExpand = current is IslandState.Expanded)
            }

            GestureAction.TOGGLE_FLASHLIGHT -> onRequestToggleFlashlight()
            GestureAction.OPEN_SETTINGS -> onRequestOpenSettings()
            GestureAction.QUICK_ACTIONS -> onRequestShowQuickActions(current)
            GestureAction.SHOW_SYSTEM_INFO -> {
                if (current is IslandState.Idle) {
                    _state.value = IslandState.Idle(systemStatus)
                }
            }
            GestureAction.SHOW_NOTIFICATION_LIST -> {
                if (current is IslandState.Compact) {
                    _state.value = IslandState.Expanded(current.notification, systemStatus, queue.size())
                }
            }
        }
    }

    private fun scheduleTimeout(durationSeconds: Int) {
        cancelTimeout()
        if (settings.notifications.persistentMode || durationSeconds <= 0) return
        val delayMs = durationSeconds * 1000L
        timeoutJob = scope.launch {
            delay(delayMs)
            dispatch(IslandEvent.Timeout)
        }
    }

    private fun cancelTimeout() {
        timeoutJob?.cancel()
        timeoutJob = null
    }

    private fun reconcileCurrentState() {
        val reason = hiddenReason()
        if (reason != null) {
            cancelTimeout()
            _state.value = IslandState.Hidden(reason, systemStatus)
            return
        }
        val current = _state.value
        if (current is IslandState.Hidden) {
            _state.value = resolveDefaultVisibleState()
        } else {
            refreshSystemStatusInState()
        }
    }

    private fun refreshSystemStatusInState() {
        if (hiddenReason() != null) return
        _state.value = when (val current = _state.value) {
            is IslandState.Idle -> {
                val sorted = sortedActivities()
                if (sorted.isNotEmpty()) resolveDefaultVisibleState() else current.copy(systemStatus = systemStatus)
            }
            is IslandState.Compact -> current.copy(systemStatus = systemStatus)
            is IslandState.Expanded -> current.copy(systemStatus = systemStatus)
            is IslandState.LiveActivity -> {
                val updated = activeActivities[current.activity.id]
                if (updated != null) current.copy(activity = updated, systemStatus = systemStatus)
                else resolveDefaultVisibleState()
            }
            is IslandState.MultipleActivities -> {
                val p = activeActivities[current.primary.id]
                val s = activeActivities[current.secondary.id]
                if (p != null && s != null) current.copy(primary = p, secondary = s, systemStatus = systemStatus)
                else resolveDefaultVisibleState()
            }
            is IslandState.Hidden -> current
        }
    }

    private fun resolveDefaultVisibleState(): IslandState {
        val reason = hiddenReason()
        if (reason != null) return IslandState.Hidden(reason, systemStatus)
        val sorted = sortedActivities()
        return when {
            sorted.size >= 2 && settings.liveActivities.enableSecondaryBubble ->
                IslandState.MultipleActivities(sorted[0], sorted[1], systemStatus)
            sorted.isNotEmpty() ->
                IslandState.LiveActivity(sorted[0], systemStatus)
            else ->
                IslandState.Idle(systemStatus)
        }
    }

    private fun sortedActivities(): List<ActivityModel> {
        if (!settings.liveActivities.enabled) return emptyList()
        return activeActivities.values
            .filter { isActivityTypeEnabled(it) }
            .sortedByDescending { it.priority }
    }

    private fun isActivityTypeEnabled(activity: ActivityModel): Boolean {
        val cfg = settings.liveActivities
        if (!cfg.enabled) return false
        return when (activity) {
            is ActivityModel.Charging -> cfg.enableCharging
            is ActivityModel.Music -> cfg.enableMusic && activity.isPlaying
            is ActivityModel.Flashlight -> cfg.enableFlashlight && activity.isOn
            is ActivityModel.Timer -> cfg.enableTimer
            is ActivityModel.BluetoothDevice -> cfg.enableBluetooth
            is ActivityModel.Call -> cfg.enableCalls
            is ActivityModel.Navigation -> cfg.enableNavigation
            is ActivityModel.Progress -> when (activity.kind) {
                ActivityModel.Progress.Kind.DOWNLOAD -> cfg.enableDownloads
                ActivityModel.Progress.Kind.SCREEN_RECORDING -> cfg.enableScreenRecording
                else -> cfg.enableThirdPartyProgress
            }
        }
    }

    private var wasCharging = false

    private fun updateChargingActivity(battery: BatteryState) {
        if (battery.isCharging && !wasCharging && settings.liveActivities.enabled && settings.liveActivities.enableCharging) {
            wasCharging = true
            activeActivities["charging"] = ActivityModel.Charging(
                percentage = battery.percentage,
                remainingMinutes = battery.remainingChargeMinutes,
                temperatureCelsius = battery.temperatureCelsius
            )
            scope.launch {
                delay(4000L)
                activeActivities.remove("charging")
                if (_state.value is IslandState.LiveActivity || _state.value is IslandState.MultipleActivities) {
                    _state.value = resolveDefaultVisibleState()
                }
            }
        } else if (!battery.isCharging) {
            wasCharging = false
            activeActivities.remove("charging")
        }
    }

    private fun updateBluetoothActivity(bt: BluetoothState) {
        if (!bt.connectedDeviceName.isNullOrBlank() && settings.liveActivities.enabled && settings.liveActivities.enableBluetooth) {
            activeActivities["bluetooth"] = ActivityModel.BluetoothDevice(
                deviceName = bt.connectedDeviceName,
                batteryPercent = bt.connectedBatteryPercent
            )
        } else {
            activeActivities.remove("bluetooth")
        }
    }

    private fun hiddenReason(): IslandState.HiddenReason? {
        if (!settings.enabled) return IslandState.HiddenReason.DISABLED
        if (settings.quickPausedUntilMs > clockMs()) return IslandState.HiddenReason.PAUSED
        if (systemStatus.isScreenOff) return IslandState.HiddenReason.PAUSED
        if (systemStatus.isScreenLocked && (!settings.privacy.showOnLockScreen || !settings.visibility.showOnLockScreen)) {
            return IslandState.HiddenReason.LOCK_SCREEN
        }
        if (systemStatus.isLandscape && (settings.position.hideInLandscape || !settings.visibility.showInLandscape)) {
            return IslandState.HiddenReason.LANDSCAPE
        }
        if (systemStatus.isFullscreen && (settings.position.hideInFullscreen || !settings.visibility.showInFullscreen)) {
            return IslandState.HiddenReason.FULLSCREEN
        }
        return null
    }

    private fun clearSensitiveState() {
        queue.clear()
        deduplicator.clear()
        diagnostics?.updateQueueDepth(0)
        val current = _state.value
        if (current is IslandState.Compact || current is IslandState.Expanded) {
            cancelTimeout()
            _state.value = IslandState.Idle(systemStatus)
        }
    }
}
