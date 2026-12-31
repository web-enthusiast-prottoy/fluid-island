package com.example.services

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.FluidIslandApplication
import com.example.core.model.IslandEvent

class IslandNotificationService : NotificationListenerService() {

    private val appContainer
        get() = (application as FluidIslandApplication).container

    private val ongoingActivityKeys = mutableMapOf<String, String>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        val c = appContainer
        c.diagnosticsManager.setListenerConnected(true)
        c.permissionManager.refresh()
        c.onCancelSystemNotification = { key ->
            runCatching { cancelNotification(key) }
        }
        c.mediaProvider.start()

        // Reconcile existing active notifications silently without replaying historical alerts
        runCatching {
            val active = activeNotifications ?: emptyArray()
            val settings = c.settingsRepository.settings.value
            for (sbn in active) {
                val parsed = c.notificationParser.parse(sbn, currentRanking) ?: continue
                if (parsed.isOngoing && settings.notifications.ongoingAsLiveActivity) {
                    val activity = c.notificationParser.extractLiveActivity(sbn, parsed)
                    if (activity != null) {
                        ongoingActivityKeys[sbn.key] = activity.id
                        c.stateEngine.dispatch(IslandEvent.ActivityUpdated(activity))
                    }
                }
            }
        }
        c.stateEngine.dispatch(IslandEvent.ReconcileAfterReconnect)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification, rankingMap: RankingMap) {
        val c = appContainer
        val settings = c.settingsRepository.settings.value
        val parsed = c.notificationParser.parse(sbn, rankingMap) ?: return

        if (parsed.isOngoing && settings.notifications.ongoingAsLiveActivity) {
            val activity = c.notificationParser.extractLiveActivity(sbn, parsed)
            if (activity != null) {
                ongoingActivityKeys[sbn.key] = activity.id
                c.stateEngine.dispatch(IslandEvent.ActivityUpdated(activity))
                return
            }
        }

        c.stateEngine.dispatch(IslandEvent.NotificationReceived(parsed))
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        val c = appContainer
        val activityId = ongoingActivityKeys.remove(sbn.key)
        if (activityId != null) {
            c.stateEngine.dispatch(IslandEvent.ActivityRemoved(activityId))
        }
        c.stateEngine.dispatch(IslandEvent.NotificationRemoved(sbn.key))
    }

    override fun onNotificationRankingUpdate(rankingMap: RankingMap) {
        super.onNotificationRankingUpdate(rankingMap)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        val c = appContainer
        ongoingActivityKeys.clear()
        c.onCancelSystemNotification = null
        c.mediaProvider.stop()
        c.diagnosticsManager.setListenerConnected(false)
        c.permissionManager.refresh()
        c.stateEngine.dispatch(IslandEvent.ClearSensitiveMemory)
    }
}
