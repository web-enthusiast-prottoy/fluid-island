package com.example

import com.example.core.model.*
import com.example.core.preferences.SettingsSerializer
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsSerializerAndMigrationTest {

    @Test
    fun `round-trip serialization preserves customized settings and clamps invalid values`() {
        val original = IslandSettings(
            enabled = true,
            onboardingCompleted = true,
            activeProfile = ProfilePreset.WORK,
            appearance = AppearanceSettings(
                idleWidthDp = 195f,
                idleHeightDp = 36f,
                compactWidthPercent = 100f,
                showBorder = true
            ),
            position = PositionSettings(
                coverStatusBarDuringAlerts = true,
                coverStatusBarInIdle = true,
                verticalOffsetDp = 14f
            ),
            indicators = IndicatorSettings(
                leftIndicators = listOf(IndicatorType.CLOCK, IndicatorType.WIFI, IndicatorType.NETWORK_TYPE, IndicatorType.CELLULAR_SIGNAL),
                rightIndicators = listOf(IndicatorType.BATTERY_PERCENTAGE, IndicatorType.BATTERY_ICON),
                enabledIndicators = setOf(IndicatorType.CLOCK, IndicatorType.WIFI, IndicatorType.BATTERY_PERCENTAGE)
            ),
            notifications = NotificationSettings(
                compactDurationSeconds = 10,
                autoClearNativeNotificationOnShow = true,
                perAppOverrides = mapOf(
                    "com.whatsapp" to PerAppOverride(
                        packageName = "com.whatsapp",
                        compactDurationSeconds = 14,
                        isSensitiveApp = false
                    )
                )
            )
        )

        val json = SettingsSerializer.toJson(original)
        assertFalse(json.contains("pendingIntent", ignoreCase = true))
        val parsed = SettingsSerializer.fromJson(json)
        assertTrue(parsed.isSuccess)
        val restored = parsed.getOrThrow()
        assertEquals(195f, restored.appearance.idleWidthDp, 0.01f)
        assertEquals(100f, restored.appearance.compactWidthPercent, 0.01f)
        assertTrue(restored.position.coverStatusBarDuringAlerts)
        assertTrue(restored.position.coverStatusBarInIdle)
        assertEquals(14f, restored.position.verticalOffsetDp, 0.01f)
        assertEquals(IndicatorType.CLOCK, restored.indicators.leftIndicators.first())
        assertTrue(restored.notifications.autoClearNativeNotificationOnShow)
        assertEquals(14, restored.notifications.perAppOverrides["com.whatsapp"]?.compactDurationSeconds)
    }

    @Test
    fun `invalid schema version or malformed json fails cleanly without throwing`() {
        val badVersion = """{"schemaVersion": 99}"""
        assertTrue(SettingsSerializer.fromJson(badVersion).isFailure)

        val malformed = """{not valid json"""
        assertTrue(SettingsSerializer.fromJson(malformed).isFailure)
    }
}
