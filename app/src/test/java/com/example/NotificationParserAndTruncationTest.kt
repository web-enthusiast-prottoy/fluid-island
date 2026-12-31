package com.example

import com.example.core.model.IslandNotification
import com.example.core.model.SenderDisplayMode
import com.example.notifications.NotificationParser
import org.junit.Assert.*
import org.junit.Test

class NotificationParserAndTruncationTest {

    @Test
    fun `grapheme truncation preserves Bangla and emoji clusters`() {
        val bangla = "আসসালামু আলাইকুম ভাই কেমন আছেন?"
        val truncated = NotificationParser.truncateGraphemes(bangla, 10)
        assertTrue(truncated.endsWith("…"))
        assertFalse(truncated.contains('\uFFFD'))

        val emojis = "👨‍👩‍👧‍👦🎉🔥👍🏽hello"
        val emojiTruncated = NotificationParser.truncateGraphemes(emojis, 3)
        assertEquals("👨‍👩‍👧‍👦🎉🔥…", emojiTruncated)
    }

    @Test
    fun `banking package heuristics identify financial apps without matching chat apps`() {
        assertTrue(NotificationParser.isLikelyBankingPackage("com.bKash.customerapp"))
        assertTrue(NotificationParser.isLikelyBankingPackage("com.chase.sig.android"))
        assertFalse(NotificationParser.isLikelyBankingPackage("com.whatsapp"))
        assertFalse(NotificationParser.isLikelyBankingPackage("com.facebook.orca"))
    }

    @Test
    fun `displaySender handles full, first, hidden, and missing fields safely`() {
        val notif = IslandNotification(
            key = "k1",
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            sender = "Tanvir Ahmed",
            title = "Tanvir Ahmed",
            message = "Free tomorrow?",
            postedAt = 1000L,
            conversationId = null,
            channelId = null,
            groupKey = null,
            priority = 3,
            category = null,
            isSensitive = false,
            isOngoing = false,
            isGroupSummary = false,
            isSilent = false
        )
        assertEquals("Tanvir Ahmed", notif.displaySender(SenderDisplayMode.FULL_NAME))
        assertEquals("Tanvir", notif.displaySender(SenderDisplayMode.FIRST_NAME))
        assertNull(notif.displaySender(SenderDisplayMode.HIDDEN))

        val missingSender = notif.copy(sender = null, title = null)
        assertNull(missingSender.displaySender(SenderDisplayMode.FULL_NAME))
    }
}
