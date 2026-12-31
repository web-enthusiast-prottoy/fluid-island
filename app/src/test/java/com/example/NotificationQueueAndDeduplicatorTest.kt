package com.example

import com.example.core.model.IslandNotification
import com.example.core.model.RepeatedUpdateBehavior
import com.example.notifications.DeduplicationOutcome
import com.example.notifications.NotificationDeduplicator
import com.example.notifications.NotificationQueue
import org.junit.Assert.*
import org.junit.Test

class NotificationQueueAndDeduplicatorTest {

    private fun sampleNotif(
        key: String,
        pkg: String = "com.whatsapp",
        sender: String? = "Tanvir",
        message: String? = "Hey",
        priority: Int = 3,
        postedAt: Long = 10_000L
    ) = IslandNotification(
        key = key,
        packageName = pkg,
        appName = "WhatsApp",
        sender = sender,
        title = sender,
        message = message,
        postedAt = postedAt,
        conversationId = sender,
        channelId = "msg",
        groupKey = null,
        priority = priority,
        category = "msg",
        isSensitive = false,
        isOngoing = false,
        isGroupSummary = false,
        isSilent = false,
        fingerprint = "$pkg|$sender|$message|$key"
    )

    @Test
    fun `queue respects priority order, capacity limit, and stale expiration`() {
        val queue = NotificationQueue(maxCapacity = 3, staleThresholdMs = 5_000L)
        queue.enqueue(sampleNotif("low", priority = 1, postedAt = 10_000L), nowMs = 10_000L)
        queue.enqueue(sampleNotif("high", priority = 5, postedAt = 10_000L), nowMs = 10_000L)
        queue.enqueue(sampleNotif("mid", priority = 3, postedAt = 10_000L), nowMs = 10_000L)
        queue.enqueue(sampleNotif("lowest", priority = 0, postedAt = 10_000L), nowMs = 10_000L)

        assertEquals(3, queue.size())
        assertEquals("high", queue.pollNext(nowMs = 10_500L)?.key)
        assertEquals("mid", queue.pollNext(nowMs = 10_500L)?.key)
        // Remaining "low" expires after 5s
        assertNull(queue.pollNext(nowMs = 20_000L))
    }

    @Test
    fun `deduplicator detects in-place update, repeated sender merge, and burst duplicates`() {
        val dedup = NotificationDeduplicator(duplicateWindowMs = 2_000L)
        val first = sampleNotif("k1", sender = "Tanvir", message = "Hello")

        val r1 = dedup.process(first, null, emptyList(), RepeatedUpdateBehavior.MERGE, nowMs = 1_000L)
        assertEquals(DeduplicationOutcome.NEW_ITEM, r1.outcome)

        // Exact same key + fingerprint within window -> ignored
        val rDup = dedup.process(first, first, emptyList(), RepeatedUpdateBehavior.MERGE, nowMs = 1_500L)
        assertEquals(DeduplicationOutcome.DUPLICATE_IGNORE, rDup.outcome)

        // Same key with new text -> in-place update
        val updated = first.copy(message = "Hello again", fingerprint = "new_fp")
        val rUpdate = dedup.process(updated, first, emptyList(), RepeatedUpdateBehavior.MERGE, nowMs = 3_000L)
        assertEquals(DeduplicationOutcome.UPDATE_IN_PLACE, rUpdate.outcome)

        // Different key, same sender -> merged when MERGE enabled
        val secondFromTanvir = sampleNotif("k2", sender = "Tanvir", message = "Free tomorrow?")
        val rMerge = dedup.process(secondFromTanvir, first, emptyList(), RepeatedUpdateBehavior.MERGE, nowMs = 3_500L)
        assertEquals(DeduplicationOutcome.MERGED_WITH_EXISTING, rMerge.outcome)
        assertTrue(rMerge.notification.message.orEmpty().contains("Hello"))
        assertTrue(rMerge.notification.message.orEmpty().contains("Free tomorrow?"))
    }
}
