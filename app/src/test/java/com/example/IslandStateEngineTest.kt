package com.example

import com.example.core.model.*
import com.example.island.IslandStateEngine
import com.example.notifications.NotificationDeduplicator
import com.example.notifications.NotificationFilter
import com.example.notifications.NotificationQueue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class IslandStateEngineTest {

    private fun notif(key: String, sender: String = "Tanvir", msg: String = "Free tomorrow?") = IslandNotification(
        key = key,
        packageName = "com.whatsapp",
        appName = "WhatsApp",
        sender = sender,
        title = sender,
        message = msg,
        postedAt = 10_000L,
        conversationId = sender,
        channelId = "msg",
        groupKey = null,
        priority = 4,
        category = "msg",
        isSensitive = false,
        isOngoing = false,
        isGroupSummary = false,
        isSilent = false,
        fingerprint = "$key|$sender|$msg"
    )

    @Test
    fun `notification transitions idle to compact, tap expands, swipe up restores idle`() = runTest {
        val engine = IslandStateEngine(
            filter = NotificationFilter(),
            deduplicator = NotificationDeduplicator(),
            queue = NotificationQueue(),
            scope = backgroundScope
        )
        // Turn off timeout via persistentMode for deterministic transition test
        engine.dispatchAndWait(
            IslandEvent.SettingsUpdated(
                IslandSettings(notifications = NotificationSettings(persistentMode = true))
            )
        )

        assertTrue(engine.state.value is IslandState.Idle)

        engine.dispatchAndWait(IslandEvent.NotificationReceived(notif("k1")))
        assertTrue(engine.state.value is IslandState.Compact)

        engine.dispatchAndWait(IslandEvent.Tap)
        assertTrue(engine.state.value is IslandState.Expanded)

        engine.dispatchAndWait(IslandEvent.SwipeUp)
        assertTrue(engine.state.value is IslandState.Idle)
    }

    @Test
    fun `live activity is interrupted by notification and restored after dismissal`() = runTest {
        val engine = IslandStateEngine(
            filter = NotificationFilter(),
            deduplicator = NotificationDeduplicator(),
            queue = NotificationQueue(),
            scope = backgroundScope
        )
        engine.dispatchAndWait(
            IslandEvent.SettingsUpdated(
                IslandSettings(notifications = NotificationSettings(persistentMode = true))
            )
        )

        val music = ActivityModel.Music(
            packageName = "com.spotify.music",
            trackTitle = "Midnight City",
            artist = "M83",
            isPlaying = true,
            positionMs = 1000L,
            durationMs = 180_000L
        )
        engine.dispatchAndWait(IslandEvent.ActivityUpdated(music))
        assertTrue(engine.state.value is IslandState.LiveActivity)

        engine.dispatchAndWait(IslandEvent.NotificationReceived(notif("k2")))
        assertTrue(engine.state.value is IslandState.Compact)

        engine.dispatchAndWait(IslandEvent.SwipeUp)
        val restored = engine.state.value
        assertTrue(restored is IslandState.LiveActivity)
        assertEquals("music", (restored as IslandState.LiveActivity).activity.id)
    }

    @Test
    fun `two active live activities compose into MultipleActivities and screen lock hides sensitive state`() = runTest {
        val engine = IslandStateEngine(
            filter = NotificationFilter(),
            deduplicator = NotificationDeduplicator(),
            queue = NotificationQueue(),
            scope = backgroundScope
        )
        engine.dispatchAndWait(
            IslandEvent.SettingsUpdated(
                IslandSettings(notifications = NotificationSettings(persistentMode = true))
            )
        )

        engine.dispatchAndWait(
            IslandEvent.ActivityUpdated(
                ActivityModel.Music(
                    packageName = "com.spotify.music",
                    trackTitle = "Track",
                    artist = "Artist",
                    isPlaying = true,
                    positionMs = 0L,
                    durationMs = 100_000L
                )
            )
        )
        engine.dispatchAndWait(
            IslandEvent.ActivityUpdated(
                ActivityModel.Timer(
                    title = "Timer",
                    remainingSeconds = 120L,
                    totalSeconds = 300L,
                    isRunning = true
                )
            )
        )

        assertTrue(engine.state.value is IslandState.MultipleActivities)

        engine.dispatchAndWait(IslandEvent.EnvironmentChanged(isScreenLocked = true))
        val hidden = engine.state.value
        assertTrue(hidden is IslandState.Hidden)
        assertEquals(IslandState.HiddenReason.LOCK_SCREEN, (hidden as IslandState.Hidden).reason)
    }

    @Test
    fun `autoClearNativeNotificationOnShow clears real system notifications on presentation only`() = runTest {
        val dismissedKeys = mutableListOf<String>()
        val engine = IslandStateEngine(
            filter = NotificationFilter(),
            deduplicator = NotificationDeduplicator(),
            queue = NotificationQueue(),
            scope = backgroundScope,
            onRequestDismissSystemNotification = { dismissedKeys.add(it) }
        )
        engine.dispatchAndWait(
            IslandEvent.SettingsUpdated(
                IslandSettings(
                    notifications = NotificationSettings(
                        persistentMode = true,
                        autoClearNativeNotificationOnShow = true
                    )
                )
            )
        )

        engine.dispatchAndWait(IslandEvent.NotificationReceived(notif("sim_1").copy(isSimulated = true)))
        assertTrue(dismissedKeys.isEmpty())

        engine.dispatchAndWait(IslandEvent.NotificationReceived(notif("real_1").copy(isSimulated = false)))
        assertEquals(listOf("real_1"), dismissedKeys)
    }
}
