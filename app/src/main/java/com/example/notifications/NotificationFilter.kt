package com.example.notifications

import com.example.core.model.*

sealed interface FilterDecision {
    data class Allow(val rule: EffectiveAppRule) : FilterDecision
    data class Redact(val rule: EffectiveAppRule) : FilterDecision
    data class Suppress(val reason: String) : FilterDecision
}

class NotificationFilter {

    fun evaluate(
        notification: IslandNotification,
        settings: IslandSettings,
        systemStatus: SystemStatus
    ): FilterDecision {
        if (!settings.enabled || settings.quickPausedUntilMs > System.currentTimeMillis()) {
            return FilterDecision.Suppress("Island disabled or paused")
        }
        if (settings.activeProfile == ProfilePreset.SLEEP) {
            return FilterDecision.Suppress("Sleep profile active")
        }
        if (!settings.notifications.enabled) {
            return FilterDecision.Suppress("Notifications disabled")
        }
        if (notification.isGroupSummary && settings.notifications.groupBehavior != GroupBehavior.COUNT) {
            return FilterDecision.Suppress("Group summary suppressed")
        }
        if (notification.isSilent && settings.notifications.ignoreSilentNotifications) {
            return FilterDecision.Suppress("Silent notification ignored")
        }
        if (notification.isOngoing && !settings.notifications.ongoingAsLiveActivity) {
            return FilterDecision.Suppress("Ongoing notification ignored")
        }
        if (systemStatus.isDoNotDisturbActive && settings.notifications.respectDoNotDisturb) {
            return FilterDecision.Suppress("Do Not Disturb active")
        }
        if (systemStatus.isScreenLocked && (!settings.privacy.showOnLockScreen || !settings.visibility.showOnLockScreen)) {
            return FilterDecision.Suppress("Hidden on lock screen")
        }

        val rule = settings.resolveAppRule(notification.packageName, systemStatus.isScreenLocked)
        if (!rule.enabled) {
            return FilterDecision.Suppress("App disabled by rule")
        }
        if (notification.channelId != null && notification.channelId in rule.mutedChannels) {
            return FilterDecision.Suppress("Channel muted")
        }

        val isBanking = settings.privacy.filterBankingApps &&
            NotificationParser.isLikelyBankingPackage(notification.packageName)

        if (isBanking || (notification.isSensitive && settings.privacy.redactSensitiveContent)) {
            return FilterDecision.Redact(
                rule.copy(
                    showSender = false,
                    showMessagePreview = false,
                    isSensitiveApp = true
                )
            )
        }

        if (!rule.showSender && !rule.showMessagePreview) {
            return FilterDecision.Redact(rule)
        }

        return FilterDecision.Allow(rule)
    }

    fun applyFormatting(
        notification: IslandNotification,
        decision: FilterDecision,
        settings: IslandSettings
    ): IslandNotification? {
        return when (decision) {
            is FilterDecision.Suppress -> null
            is FilterDecision.Redact -> notification.copy(
                sender = null,
                title = null,
                message = "Hidden notification",
                largeIconBitmap = null,
                actions = emptyList(),
                isSensitive = true
            )
            is FilterDecision.Allow -> {
                val rule = decision.rule
                val formattedSender = if (rule.showSender) {
                    notification.displaySender(settings.notifications.senderDisplayMode)
                } else null
                val formattedMessage = if (rule.showMessagePreview) {
                    notification.message
                } else null
                notification.copy(
                    sender = formattedSender,
                    message = formattedMessage
                )
            }
        }
    }
}
