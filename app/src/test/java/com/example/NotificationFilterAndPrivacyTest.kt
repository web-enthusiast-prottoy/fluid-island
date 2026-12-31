package com.example

import com.example.core.model.*
import com.example.notifications.FilterDecision
import com.example.notifications.NotificationFilter
import org.junit.Assert.*
import org.junit.Test

class NotificationFilterAndPrivacyTest {

    private val filter = NotificationFilter()

    private fun notif(
        pkg: String = "com.whatsapp",
        sender: String? = "Tanvir",
        msg: String? = "Hey",
        isSilent: Boolean = false,
        isSensitive: Boolean = false,
        channelId: String? = "chats"
    ) = IslandNotification(
        key = "k_$pkg",
        packageName = pkg,
        appName = "App",
        sender = sender,
        title = sender,
        message = msg,
        postedAt = 1000L,
        conversationId = null,
        channelId = channelId,
        groupKey = null,
        priority = 3,
        category = "msg",
        isSensitive = isSensitive,
        isOngoing = false,
        isGroupSummary = false,
        isSilent = isSilent
    )

    @Test
    fun `per-app override inherits global settings and overrides specific fields`() {
        val settings = IslandSettings(
            notifications = NotificationSettings(
                compactDurationSeconds = 8,
                autoExpand = false,
                perAppOverrides = mapOf(
                    "com.whatsapp" to PerAppOverride(
                        packageName = "com.whatsapp",
                        compactDurationSeconds = 12,
                        mutedChannels = setOf("spam_channel")
                    )
                )
            )
        )

        val whatsappRule = settings.resolveAppRule("com.whatsapp", isScreenLocked = false)
        assertEquals(12, whatsappRule.compactDurationSeconds)
        assertFalse(whatsappRule.autoExpand) // inherited
        assertTrue("spam_channel" in whatsappRule.mutedChannels)

        val gmailRule = settings.resolveAppRule("com.google.android.gm", isScreenLocked = false)
        assertEquals(8, gmailRule.compactDurationSeconds)
    }

    @Test
    fun `lock screen, DND, silent, and banking redaction rules work accurately`() {
        val settings = IslandSettings()

        // Lock screen hidden by default
        val lockDecision = filter.evaluate(notif(), settings, SystemStatus(isScreenLocked = true))
        assertTrue(lockDecision is FilterDecision.Suppress)

        // DND respected by default
        val dndDecision = filter.evaluate(notif(), settings, SystemStatus(isDoNotDisturbActive = true))
        assertTrue(dndDecision is FilterDecision.Suppress)

        // Silent ignored by default
        val silentDecision = filter.evaluate(notif(isSilent = true), settings, SystemStatus())
        assertTrue(silentDecision is FilterDecision.Suppress)

        // Banking app redacted
        val bankNotif = notif(pkg = "com.chase.sig.android", msg = "Balance $5000")
        val bankDecision = filter.evaluate(bankNotif, settings, SystemStatus())
        assertTrue(bankDecision is FilterDecision.Redact)
        val formatted = filter.applyFormatting(bankNotif, bankDecision, settings)!!
        assertNull(formatted.sender)
        assertEquals("Hidden notification", formatted.message)

        // Privacy profile hides sender and message
        val privacySettings = settings.copy(activeProfile = ProfilePreset.PRIVACY)
        val privDecision = filter.evaluate(notif(), privacySettings, SystemStatus())
        assertTrue(privDecision is FilterDecision.Redact)
    }
}
