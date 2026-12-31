package com.example.core.preferences

import com.example.core.model.*
import org.json.JSONArray
import org.json.JSONObject

object SettingsSerializer {

    private val hexRegex = Regex("^#[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$")
    private const val MAX_IMPORT_BYTES = 512 * 1024

    fun toJson(settings: IslandSettings): String {
        val root = JSONObject()
        root.put("schemaVersion", IslandSettings.CURRENT_SCHEMA_VERSION)
        root.put("enabled", settings.enabled)
        root.put("onboardingCompleted", settings.onboardingCompleted)
        root.put("themeMode", settings.themeMode.name)
        root.put("useAccessibilityBackend", settings.useAccessibilityBackend)
        root.put("activeProfile", settings.activeProfile.id)

        root.put("profileConfig", JSONObject().apply {
            put("preset", settings.profileConfig.preset.id)
            put("autoActivateOnCharging", settings.profileConfig.autoActivateOnCharging)
            put("autoActivateOnBatterySaver", settings.profileConfig.autoActivateOnBatterySaver)
            put("autoActivateOnDnd", settings.profileConfig.autoActivateOnDnd)
            put("autoActivateTimeWindowEnabled", settings.profileConfig.autoActivateTimeWindowEnabled)
            put("startHour", settings.profileConfig.startHour)
            put("endHour", settings.profileConfig.endHour)
        })

        root.put("appearance", JSONObject().apply {
            val a = settings.appearance
            put("backgroundColorHex", a.backgroundColorHex)
            put("opacity", a.opacity.toDouble())
            put("idleWidthDp", a.idleWidthDp.toDouble())
            put("idleHeightDp", a.idleHeightDp.toDouble())
            put("compactWidthPercent", a.compactWidthPercent.toDouble())
            put("compactHeightDp", a.compactHeightDp.toDouble())
            put("expandedWidthPercent", a.expandedWidthPercent.toDouble())
            put("expandedMaxHeightDp", a.expandedMaxHeightDp.toDouble())
            put("idleCornerRadiusDp", a.idleCornerRadiusDp.toDouble())
            put("compactCornerRadiusDp", a.compactCornerRadiusDp.toDouble())
            put("expandedCornerRadiusDp", a.expandedCornerRadiusDp.toDouble())
            put("horizontalPaddingDp", a.horizontalPaddingDp.toDouble())
            put("verticalPaddingDp", a.verticalPaddingDp.toDouble())
            put("internalSpacingDp", a.internalSpacingDp.toDouble())
            put("cameraClearanceDp", a.cameraClearanceDp.toDouble())
            put("senderColorHex", a.senderColorHex)
            put("messageColorHex", a.messageColorHex)
            put("metaColorHex", a.metaColorHex)
            put("senderFontSizeSp", a.senderFontSizeSp.toDouble())
            put("senderFontWeight", a.senderFontWeight.name)
            put("messageFontSizeSp", a.messageFontSizeSp.toDouble())
            put("expandedSenderFontSizeSp", a.expandedSenderFontSizeSp.toDouble())
            put("expandedMessageFontSizeSp", a.expandedMessageFontSizeSp.toDouble())
            put("compactIconSizeDp", a.compactIconSizeDp.toDouble())
            put("expandedIconSizeDp", a.expandedIconSizeDp.toDouble())
            put("iconShape", a.iconShape.name)
            put("senderAlignment", a.senderAlignment.name)
            put("messageAlignment", a.messageAlignment.name)
            put("textOverflow", a.textOverflow.name)
            put("compactMaxChars", a.compactMaxChars)
            put("expandedMaxChars", a.expandedMaxChars)
            put("useAppAccentColor", a.useAppAccentColor)
            put("showBorder", a.showBorder)
            put("borderColorHex", a.borderColorHex)
            put("borderWidthDp", a.borderWidthDp.toDouble())
            put("showShadow", a.showShadow)
            put("glassPresetEnabled", a.glassPresetEnabled)
            put("adaptiveContentWidth", a.adaptiveContentWidth)
        })

        root.put("position", JSONObject().apply {
            val p = settings.position
            put("autoDetectCamera", p.autoDetectCamera)
            put("horizontalOffsetDp", p.horizontalOffsetDp.toDouble())
            put("verticalOffsetDp", p.verticalOffsetDp.toDouble())
            put("cameraExclusionWidthDp", p.cameraExclusionWidthDp.toDouble())
            put("cameraExclusionPaddingDp", p.cameraExclusionPaddingDp.toDouble())
            put("leftZoneMaxWidthDp", p.leftZoneMaxWidthDp.toDouble())
            put("rightZoneMaxWidthDp", p.rightZoneMaxWidthDp.toDouble())
            put("safeMarginDp", p.safeMarginDp.toDouble())
            put("hideInLandscape", p.hideInLandscape)
            put("hideInFullscreen", p.hideInFullscreen)
            put("compatibilityMode", p.compatibilityMode.name)
            put("coverStatusBarDuringAlerts", p.coverStatusBarDuringAlerts)
            put("coverStatusBarInIdle", p.coverStatusBarInIdle)
            put("landscapeHorizontalOffsetDp", p.landscapeHorizontalOffsetDp.toDouble())
            put("landscapeVerticalOffsetDp", p.landscapeVerticalOffsetDp.toDouble())
        })

        root.put("idleIndicators", JSONObject().apply {
            val i = settings.indicators
            put("left", JSONArray(i.leftIndicators.map { it.id }))
            put("right", JSONArray(i.rightIndicators.map { it.id }))
            put("enabled", JSONArray(i.enabledIndicators.map { it.id }))
            put("showBatteryPercentage", i.showBatteryPercentage)
            put("batteryIconStyle", i.batteryIconStyle.name)
            put("showChargingIcon", i.showChargingIcon)
            put("chargingGreenFill", i.chargingGreenFill)
            put("lowBatteryThreshold", i.lowBatteryThreshold)
            put("criticalBatteryThreshold", i.criticalBatteryThreshold)
            put("lowBatteryColorHex", i.lowBatteryColorHex)
            put("criticalBatteryColorHex", i.criticalBatteryColorHex)
            put("normalBatteryColorHex", i.normalBatteryColorHex)
            put("cellularStyle", i.cellularStyle.name)
            put("showOnlyWhenActive", i.showOnlyWhenActive)
            put("wifiCoexistenceShowCellular", i.wifiCoexistenceShowCellular)
            put("showIdleIndicatorsInCompact", i.showIdleIndicatorsInCompact)
            put("networkSpeedIntervalMs", i.networkSpeedIntervalMs)
        })

        root.put("notifications", JSONObject().apply {
            val n = settings.notifications
            put("enabled", n.enabled)
            put("enableAllApps", n.enableAllApps)
            put("selectedPackages", JSONArray(n.selectedPackages.toList()))
            put("excludedPackages", JSONArray(n.excludedPackages.toList()))
            put("defaultArrivalState", n.defaultArrivalState.name)
            put("compactDurationSeconds", n.compactDurationSeconds)
            put("expandedDurationSeconds", n.expandedDurationSeconds)
            put("persistentMode", n.persistentMode)
            put("senderDisplayMode", n.senderDisplayMode.name)
            put("showAppIcon", n.showAppIcon)
            put("showAppNameInCompact", n.showAppNameInCompact)
            put("showMessagePreview", n.showMessagePreview)
            put("previewMaxChars", n.previewMaxChars)
            put("groupBehavior", n.groupBehavior.name)
            put("repeatedUpdateBehavior", n.repeatedUpdateBehavior.name)
            put("queueBehavior", n.queueBehavior.name)
            put("ignoreSilentNotifications", n.ignoreSilentNotifications)
            put("ongoingAsLiveActivity", n.ongoingAsLiveActivity)
            put("autoExpand", n.autoExpand)
            put("hapticsOnArrival", n.hapticsOnArrival)
            put("dismissSystemNotification", n.dismissSystemNotification)
            put("autoClearNativeNotificationOnShow", n.autoClearNativeNotificationOnShow)
            put("respectDoNotDisturb", n.respectDoNotDisturb)
            put("queueLimit", n.queueLimit)
            val overridesJson = JSONObject()
            n.perAppOverrides.forEach { (pkg, ov) ->
                overridesJson.put(pkg, JSONObject().apply {
                    ov.enabled?.let { put("enabled", it) }
                    ov.compactDurationSeconds?.let { put("compactDurationSeconds", it) }
                    put("priorityBoost", ov.priorityBoost)
                    ov.iconShape?.let { put("iconShape", it.name) }
                    ov.showSender?.let { put("showSender", it) }
                    ov.showMessagePreview?.let { put("showMessagePreview", it) }
                    ov.previewMaxChars?.let { put("previewMaxChars", it) }
                    ov.autoExpand?.let { put("autoExpand", it) }
                    ov.hideOnLockScreen?.let { put("hideOnLockScreen", it) }
                    put("isSensitiveApp", ov.isSensitiveApp)
                    ov.accentColorHex?.let { put("accentColorHex", it) }
                    put("mutedChannels", JSONArray(ov.mutedChannels.toList()))
                })
            }
            put("perAppOverrides", overridesJson)
        })

        root.put("animation", JSONObject().apply {
            val an = settings.animation
            put("preset", an.preset.name)
            put("stiffness", an.stiffness.toDouble())
            put("dampingRatio", an.dampingRatio.toDouble())
            put("speedScale", an.speedScale.toDouble())
            put("contentFadeDurationMs", an.contentFadeDurationMs)
            put("contentEntryDelayMs", an.contentEntryDelayMs)
            put("contentInitialScale", an.contentInitialScale.toDouble())
            put("gestureResistance", an.gestureResistance.toDouble())
            put("dismissVelocityThresholdDpPerSec", an.dismissVelocityThresholdDpPerSec.toDouble())
            put("swipeUpThresholdDp", an.swipeUpThresholdDp.toDouble())
            put("hapticsEnabled", an.hapticsEnabled)
            put("respectReducedMotion", an.respectReducedMotion)
            put("refreshRatePreference", an.refreshRatePreference.name)
        })

        root.put("gestures", JSONObject().apply {
            val g = settings.gestures
            put("compactTap", g.compactTap.name)
            put("compactDoubleTap", g.compactDoubleTap.name)
            put("compactLongPress", g.compactLongPress.name)
            put("expandedTap", g.expandedTap.name)
            put("expandedDoubleTap", g.expandedDoubleTap.name)
            put("expandedLongPress", g.expandedLongPress.name)
            put("idleTap", g.idleTap.name)
            put("idleDoubleTap", g.idleDoubleTap.name)
            put("idleLongPress", g.idleLongPress.name)
            put("activityTap", g.activityTap.name)
            put("activityLongPress", g.activityLongPress.name)
            put("swipeUp", g.swipeUp.name)
            put("swipeDown", g.swipeDown.name)
            put("swipeLeft", g.swipeLeft.name)
            put("swipeRight", g.swipeRight.name)
        })

        root.put("visibility", JSONObject().apply {
            val v = settings.visibility
            put("showOnHomeScreen", v.showOnHomeScreen)
            put("showInNormalApps", v.showInNormalApps)
            put("showInFullscreen", v.showInFullscreen)
            put("showInGames", v.showInGames)
            put("showInLandscape", v.showInLandscape)
            put("showOnLockScreen", v.showOnLockScreen)
            put("hideSensitiveOnLockScreen", v.hideSensitiveOnLockScreen)
            put("showDuringScreenRecording", v.showDuringScreenRecording)
            put("reduceInBatterySaver", v.reduceInBatterySaver)
            put("respectDoNotDisturb", v.respectDoNotDisturb)
        })

        root.put("privacy", JSONObject().apply {
            val pr = settings.privacy
            put("showOnLockScreen", pr.showOnLockScreen)
            put("storeNotificationHistory", pr.storeNotificationHistory)
            put("redactSensitiveContent", pr.redactSensitiveContent)
            put("filterBankingApps", pr.filterBankingApps)
            put("allowAnalytics", false) // enforced off
        })

        root.put("liveActivities", JSONObject().apply {
            val l = settings.liveActivities
            put("enabled", l.enabled)
            put("enableCharging", l.enableCharging)
            put("enableMusic", l.enableMusic)
            put("enableFlashlight", l.enableFlashlight)
            put("enableTimer", l.enableTimer)
            put("enableBluetooth", l.enableBluetooth)
            put("enableCalls", l.enableCalls)
            put("enableNavigation", l.enableNavigation)
            put("enableDownloads", l.enableDownloads)
            put("enableScreenRecording", l.enableScreenRecording)
            put("enableThirdPartyProgress", l.enableThirdPartyProgress)
            put("enableSecondaryBubble", l.enableSecondaryBubble)
            put("showDecorativePlaybackVisualizer", l.showDecorativePlaybackVisualizer)
        })

        return root.toString(2)
    }

    fun fromJson(rawJson: String): Result<IslandSettings> {
        if (rawJson.length > MAX_IMPORT_BYTES) {
            return Result.failure(IllegalArgumentException("Configuration file exceeds 512 KB limit"))
        }
        return runCatching {
            val root = JSONObject(rawJson)
            val version = root.optInt("schemaVersion", -1)
            if (version < 1 || version > IslandSettings.CURRENT_SCHEMA_VERSION) {
                throw IllegalArgumentException("Unsupported schemaVersion: $version")
            }
            val defaults = IslandSettings()

            val appearanceObj = root.optJSONObject("appearance")
            val appearance = if (appearanceObj != null) {
                val idleH = appearanceObj.optDouble("idleHeightDp", defaults.appearance.idleHeightDp.toDouble()).toFloat().coerceIn(24f, 60f)
                val compactH = appearanceObj.optDouble("compactHeightDp", defaults.appearance.compactHeightDp.toDouble()).toFloat().coerceIn(24f, 64f)
                AppearanceSettings(
                    backgroundColorHex = validHex(appearanceObj.optString("backgroundColorHex"), defaults.appearance.backgroundColorHex),
                    opacity = appearanceObj.optDouble("opacity", defaults.appearance.opacity.toDouble()).toFloat().coerceIn(0.1f, 1.0f),
                    idleWidthDp = appearanceObj.optDouble("idleWidthDp", defaults.appearance.idleWidthDp.toDouble()).toFloat().coerceIn(130f, 480f),
                    idleHeightDp = idleH,
                    compactWidthPercent = appearanceObj.optDouble("compactWidthPercent", defaults.appearance.compactWidthPercent.toDouble()).toFloat().coerceIn(55f, 100f),
                    compactHeightDp = compactH,
                    expandedWidthPercent = appearanceObj.optDouble("expandedWidthPercent", defaults.appearance.expandedWidthPercent.toDouble()).toFloat().coerceIn(65f, 100f),
                    expandedMaxHeightDp = appearanceObj.optDouble("expandedMaxHeightDp", defaults.appearance.expandedMaxHeightDp.toDouble()).toFloat().coerceIn(160f, 480f),
                    idleCornerRadiusDp = appearanceObj.optDouble("idleCornerRadiusDp", (idleH / 2f).toDouble()).toFloat().coerceIn(4f, idleH / 2f),
                    compactCornerRadiusDp = appearanceObj.optDouble("compactCornerRadiusDp", (compactH / 2f).toDouble()).toFloat().coerceIn(4f, compactH / 2f),
                    expandedCornerRadiusDp = appearanceObj.optDouble("expandedCornerRadiusDp", defaults.appearance.expandedCornerRadiusDp.toDouble()).toFloat().coerceIn(8f, 40f),
                    horizontalPaddingDp = appearanceObj.optDouble("horizontalPaddingDp", defaults.appearance.horizontalPaddingDp.toDouble()).toFloat().coerceIn(4f, 28f),
                    verticalPaddingDp = appearanceObj.optDouble("verticalPaddingDp", defaults.appearance.verticalPaddingDp.toDouble()).toFloat().coerceIn(2f, 20f),
                    internalSpacingDp = appearanceObj.optDouble("internalSpacingDp", defaults.appearance.internalSpacingDp.toDouble()).toFloat().coerceIn(2f, 16f),
                    cameraClearanceDp = appearanceObj.optDouble("cameraClearanceDp", defaults.appearance.cameraClearanceDp.toDouble()).toFloat().coerceIn(2f, 24f),
                    senderColorHex = validHex(appearanceObj.optString("senderColorHex"), defaults.appearance.senderColorHex),
                    messageColorHex = validHex(appearanceObj.optString("messageColorHex"), defaults.appearance.messageColorHex),
                    metaColorHex = validHex(appearanceObj.optString("metaColorHex"), defaults.appearance.metaColorHex),
                    senderFontSizeSp = appearanceObj.optDouble("senderFontSizeSp", defaults.appearance.senderFontSizeSp.toDouble()).toFloat().coerceIn(9f, 18f),
                    senderFontWeight = enumOrDefault(appearanceObj.optString("senderFontWeight"), defaults.appearance.senderFontWeight),
                    messageFontSizeSp = appearanceObj.optDouble("messageFontSizeSp", defaults.appearance.messageFontSizeSp.toDouble()).toFloat().coerceIn(9f, 16f),
                    expandedSenderFontSizeSp = appearanceObj.optDouble("expandedSenderFontSizeSp", defaults.appearance.expandedSenderFontSizeSp.toDouble()).toFloat().coerceIn(11f, 20f),
                    expandedMessageFontSizeSp = appearanceObj.optDouble("expandedMessageFontSizeSp", defaults.appearance.expandedMessageFontSizeSp.toDouble()).toFloat().coerceIn(10f, 18f),
                    compactIconSizeDp = appearanceObj.optDouble("compactIconSizeDp", defaults.appearance.compactIconSizeDp.toDouble()).toFloat().coerceIn(14f, 32f),
                    expandedIconSizeDp = appearanceObj.optDouble("expandedIconSizeDp", defaults.appearance.expandedIconSizeDp.toDouble()).toFloat().coerceIn(24f, 52f),
                    iconShape = enumOrDefault(appearanceObj.optString("iconShape"), defaults.appearance.iconShape),
                    senderAlignment = enumOrDefault(appearanceObj.optString("senderAlignment"), defaults.appearance.senderAlignment),
                    messageAlignment = enumOrDefault(appearanceObj.optString("messageAlignment"), defaults.appearance.messageAlignment),
                    textOverflow = enumOrDefault(appearanceObj.optString("textOverflow"), defaults.appearance.textOverflow),
                    compactMaxChars = appearanceObj.optInt("compactMaxChars", defaults.appearance.compactMaxChars).coerceIn(8, 80),
                    expandedMaxChars = appearanceObj.optInt("expandedMaxChars", defaults.appearance.expandedMaxChars).coerceIn(80, 2000),
                    useAppAccentColor = appearanceObj.optBoolean("useAppAccentColor", defaults.appearance.useAppAccentColor),
                    showBorder = appearanceObj.optBoolean("showBorder", defaults.appearance.showBorder),
                    borderColorHex = validHex(appearanceObj.optString("borderColorHex"), defaults.appearance.borderColorHex),
                    borderWidthDp = appearanceObj.optDouble("borderWidthDp", defaults.appearance.borderWidthDp.toDouble()).toFloat().coerceIn(0.5f, 4f),
                    showShadow = appearanceObj.optBoolean("showShadow", defaults.appearance.showShadow),
                    glassPresetEnabled = appearanceObj.optBoolean("glassPresetEnabled", defaults.appearance.glassPresetEnabled),
                    adaptiveContentWidth = appearanceObj.optBoolean("adaptiveContentWidth", defaults.appearance.adaptiveContentWidth)
                )
            } else defaults.appearance

            val posObj = root.optJSONObject("position")
            val position = if (posObj != null) {
                PositionSettings(
                    autoDetectCamera = posObj.optBoolean("autoDetectCamera", defaults.position.autoDetectCamera),
                    horizontalOffsetDp = posObj.optDouble("horizontalOffsetDp", 0.0).toFloat().coerceIn(-120f, 120f),
                    verticalOffsetDp = posObj.optDouble("verticalOffsetDp", 0.0).toFloat().coerceIn(-60f, 160f),
                    cameraExclusionWidthDp = posObj.optDouble("cameraExclusionWidthDp", defaults.position.cameraExclusionWidthDp.toDouble()).toFloat().coerceIn(16f, 80f),
                    cameraExclusionPaddingDp = posObj.optDouble("cameraExclusionPaddingDp", defaults.position.cameraExclusionPaddingDp.toDouble()).toFloat().coerceIn(0f, 24f),
                    leftZoneMaxWidthDp = posObj.optDouble("leftZoneMaxWidthDp", 0.0).toFloat().coerceIn(0f, 200f),
                    rightZoneMaxWidthDp = posObj.optDouble("rightZoneMaxWidthDp", 0.0).toFloat().coerceIn(0f, 200f),
                    safeMarginDp = posObj.optDouble("safeMarginDp", defaults.position.safeMarginDp.toDouble()).toFloat().coerceIn(0f, 32f),
                    hideInLandscape = posObj.optBoolean("hideInLandscape", defaults.position.hideInLandscape),
                    hideInFullscreen = posObj.optBoolean("hideInFullscreen", defaults.position.hideInFullscreen),
                    compatibilityMode = enumOrDefault(posObj.optString("compatibilityMode"), defaults.position.compatibilityMode),
                    coverStatusBarDuringAlerts = posObj.optBoolean("coverStatusBarDuringAlerts", defaults.position.coverStatusBarDuringAlerts),
                    coverStatusBarInIdle = posObj.optBoolean("coverStatusBarInIdle", defaults.position.coverStatusBarInIdle),
                    landscapeHorizontalOffsetDp = posObj.optDouble("landscapeHorizontalOffsetDp", 0.0).toFloat().coerceIn(-120f, 120f),
                    landscapeVerticalOffsetDp = posObj.optDouble("landscapeVerticalOffsetDp", 0.0).toFloat().coerceIn(-60f, 120f)
                )
            } else defaults.position

            val indObj = root.optJSONObject("idleIndicators")
            val indicators = if (indObj != null) {
                val left = parseIndicatorList(indObj.optJSONArray("left"), defaults.indicators.leftIndicators)
                val right = parseIndicatorList(indObj.optJSONArray("right"), defaults.indicators.rightIndicators)
                val enabled = parseIndicatorList(indObj.optJSONArray("enabled"), defaults.indicators.enabledIndicators.toList()).toSet()
                IndicatorSettings(
                    leftIndicators = left,
                    rightIndicators = right,
                    enabledIndicators = enabled,
                    showBatteryPercentage = indObj.optBoolean("showBatteryPercentage", defaults.indicators.showBatteryPercentage),
                    batteryIconStyle = enumOrDefault(indObj.optString("batteryIconStyle"), defaults.indicators.batteryIconStyle),
                    showChargingIcon = indObj.optBoolean("showChargingIcon", defaults.indicators.showChargingIcon),
                    chargingGreenFill = indObj.optBoolean("chargingGreenFill", defaults.indicators.chargingGreenFill),
                    lowBatteryThreshold = indObj.optInt("lowBatteryThreshold", defaults.indicators.lowBatteryThreshold).coerceIn(5, 40),
                    criticalBatteryThreshold = indObj.optInt("criticalBatteryThreshold", defaults.indicators.criticalBatteryThreshold).coerceIn(1, 15),
                    lowBatteryColorHex = validHex(indObj.optString("lowBatteryColorHex"), defaults.indicators.lowBatteryColorHex),
                    criticalBatteryColorHex = validHex(indObj.optString("criticalBatteryColorHex"), defaults.indicators.criticalBatteryColorHex),
                    normalBatteryColorHex = validHex(indObj.optString("normalBatteryColorHex"), defaults.indicators.normalBatteryColorHex),
                    cellularStyle = enumOrDefault(indObj.optString("cellularStyle"), defaults.indicators.cellularStyle),
                    showOnlyWhenActive = indObj.optBoolean("showOnlyWhenActive", defaults.indicators.showOnlyWhenActive),
                    wifiCoexistenceShowCellular = indObj.optBoolean("wifiCoexistenceShowCellular", defaults.indicators.wifiCoexistenceShowCellular),
                    showIdleIndicatorsInCompact = indObj.optBoolean("showIdleIndicatorsInCompact", defaults.indicators.showIdleIndicatorsInCompact),
                    networkSpeedIntervalMs = indObj.optLong("networkSpeedIntervalMs", defaults.indicators.networkSpeedIntervalMs).coerceIn(1000L, 10000L)
                )
            } else defaults.indicators

            val notifObj = root.optJSONObject("notifications")
            val notifications = if (notifObj != null) {
                val overrides = mutableMapOf<String, PerAppOverride>()
                val ovRoot = notifObj.optJSONObject("perAppOverrides")
                if (ovRoot != null) {
                    val keys = ovRoot.keys()
                    while (keys.hasNext()) {
                        val pkg = keys.next()
                        val item = ovRoot.optJSONObject(pkg) ?: continue
                        overrides[pkg] = PerAppOverride(
                            packageName = pkg,
                            enabled = if (item.has("enabled")) item.optBoolean("enabled") else null,
                            compactDurationSeconds = if (item.has("compactDurationSeconds")) item.optInt("compactDurationSeconds").coerceIn(2, 60) else null,
                            priorityBoost = item.optInt("priorityBoost", 0).coerceIn(-5, 5),
                            iconShape = if (item.has("iconShape")) enumOrDefault(item.optString("iconShape"), IconShapeOption.ORIGINAL) else null,
                            showSender = if (item.has("showSender")) item.optBoolean("showSender") else null,
                            showMessagePreview = if (item.has("showMessagePreview")) item.optBoolean("showMessagePreview") else null,
                            previewMaxChars = if (item.has("previewMaxChars")) item.optInt("previewMaxChars").coerceIn(8, 80) else null,
                            autoExpand = if (item.has("autoExpand")) item.optBoolean("autoExpand") else null,
                            hideOnLockScreen = if (item.has("hideOnLockScreen")) item.optBoolean("hideOnLockScreen") else null,
                            isSensitiveApp = item.optBoolean("isSensitiveApp", false),
                            accentColorHex = if (item.has("accentColorHex")) validHex(item.optString("accentColorHex"), "#FFFFFF") else null,
                            mutedChannels = parseStringSet(item.optJSONArray("mutedChannels"))
                        )
                    }
                }
                NotificationSettings(
                    enabled = notifObj.optBoolean("enabled", defaults.notifications.enabled),
                    enableAllApps = notifObj.optBoolean("enableAllApps", defaults.notifications.enableAllApps),
                    selectedPackages = parseStringSet(notifObj.optJSONArray("selectedPackages")),
                    excludedPackages = parseStringSet(notifObj.optJSONArray("excludedPackages")),
                    defaultArrivalState = enumOrDefault(notifObj.optString("defaultArrivalState"), defaults.notifications.defaultArrivalState),
                    compactDurationSeconds = notifObj.optInt("compactDurationSeconds", defaults.notifications.compactDurationSeconds).coerceIn(2, 60),
                    expandedDurationSeconds = notifObj.optInt("expandedDurationSeconds", defaults.notifications.expandedDurationSeconds).coerceIn(0, 120),
                    persistentMode = notifObj.optBoolean("persistentMode", defaults.notifications.persistentMode),
                    senderDisplayMode = enumOrDefault(notifObj.optString("senderDisplayMode"), defaults.notifications.senderDisplayMode),
                    showAppIcon = notifObj.optBoolean("showAppIcon", defaults.notifications.showAppIcon),
                    showAppNameInCompact = notifObj.optBoolean("showAppNameInCompact", defaults.notifications.showAppNameInCompact),
                    showMessagePreview = notifObj.optBoolean("showMessagePreview", defaults.notifications.showMessagePreview),
                    previewMaxChars = notifObj.optInt("previewMaxChars", defaults.notifications.previewMaxChars).coerceIn(8, 80),
                    groupBehavior = enumOrDefault(notifObj.optString("groupBehavior"), defaults.notifications.groupBehavior),
                    repeatedUpdateBehavior = enumOrDefault(notifObj.optString("repeatedUpdateBehavior"), defaults.notifications.repeatedUpdateBehavior),
                    queueBehavior = enumOrDefault(notifObj.optString("queueBehavior"), defaults.notifications.queueBehavior),
                    ignoreSilentNotifications = notifObj.optBoolean("ignoreSilentNotifications", defaults.notifications.ignoreSilentNotifications),
                    ongoingAsLiveActivity = notifObj.optBoolean("ongoingAsLiveActivity", defaults.notifications.ongoingAsLiveActivity),
                    autoExpand = notifObj.optBoolean("autoExpand", defaults.notifications.autoExpand),
                    hapticsOnArrival = notifObj.optBoolean("hapticsOnArrival", defaults.notifications.hapticsOnArrival),
                    dismissSystemNotification = notifObj.optBoolean("dismissSystemNotification", defaults.notifications.dismissSystemNotification),
                    autoClearNativeNotificationOnShow = notifObj.optBoolean("autoClearNativeNotificationOnShow", defaults.notifications.autoClearNativeNotificationOnShow),
                    respectDoNotDisturb = notifObj.optBoolean("respectDoNotDisturb", defaults.notifications.respectDoNotDisturb),
                    queueLimit = notifObj.optInt("queueLimit", defaults.notifications.queueLimit).coerceIn(5, 50),
                    perAppOverrides = overrides
                )
            } else defaults.notifications

            val animObj = root.optJSONObject("animation")
            val animation = if (animObj != null) {
                AnimationSettings(
                    preset = enumOrDefault(animObj.optString("preset"), defaults.animation.preset),
                    stiffness = animObj.optDouble("stiffness", defaults.animation.stiffness.toDouble()).toFloat().coerceIn(150f, 1200f),
                    dampingRatio = animObj.optDouble("dampingRatio", defaults.animation.dampingRatio.toDouble()).toFloat().coerceIn(0.45f, 1.0f),
                    speedScale = animObj.optDouble("speedScale", defaults.animation.speedScale.toDouble()).toFloat().coerceIn(0.4f, 2.0f),
                    contentFadeDurationMs = animObj.optInt("contentFadeDurationMs", defaults.animation.contentFadeDurationMs).coerceIn(50, 400),
                    contentEntryDelayMs = animObj.optInt("contentEntryDelayMs", defaults.animation.contentEntryDelayMs).coerceIn(0, 250),
                    contentInitialScale = animObj.optDouble("contentInitialScale", defaults.animation.contentInitialScale.toDouble()).toFloat().coerceIn(0.8f, 1.0f),
                    gestureResistance = animObj.optDouble("gestureResistance", defaults.animation.gestureResistance.toDouble()).toFloat().coerceIn(0.1f, 0.9f),
                    dismissVelocityThresholdDpPerSec = animObj.optDouble("dismissVelocityThresholdDpPerSec", defaults.animation.dismissVelocityThresholdDpPerSec.toDouble()).toFloat().coerceIn(200f, 1400f),
                    swipeUpThresholdDp = animObj.optDouble("swipeUpThresholdDp", defaults.animation.swipeUpThresholdDp.toDouble()).toFloat().coerceIn(12f, 64f),
                    hapticsEnabled = animObj.optBoolean("hapticsEnabled", defaults.animation.hapticsEnabled),
                    respectReducedMotion = animObj.optBoolean("respectReducedMotion", defaults.animation.respectReducedMotion),
                    refreshRatePreference = enumOrDefault(animObj.optString("refreshRatePreference"), defaults.animation.refreshRatePreference)
                )
            } else defaults.animation

            val gestObj = root.optJSONObject("gestures")
            val gestures = if (gestObj != null) {
                GestureSettings(
                    compactTap = enumOrDefault(gestObj.optString("compactTap"), defaults.gestures.compactTap),
                    compactDoubleTap = enumOrDefault(gestObj.optString("compactDoubleTap"), defaults.gestures.compactDoubleTap),
                    compactLongPress = enumOrDefault(gestObj.optString("compactLongPress"), defaults.gestures.compactLongPress),
                    expandedTap = enumOrDefault(gestObj.optString("expandedTap"), defaults.gestures.expandedTap),
                    expandedDoubleTap = enumOrDefault(gestObj.optString("expandedDoubleTap"), defaults.gestures.expandedDoubleTap),
                    expandedLongPress = enumOrDefault(gestObj.optString("expandedLongPress"), defaults.gestures.expandedLongPress),
                    idleTap = enumOrDefault(gestObj.optString("idleTap"), defaults.gestures.idleTap),
                    idleDoubleTap = enumOrDefault(gestObj.optString("idleDoubleTap"), defaults.gestures.idleDoubleTap),
                    idleLongPress = enumOrDefault(gestObj.optString("idleLongPress"), defaults.gestures.idleLongPress),
                    activityTap = enumOrDefault(gestObj.optString("activityTap"), defaults.gestures.activityTap),
                    activityLongPress = enumOrDefault(gestObj.optString("activityLongPress"), defaults.gestures.activityLongPress),
                    swipeUp = enumOrDefault(gestObj.optString("swipeUp"), defaults.gestures.swipeUp),
                    swipeDown = enumOrDefault(gestObj.optString("swipeDown"), defaults.gestures.swipeDown),
                    swipeLeft = enumOrDefault(gestObj.optString("swipeLeft"), defaults.gestures.swipeLeft),
                    swipeRight = enumOrDefault(gestObj.optString("swipeRight"), defaults.gestures.swipeRight)
                )
            } else defaults.gestures

            val visObj = root.optJSONObject("visibility")
            val visibility = if (visObj != null) {
                VisibilitySettings(
                    showOnHomeScreen = visObj.optBoolean("showOnHomeScreen", defaults.visibility.showOnHomeScreen),
                    showInNormalApps = visObj.optBoolean("showInNormalApps", defaults.visibility.showInNormalApps),
                    showInFullscreen = visObj.optBoolean("showInFullscreen", defaults.visibility.showInFullscreen),
                    showInGames = visObj.optBoolean("showInGames", defaults.visibility.showInGames),
                    showInLandscape = visObj.optBoolean("showInLandscape", defaults.visibility.showInLandscape),
                    showOnLockScreen = visObj.optBoolean("showOnLockScreen", defaults.visibility.showOnLockScreen),
                    hideSensitiveOnLockScreen = visObj.optBoolean("hideSensitiveOnLockScreen", defaults.visibility.hideSensitiveOnLockScreen),
                    showDuringScreenRecording = visObj.optBoolean("showDuringScreenRecording", defaults.visibility.showDuringScreenRecording),
                    reduceInBatterySaver = visObj.optBoolean("reduceInBatterySaver", defaults.visibility.reduceInBatterySaver),
                    respectDoNotDisturb = visObj.optBoolean("respectDoNotDisturb", defaults.visibility.respectDoNotDisturb)
                )
            } else defaults.visibility

            val privObj = root.optJSONObject("privacy")
            val privacy = if (privObj != null) {
                PrivacySettings(
                    showOnLockScreen = privObj.optBoolean("showOnLockScreen", defaults.privacy.showOnLockScreen),
                    storeNotificationHistory = privObj.optBoolean("storeNotificationHistory", defaults.privacy.storeNotificationHistory),
                    redactSensitiveContent = privObj.optBoolean("redactSensitiveContent", defaults.privacy.redactSensitiveContent),
                    filterBankingApps = privObj.optBoolean("filterBankingApps", defaults.privacy.filterBankingApps),
                    allowAnalytics = false
                )
            } else defaults.privacy

            val liveObj = root.optJSONObject("liveActivities")
            val liveActivities = if (liveObj != null) {
                LiveActivitySettings(
                    enabled = liveObj.optBoolean("enabled", defaults.liveActivities.enabled),
                    enableCharging = liveObj.optBoolean("enableCharging", defaults.liveActivities.enableCharging),
                    enableMusic = liveObj.optBoolean("enableMusic", defaults.liveActivities.enableMusic),
                    enableFlashlight = liveObj.optBoolean("enableFlashlight", defaults.liveActivities.enableFlashlight),
                    enableTimer = liveObj.optBoolean("enableTimer", defaults.liveActivities.enableTimer),
                    enableBluetooth = liveObj.optBoolean("enableBluetooth", defaults.liveActivities.enableBluetooth),
                    enableCalls = liveObj.optBoolean("enableCalls", defaults.liveActivities.enableCalls),
                    enableNavigation = liveObj.optBoolean("enableNavigation", defaults.liveActivities.enableNavigation),
                    enableDownloads = liveObj.optBoolean("enableDownloads", defaults.liveActivities.enableDownloads),
                    enableScreenRecording = liveObj.optBoolean("enableScreenRecording", defaults.liveActivities.enableScreenRecording),
                    enableThirdPartyProgress = liveObj.optBoolean("enableThirdPartyProgress", defaults.liveActivities.enableThirdPartyProgress),
                    enableSecondaryBubble = liveObj.optBoolean("enableSecondaryBubble", defaults.liveActivities.enableSecondaryBubble),
                    showDecorativePlaybackVisualizer = liveObj.optBoolean("showDecorativePlaybackVisualizer", defaults.liveActivities.showDecorativePlaybackVisualizer)
                )
            } else defaults.liveActivities

            val profObj = root.optJSONObject("profileConfig")
            val profileConfig = if (profObj != null) {
                ProfileConfig(
                    preset = ProfilePreset.entries.firstOrNull { it.id == profObj.optString("preset") } ?: ProfilePreset.DEFAULT,
                    autoActivateOnCharging = profObj.optBoolean("autoActivateOnCharging", false),
                    autoActivateOnBatterySaver = profObj.optBoolean("autoActivateOnBatterySaver", false),
                    autoActivateOnDnd = profObj.optBoolean("autoActivateOnDnd", false),
                    autoActivateTimeWindowEnabled = profObj.optBoolean("autoActivateTimeWindowEnabled", false),
                    startHour = profObj.optInt("startHour", 22).coerceIn(0, 23),
                    endHour = profObj.optInt("endHour", 7).coerceIn(0, 23)
                )
            } else defaults.profileConfig

            val migratedPosition = if (version < 2) {
                position.copy(
                    coverStatusBarDuringAlerts = true,
                    coverStatusBarInIdle = true
                )
            } else position

            val migratedIndicators = if (
                version < 2 &&
                IndicatorType.CLOCK !in indicators.leftIndicators &&
                IndicatorType.CLOCK !in indicators.rightIndicators
            ) {
                IndicatorSettings(
                    leftIndicators = listOf(IndicatorType.CLOCK),
                    rightIndicators = listOf(
                        IndicatorType.CELLULAR_SIGNAL,
                        IndicatorType.NETWORK_TYPE,
                        IndicatorType.WIFI
                    ).filter { it in indicators.leftIndicators || it in indicators.rightIndicators } +
                        indicators.rightIndicators.filter {
                            it != IndicatorType.CELLULAR_SIGNAL &&
                                it != IndicatorType.NETWORK_TYPE &&
                                it != IndicatorType.WIFI
                        },
                    enabledIndicators = indicators.enabledIndicators + IndicatorType.CLOCK,
                    showBatteryPercentage = indicators.showBatteryPercentage,
                    batteryIconStyle = indicators.batteryIconStyle,
                    showChargingIcon = indicators.showChargingIcon,
                    chargingGreenFill = indicators.chargingGreenFill,
                    lowBatteryThreshold = indicators.lowBatteryThreshold,
                    criticalBatteryThreshold = indicators.criticalBatteryThreshold,
                    lowBatteryColorHex = indicators.lowBatteryColorHex,
                    criticalBatteryColorHex = indicators.criticalBatteryColorHex,
                    normalBatteryColorHex = indicators.normalBatteryColorHex,
                    cellularStyle = indicators.cellularStyle,
                    showOnlyWhenActive = indicators.showOnlyWhenActive,
                    wifiCoexistenceShowCellular = indicators.wifiCoexistenceShowCellular,
                    showIdleIndicatorsInCompact = indicators.showIdleIndicatorsInCompact,
                    networkSpeedIntervalMs = indicators.networkSpeedIntervalMs
                )
            } else indicators

            IslandSettings(
                schemaVersion = IslandSettings.CURRENT_SCHEMA_VERSION,
                enabled = root.optBoolean("enabled", defaults.enabled),
                onboardingCompleted = root.optBoolean("onboardingCompleted", defaults.onboardingCompleted),
                themeMode = enumOrDefault(root.optString("themeMode"), defaults.themeMode),
                useAccessibilityBackend = root.optBoolean("useAccessibilityBackend", defaults.useAccessibilityBackend),
                activeProfile = ProfilePreset.entries.firstOrNull { it.id == root.optString("activeProfile") } ?: defaults.activeProfile,
                profileConfig = profileConfig,
                appearance = appearance,
                position = migratedPosition,
                indicators = migratedIndicators,
                notifications = notifications,
                animation = animation,
                gestures = gestures,
                visibility = visibility,
                privacy = privacy,
                liveActivities = liveActivities
            )
        }
    }

    private fun validHex(input: String?, fallback: String): String {
        if (input.isNullOrBlank()) return fallback
        return if (hexRegex.matches(input)) input.uppercase() else fallback
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, fallback: T): T {
        if (name.isNullOrBlank()) return fallback
        return enumValues<T>().firstOrNull { it.name.equals(name, ignoreCase = true) } ?: fallback
    }

    private fun parseIndicatorList(arr: JSONArray?, fallback: List<IndicatorType>): List<IndicatorType> {
        if (arr == null) return fallback
        val list = mutableListOf<IndicatorType>()
        for (idx in 0 until arr.length()) {
            val type = IndicatorType.fromId(arr.optString(idx))
            if (type != null && type !in list) list.add(type)
        }
        return if (list.isEmpty()) fallback else list
    }

    private fun parseStringSet(arr: JSONArray?): Set<String> {
        if (arr == null) return emptySet()
        val set = linkedSetOf<String>()
        for (idx in 0 until arr.length()) {
            val value = arr.optString(idx)
            if (value.isNotBlank()) set.add(value)
        }
        return set
    }
}
