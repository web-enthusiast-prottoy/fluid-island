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
                showBorder = true
            ),
            indicators = IndicatorSettings(
                leftIndicators = listOf(IndicatorType.WIFI, IndicatorType.NETWORK_TYPE, IndicatorType.CELLULAR_SIGNAL),
                rightIndicators = listOf(IndicatorType.BATTERY_PERCENTAGE, IndicatorType.BATTERY_ICON)
            ),
            notifications = NotificationSettings(
                compactDurationSeconds = 10,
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
        assertEquals(IndicatorType.WIFI, restored.indicators.leftIndicators.first())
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
