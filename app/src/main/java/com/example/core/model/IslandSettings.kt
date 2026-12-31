package com.example.core.model

enum class AppThemeMode { SYSTEM, LIGHT, DARK }

enum class FontWeightOption { REGULAR, MEDIUM, SEMIBOLD, BOLD }

enum class IconShapeOption { ORIGINAL, CIRCLE, ROUNDED, MONOCHROME }

enum class ContentAlignmentOption { LEFT, CENTER, RIGHT }

enum class TextOverflowOption { ELLIPSIS, CLIP, MARQUEE }

enum class CompatibilityMode { SEAMLESS, COEXISTENCE, FALLBACK }

enum class IndicatorType(val id: String, val label: String) {
    CELLULAR_SIGNAL("cellular_signal", "Cellular signal"),
    WIFI("wifi", "Wi-Fi"),
    NETWORK_TYPE("network_type", "Mobile network (4G/5G)"),
    SECONDARY_SIM("secondary_sim", "Secondary SIM signal"),
    BLUETOOTH("bluetooth", "Bluetooth"),
    VPN("vpn", "VPN"),
    AIRPLANE_MODE("airplane_mode", "Airplane mode"),
    NETWORK_SPEED("network_speed", "Network speed"),
    BATTERY_PERCENTAGE("battery_percentage", "Battery percentage"),
    BATTERY_ICON("battery_icon", "Battery icon"),
    CHARGING_STATUS("charging_status", "Charging indicator"),
    BATTERY_TEMP("battery_temp", "Battery temperature"),
    BATTERY_SAVER("battery_saver", "Battery saver"),
    REMAINING_CHARGE_TIME("remaining_charge_time", "Remaining charge time"),
    LOW_BATTERY_ALERT("low_battery_alert", "Low battery indicator"),
    CLOCK("clock", "Clock (time)");

    companion object {
        fun fromId(id: String): IndicatorType? = entries.firstOrNull { it.id == id }
    }
}

enum class BatteryIconStyle { FILLED, OUTLINE, PILL }

enum class CellularStyle { BARS, DOT }

enum class NotificationArrivalState { COMPACT, EXPANDED }

enum class SenderDisplayMode { FULL_NAME, FIRST_NAME, HIDDEN }

enum class GroupBehavior { LATEST, COUNT, QUEUE }

enum class RepeatedUpdateBehavior { MERGE, REPLACE }

enum class QueueBehavior { QUEUE, REPLACE, CYCLE }

enum class AnimationPreset(
    val displayName: String,
    val stiffness: Float,
    val dampingRatio: Float,
    val speedScale: Float,
    val contentFadeMs: Int,
    val contentEntryDelayMs: Int,
    val initialScale: Float
) {
    IOS_INSPIRED("iOS-inspired", 450f, 0.82f, 1.0f, 150, 95, 0.94f),
    SMOOTH("Smooth", 320f, 0.92f, 1.15f, 180, 110, 0.95f),
    SNAPPY("Snappy", 680f, 0.86f, 0.8f, 110, 65, 0.96f),
    ELASTIC("Elastic", 380f, 0.65f, 1.05f, 150, 90, 0.90f),
    MINIMAL("Minimal", 900f, 1.0f, 0.6f, 90, 30, 0.98f),
    CUSTOM("Custom", 450f, 0.82f, 1.0f, 150, 95, 0.94f)
}

enum class RefreshRatePreference { AUTO, HZ_60, HZ_120 }

enum class GestureAction(val label: String) {
    NONE("Disabled"),
    EXPAND("Expand island"),
    COLLAPSE("Collapse to compact"),
    DISMISS("Dismiss to idle"),
    TEMPORARILY_HIDE("Temporarily hide"),
    OPEN_APP("Open app"),
    QUICK_ACTIONS("Quick actions"),
    PREVIOUS_NOTIFICATION("Previous notification"),
    NEXT_NOTIFICATION("Next notification"),
    SHOW_SYSTEM_INFO("Show system info"),
    OPEN_SETTINGS("Open Fluid Island settings"),
    TOGGLE_FLASHLIGHT("Toggle flashlight"),
    SHOW_NOTIFICATION_LIST("Show pending queue")
}

enum class ProfilePreset(val id: String, val displayName: String, val summary: String) {
    DEFAULT("default", "Default", "Balanced notifications, indicators, and motion"),
    GAMING("gaming", "Gaming", "Hidden in fullscreen games to avoid distraction"),
    WORK("work", "Work", "Prioritize messaging and work communications"),
    DRIVING("driving", "Driving", "Hide private previews; prioritize navigation and calls"),
    SLEEP("sleep", "Sleep", "Suppress ordinary previews; minimal battery drain"),
    PRIVACY("privacy", "Privacy", "Hide sender names and previews; icons only"),
    BATTERY_SAVING("battery_saving", "Battery saving", "Reduced effects and minimal background updates"),
    MINIMAL("minimal", "Minimal", "Compact geometry with essential indicators only")
}

data class AppearanceSettings(
    val backgroundColorHex: String = "#000000",
    val opacity: Float = 1.0f,
    val idleWidthDp: Float = 210f,
    val idleHeightDp: Float = 34f,
    val compactWidthPercent: Float = 88f,
    val compactHeightDp: Float = 34f,
    val expandedWidthPercent: Float = 94f,
    val expandedMaxHeightDp: Float = 320f,
    val idleCornerRadiusDp: Float = 17f,
    val compactCornerRadiusDp: Float = 17f,
    val expandedCornerRadiusDp: Float = 28f,
    val horizontalPaddingDp: Float = 12f,
    val verticalPaddingDp: Float = 6f,
    val internalSpacingDp: Float = 6f,
    val cameraClearanceDp: Float = 8f,
    val senderColorHex: String = "#FFFFFF",
    val messageColorHex: String = "#D4D7DD",
    val metaColorHex: String = "#8E94A0",
    val senderFontSizeSp: Float = 12f,
    val senderFontWeight: FontWeightOption = FontWeightOption.SEMIBOLD,
    val messageFontSizeSp: Float = 11.5f,
    val expandedSenderFontSizeSp: Float = 14f,
    val expandedMessageFontSizeSp: Float = 13f,
    val compactIconSizeDp: Float = 22f,
    val expandedIconSizeDp: Float = 38f,
    val iconShape: IconShapeOption = IconShapeOption.ORIGINAL,
    val senderAlignment: ContentAlignmentOption = ContentAlignmentOption.LEFT,
    val messageAlignment: ContentAlignmentOption = ContentAlignmentOption.RIGHT,
    val textOverflow: TextOverflowOption = TextOverflowOption.ELLIPSIS,
    val compactMaxChars: Int = 24,
    val expandedMaxChars: Int = 500,
    val useAppAccentColor: Boolean = false,
    val showBorder: Boolean = false,
    val borderColorHex: String = "#2A2E37",
    val borderWidthDp: Float = 1f,
    val showShadow: Boolean = false,
    val glassPresetEnabled: Boolean = false,
    val adaptiveContentWidth: Boolean = true
)

data class PositionSettings(
    val autoDetectCamera: Boolean = true,
    val detectedCutoutCenterXPx: Float = -1f,
    val detectedCutoutTopPx: Float = -1f,
    val detectedCutoutWidthPx: Float = 0f,
    val detectedCutoutHeightPx: Float = 0f,
    val horizontalOffsetDp: Float = 0f,
    val verticalOffsetDp: Float = 0f,
    val cameraExclusionWidthDp: Float = 34f,
    val cameraExclusionPaddingDp: Float = 6f,
    val leftZoneMaxWidthDp: Float = 0f,
    val rightZoneMaxWidthDp: Float = 0f,
    val safeMarginDp: Float = 8f,
    val hideInLandscape: Boolean = true,
    val hideInFullscreen: Boolean = true,
    val compatibilityMode: CompatibilityMode = CompatibilityMode.SEAMLESS,
    val coverStatusBarDuringAlerts: Boolean = true,
    val coverStatusBarInIdle: Boolean = true,
    val landscapeHorizontalOffsetDp: Float = 0f,
    val landscapeVerticalOffsetDp: Float = 0f
)

data class IndicatorSettings(
    val leftIndicators: List<IndicatorType> = listOf(
        IndicatorType.CLOCK
    ),
    val rightIndicators: List<IndicatorType> = listOf(
        IndicatorType.CELLULAR_SIGNAL,
        IndicatorType.NETWORK_TYPE,
        IndicatorType.WIFI,
        IndicatorType.BATTERY_PERCENTAGE,
        IndicatorType.BATTERY_ICON,
        IndicatorType.CHARGING_STATUS
    ),
    val enabledIndicators: Set<IndicatorType> = setOf(
        IndicatorType.CLOCK,
        IndicatorType.CELLULAR_SIGNAL,
        IndicatorType.NETWORK_TYPE,
        IndicatorType.WIFI,
        IndicatorType.BATTERY_PERCENTAGE,
        IndicatorType.BATTERY_ICON,
        IndicatorType.CHARGING_STATUS
    ),
    val showBatteryPercentage: Boolean = true,
    val batteryIconStyle: BatteryIconStyle = BatteryIconStyle.FILLED,
    val showChargingIcon: Boolean = true,
    val chargingGreenFill: Boolean = true,
    val lowBatteryThreshold: Int = 20,
    val criticalBatteryThreshold: Int = 5,
    val lowBatteryColorHex: String = "#F59E0B",
    val criticalBatteryColorHex: String = "#EF4444",
    val normalBatteryColorHex: String = "#E5E7EB",
    val cellularStyle: CellularStyle = CellularStyle.BARS,
    val showOnlyWhenActive: Boolean = true,
    val wifiCoexistenceShowCellular: Boolean = true,
    val showIdleIndicatorsInCompact: Boolean = false,
    val networkSpeedIntervalMs: Long = 2000L
)

data class PerAppOverride(
    val packageName: String,
    val enabled: Boolean? = null,
    val compactDurationSeconds: Int? = null,
    val priorityBoost: Int = 0,
    val iconShape: IconShapeOption? = null,
    val showSender: Boolean? = null,
    val showMessagePreview: Boolean? = null,
    val previewMaxChars: Int? = null,
    val autoExpand: Boolean? = null,
    val hideOnLockScreen: Boolean? = null,
    val isSensitiveApp: Boolean = false,
    val accentColorHex: String? = null,
    val mutedChannels: Set<String> = emptySet()
)

data class NotificationSettings(
    val enabled: Boolean = true,
    val enableAllApps: Boolean = true,
    val selectedPackages: Set<String> = emptySet(),
    val excludedPackages: Set<String> = emptySet(),
    val defaultArrivalState: NotificationArrivalState = NotificationArrivalState.COMPACT,
    val compactDurationSeconds: Int = 8,
    val expandedDurationSeconds: Int = 0,
    val persistentMode: Boolean = false,
    val senderDisplayMode: SenderDisplayMode = SenderDisplayMode.FULL_NAME,
    val showAppIcon: Boolean = true,
    val showAppNameInCompact: Boolean = false,
    val showMessagePreview: Boolean = true,
    val previewMaxChars: Int = 24,
    val groupBehavior: GroupBehavior = GroupBehavior.LATEST,
    val repeatedUpdateBehavior: RepeatedUpdateBehavior = RepeatedUpdateBehavior.MERGE,
    val queueBehavior: QueueBehavior = QueueBehavior.QUEUE,
    val ignoreSilentNotifications: Boolean = true,
    val ongoingAsLiveActivity: Boolean = true,
    val autoExpand: Boolean = false,
    val hapticsOnArrival: Boolean = false,
    val dismissSystemNotification: Boolean = false,
    val autoClearNativeNotificationOnShow: Boolean = false,
    val respectDoNotDisturb: Boolean = true,
    val queueLimit: Int = 30,
    val perAppOverrides: Map<String, PerAppOverride> = emptyMap()
)

data class EffectiveAppRule(
    val enabled: Boolean,
    val compactDurationSeconds: Int,
    val priorityBoost: Int,
    val iconShape: IconShapeOption,
    val showSender: Boolean,
    val showMessagePreview: Boolean,
    val previewMaxChars: Int,
    val autoExpand: Boolean,
    val hideOnLockScreen: Boolean,
    val isSensitiveApp: Boolean,
    val accentColorHex: String?,
    val mutedChannels: Set<String>
)

data class AnimationSettings(
    val preset: AnimationPreset = AnimationPreset.IOS_INSPIRED,
    val stiffness: Float = 450f,
    val dampingRatio: Float = 0.82f,
    val speedScale: Float = 1.0f,
    val contentFadeDurationMs: Int = 150,
    val contentEntryDelayMs: Int = 95,
    val contentInitialScale: Float = 0.94f,
    val gestureResistance: Float = 0.45f,
    val dismissVelocityThresholdDpPerSec: Float = 450f,
    val swipeUpThresholdDp: Float = 24f,
    val hapticsEnabled: Boolean = true,
    val respectReducedMotion: Boolean = true,
    val refreshRatePreference: RefreshRatePreference = RefreshRatePreference.AUTO
)

data class GestureSettings(
    val compactTap: GestureAction = GestureAction.EXPAND,
    val compactDoubleTap: GestureAction = GestureAction.NONE,
    val compactLongPress: GestureAction = GestureAction.QUICK_ACTIONS,
    val expandedTap: GestureAction = GestureAction.NONE,
    val expandedDoubleTap: GestureAction = GestureAction.NONE,
    val expandedLongPress: GestureAction = GestureAction.QUICK_ACTIONS,
    val idleTap: GestureAction = GestureAction.NONE,
    val idleDoubleTap: GestureAction = GestureAction.NONE,
    val idleLongPress: GestureAction = GestureAction.OPEN_SETTINGS,
    val activityTap: GestureAction = GestureAction.EXPAND,
    val activityLongPress: GestureAction = GestureAction.QUICK_ACTIONS,
    val swipeUp: GestureAction = GestureAction.DISMISS,
    val swipeDown: GestureAction = GestureAction.EXPAND,
    val swipeLeft: GestureAction = GestureAction.PREVIOUS_NOTIFICATION,
    val swipeRight: GestureAction = GestureAction.NEXT_NOTIFICATION
)

data class VisibilitySettings(
    val showOnHomeScreen: Boolean = true,
    val showInNormalApps: Boolean = true,
    val showInFullscreen: Boolean = false,
    val showInGames: Boolean = false,
    val showInLandscape: Boolean = false,
    val showOnLockScreen: Boolean = false,
    val hideSensitiveOnLockScreen: Boolean = true,
    val showDuringScreenRecording: Boolean = true,
    val reduceInBatterySaver: Boolean = true,
    val respectDoNotDisturb: Boolean = true
)

data class PrivacySettings(
    val showOnLockScreen: Boolean = false,
    val storeNotificationHistory: Boolean = false,
    val redactSensitiveContent: Boolean = true,
    val filterBankingApps: Boolean = true,
    val allowAnalytics: Boolean = false
)

data class LiveActivitySettings(
    val enabled: Boolean = true,
    val enableCharging: Boolean = true,
    val enableMusic: Boolean = true,
    val enableFlashlight: Boolean = true,
    val enableTimer: Boolean = true,
    val enableBluetooth: Boolean = true,
    val enableCalls: Boolean = true,
    val enableNavigation: Boolean = true,
    val enableDownloads: Boolean = true,
    val enableScreenRecording: Boolean = true,
    val enableThirdPartyProgress: Boolean = true,
    val enableSecondaryBubble: Boolean = true,
    val showDecorativePlaybackVisualizer: Boolean = true
)

data class ProfileConfig(
    val preset: ProfilePreset = ProfilePreset.DEFAULT,
    val autoActivateOnCharging: Boolean = false,
    val autoActivateOnBatterySaver: Boolean = false,
    val autoActivateOnDnd: Boolean = false,
    val autoActivateTimeWindowEnabled: Boolean = false,
    val startHour: Int = 22,
    val endHour: Int = 7
)

data class IslandSettings(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val enabled: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val quickPausedUntilMs: Long = 0L,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val useAccessibilityBackend: Boolean = false,
    val activeProfile: ProfilePreset = ProfilePreset.DEFAULT,
    val profileConfig: ProfileConfig = ProfileConfig(),
    val appearance: AppearanceSettings = AppearanceSettings(),
    val position: PositionSettings = PositionSettings(),
    val indicators: IndicatorSettings = IndicatorSettings(),
    val notifications: NotificationSettings = NotificationSettings(),
    val animation: AnimationSettings = AnimationSettings(),
    val gestures: GestureSettings = GestureSettings(),
    val visibility: VisibilitySettings = VisibilitySettings(),
    val privacy: PrivacySettings = PrivacySettings(),
    val liveActivities: LiveActivitySettings = LiveActivitySettings()
) {
    fun resolveAppRule(packageName: String, isScreenLocked: Boolean): EffectiveAppRule {
        val override = notifications.perAppOverrides[packageName]
        val baseEnabled = when {
            !notifications.enabled -> false
            packageName in notifications.excludedPackages -> false
            !notifications.enableAllApps && packageName !in notifications.selectedPackages -> false
            else -> true
        }
        val effectiveEnabled = override?.enabled ?: baseEnabled
        val hideOnLock = override?.hideOnLockScreen ?: (!privacy.showOnLockScreen || !visibility.showOnLockScreen)
        val privacyProfileActive = activeProfile == ProfilePreset.PRIVACY
        val rawShowSender = override?.showSender ?: (notifications.senderDisplayMode != SenderDisplayMode.HIDDEN)
        val rawShowMessage = override?.showMessagePreview ?: notifications.showMessagePreview
        val isSensitive = override?.isSensitiveApp == true

        val allowContent = when {
            privacyProfileActive -> false
            isScreenLocked && (hideOnLock || visibility.hideSensitiveOnLockScreen) -> false
            isSensitive && privacy.redactSensitiveContent -> false
            else -> true
        }

        return EffectiveAppRule(
            enabled = effectiveEnabled,
            compactDurationSeconds = (override?.compactDurationSeconds ?: notifications.compactDurationSeconds).coerceIn(2, 60),
            priorityBoost = override?.priorityBoost ?: 0,
            iconShape = override?.iconShape ?: appearance.iconShape,
            showSender = rawShowSender && allowContent,
            showMessagePreview = rawShowMessage && allowContent,
            previewMaxChars = (override?.previewMaxChars ?: notifications.previewMaxChars).coerceIn(8, 80),
            autoExpand = override?.autoExpand ?: notifications.autoExpand,
            hideOnLockScreen = hideOnLock,
            isSensitiveApp = isSensitive,
            accentColorHex = override?.accentColorHex,
            mutedChannels = override?.mutedChannels ?: emptySet()
        )
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
    }
}
