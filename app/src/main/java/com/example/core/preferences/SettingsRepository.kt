package com.example.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

private val Context.fluidIslandDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "fluid_island_preferences"
)

class SettingsRepository(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val settingsJsonKey = stringPreferencesKey("settings_json_v1")

    private val _settings = MutableStateFlow(IslandSettings())
    val settings: StateFlow<IslandSettings> = _settings.asStateFlow()

    init {
        scope.launch {
            context.fluidIslandDataStore.data
                .map { prefs ->
                    val raw = prefs[settingsJsonKey]
                    if (raw.isNullOrBlank()) {
                        IslandSettings()
                    } else {
                        SettingsSerializer.fromJson(raw).getOrElse { IslandSettings() }
                    }
                }
                .collect { loaded ->
                    _settings.value = loaded
                }
        }
    }

    suspend fun update(transform: (IslandSettings) -> IslandSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        persist(updated)
    }

    fun updateAsync(transform: (IslandSettings) -> IslandSettings) {
        scope.launch { update(transform) }
    }

    suspend fun importJson(rawJson: String): Result<IslandSettings> {
        val parsed = SettingsSerializer.fromJson(rawJson)
        parsed.onSuccess { valid ->
            _settings.value = valid
            persist(valid)
        }
        return parsed
    }

    fun exportJson(): String = SettingsSerializer.toJson(_settings.value)

    suspend fun applyProfile(preset: ProfilePreset) {
        update { current ->
            when (preset) {
                ProfilePreset.DEFAULT -> current.copy(activeProfile = preset)
                ProfilePreset.GAMING -> current.copy(
                    activeProfile = preset,
                    visibility = current.visibility.copy(showInFullscreen = false, showInGames = false)
                )
                ProfilePreset.WORK -> current.copy(
                    activeProfile = preset,
                    notifications = current.notifications.copy(ignoreSilentNotifications = true)
                )
                ProfilePreset.DRIVING -> current.copy(
                    activeProfile = preset,
                    notifications = current.notifications.copy(showMessagePreview = false)
                )
                ProfilePreset.SLEEP -> current.copy(
                    activeProfile = preset,
                    notifications = current.notifications.copy(enabled = false)
                )
                ProfilePreset.PRIVACY -> current.copy(
                    activeProfile = preset,
                    privacy = current.privacy.copy(showOnLockScreen = false, redactSensitiveContent = true)
                )
                ProfilePreset.BATTERY_SAVING -> current.copy(
                    activeProfile = preset,
                    animation = current.animation.copy(
                        preset = AnimationPreset.MINIMAL,
                        stiffness = AnimationPreset.MINIMAL.stiffness,
                        dampingRatio = AnimationPreset.MINIMAL.dampingRatio
                    ),
                    visibility = current.visibility.copy(reduceInBatterySaver = true)
                )
                ProfilePreset.MINIMAL -> current.copy(
                    activeProfile = preset,
                    appearance = current.appearance.copy(idleWidthDp = 175f, idleHeightDp = 30f, idleCornerRadiusDp = 15f)
                )
            }
        }
    }

    suspend fun resetAppearance() = update { it.copy(appearance = AppearanceSettings()) }
    suspend fun resetPosition() = update { it.copy(position = PositionSettings()) }
    suspend fun resetIndicators() = update { it.copy(indicators = IndicatorSettings()) }
    suspend fun resetNotifications() = update { it.copy(notifications = NotificationSettings()) }
    suspend fun resetAnimations() = update { it.copy(animation = AnimationSettings()) }
    suspend fun resetGestures() = update { it.copy(gestures = GestureSettings()) }
    suspend fun resetVisibility() = update { it.copy(visibility = VisibilitySettings()) }
    suspend fun resetPrivacy() = update { it.copy(privacy = PrivacySettings()) }
    suspend fun factoryReset() = update { IslandSettings(onboardingCompleted = it.onboardingCompleted) }

    private suspend fun persist(settings: IslandSettings) {
        val serialized = SettingsSerializer.toJson(settings)
        context.fluidIslandDataStore.edit { prefs ->
            prefs[settingsJsonKey] = serialized
        }
    }
}
