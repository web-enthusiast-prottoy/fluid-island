package com.example.island

import android.content.Context
import android.graphics.*
import android.os.Build
import android.provider.Settings
import android.text.TextPaint
import android.text.TextUtils
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import com.example.core.model.*
import com.example.notifications.NotificationParser
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

interface IslandInteractionListener {
    fun onGestureEvent(event: IslandEvent)
    fun onInteractiveHit(target: InteractiveHitTarget, state: IslandState)
}

class FluidIslandView(
    context: Context,
    private val showCalibrationGuide: Boolean = false
) : View(context) {

    var interactionListener: IslandInteractionListener? = null
    var onBoundsWindowSync: ((unionBounds: RectF, settled: Boolean) -> Unit)? = null

    private var currentState: IslandState = IslandState.Idle(SystemStatus())
    private var currentSettings: IslandSettings = IslandSettings()
    private var cutoutInfo: CutoutInfo = CutoutInfo()
    private var windowOffsetX: Float = 0f
    private var windowOffsetY: Float = 0f
    private var screenWidthPx: Int = context.resources.displayMetrics.widthPixels
    private var screenHeightPx: Int = context.resources.displayMetrics.heightPixels

    private val density = context.resources.displayMetrics.density
    private val spScale = context.resources.displayMetrics.scaledDensity
    private val layoutCache = IslandContentLayoutCache()

    private var targetGeometry = IslandGeometry()
    private var idleGeometry = IslandGeometry()
    private var currentGeometry = IslandGeometry()

    private var playbackWavePhase = 0f
    private var lastWaveTickMs = 0L

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val calibrationPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.argb(140, 56, 189, 248)
        strokeWidth = 1.5f * density
        pathEffect = DashPathEffect(floatArrayOf(6f, 4f), 0f)
    }

    private val senderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val messagePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.LTGRAY }
    private val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.GRAY }
    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val pillButtonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(255, 34, 38, 46)
    }

    private val clipPath = Path()
    private val tempRect = RectF()
    private val bitmapDestRect = RectF()

    private val animationEngine = IslandAnimationEngine(
        onFrameUpdate = { geom ->
            currentGeometry = geom
            invalidate()
        },
        onSettled = {
            onBoundsWindowSync?.invoke(currentGeometry.boundsRect(), true)
        }
    )

    private val gestureHandler = IslandGestureHandler(
        context = context,
        onUpwardDrag = { upwardPx ->
            if (currentState is IslandState.Compact || currentState is IslandState.Expanded) {
                animationEngine.applyDragProgress(
                    baseGeometry = targetGeometry,
                    idleGeometry = idleGeometry,
                    upwardDragPx = upwardPx,
                    resistance = currentSettings.animation.gestureResistance
                )
            }
        },
        onDragCanceled = {
            animationEngine.animateTo(
                newTarget = targetGeometry,
                settings = currentSettings.animation,
                systemReducedMotion = isSystemReducedMotion()
            )
        },
        onGesture = { decision, motionEvent ->
            handleClassifiedGesture(decision, motionEvent)
        }
    )

    init {
        setLayerType(LAYER_TYPE_HARDWARE, null)
        isClickable = true
    }

    private var lastSyncedTarget = IslandGeometry()
    private val fullCoverRadii = FloatArray(8)

    fun setWindowOrigin(offsetX: Float, offsetY: Float) {
        if (windowOffsetX != offsetX || windowOffsetY != offsetY) {
            windowOffsetX = offsetX
            windowOffsetY = offsetY
            invalidate()
        }
    }

    fun redrawClockIfVisible() {
        if (currentGeometry.visible && currentState is IslandState.Idle) {
            invalidate()
        }
    }

    fun updateDisplayMetrics(widthPx: Int, heightPx: Int, cutout: CutoutInfo) {
        if (screenWidthPx == widthPx && screenHeightPx == heightPx && cutoutInfo == cutout) {
            return
        }
        screenWidthPx = widthPx
        screenHeightPx = heightPx
        cutoutInfo = cutout
        recomputeGeometry(snap = false)
    }

    fun renderState(state: IslandState, settings: IslandSettings, snap: Boolean = false) {
        val stateChanged = state::class != currentState::class ||
            (state is IslandState.Compact && currentState is IslandState.Compact && state.notification.key != (currentState as IslandState.Compact).notification.key)
        currentState = state
        currentSettings = settings
        gestureHandler.updateThresholds(
            swipeUpDp = settings.animation.swipeUpThresholdDp,
            dismissVelocityDpPerSec = settings.animation.dismissVelocityThresholdDpPerSec,
            hasDoubleTapAction = settings.gestures.compactDoubleTap != GestureAction.NONE ||
                settings.gestures.idleDoubleTap != GestureAction.NONE
        )

        if (stateChanged && settings.animation.hapticsEnabled &&
            (state is IslandState.Expanded || (state is IslandState.Compact && settings.notifications.hapticsOnArrival))
        ) {
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }

        recomputeGeometry(snap = snap)
    }

    private fun recomputeGeometry(snap: Boolean) {
        configurePaints()
        val expandedHeight = computeExpandedContentHeightIfNeeded()
        idleGeometry = IslandGeometryCalculator.computeTarget(
            state = IslandState.Idle(SystemStatus()),
            settings = currentSettings,
            screenWidthPx = screenWidthPx,
            screenHeightPx = screenHeightPx,
            density = density,
            cutout = cutoutInfo
        )
        targetGeometry = IslandGeometryCalculator.computeTarget(
            state = currentState,
            settings = currentSettings,
            screenWidthPx = screenWidthPx,
            screenHeightPx = screenHeightPx,
            density = density,
            cutout = cutoutInfo,
            expandedContentHeightPx = expandedHeight
        )

        val targetChanged = snap || targetGeometry != lastSyncedTarget
        if (targetChanged) {
            lastSyncedTarget = targetGeometry
            val unionRect = RectF(currentGeometry.boundsRect()).apply {
                union(targetGeometry.boundsRect())
                if (targetGeometry.secondaryWidth > 0f) {
                    right += targetGeometry.secondaryWidth + 12f * density
                }
                if (!targetGeometry.isFullWidthCover) {
                    inset(-4f * density, -4f * density)
                }
                left = left.coerceAtLeast(0f)
                top = 0f
                right = right.coerceAtMost(screenWidthPx.toFloat())
                bottom = bottom.coerceAtLeast(1f)
            }
            onBoundsWindowSync?.invoke(unionRect, snap)
        }

        if (snap) {
            animationEngine.snapTo(targetGeometry)
        } else {
            animationEngine.animateTo(
                newTarget = targetGeometry,
                settings = currentSettings.animation,
                systemReducedMotion = isSystemReducedMotion()
            )
        }
        invalidate()
    }

    private fun computeExpandedContentHeightIfNeeded(): Float {
        val state = currentState
        if (state is IslandState.Expanded) {
            val usableW = screenWidthPx * (currentSettings.appearance.expandedWidthPercent / 100f)
            val textW = (usableW - 32f * density).toInt()
            val bodyText = state.notification.message ?: state.notification.title ?: ""
            messagePaint.textSize = currentSettings.appearance.expandedMessageFontSizeSp * spScale
            val headerH = getCameraBottomOffsetInExpanded() + 56f * density
            val actionsH = if (state.notification.actions.isNotEmpty() || state.notification.contentIntent != null) {
                50f * density
            } else 16f * density
            return layoutCache.estimateExpandedHeight(
                key = state.notification.key,
                text = bodyText,
                paint = messagePaint,
                widthPx = textW,
                headerHeightPx = headerH,
                actionsRowHeightPx = actionsH,
                paddingPx = 18f * density
            )
        }
        if (state is IslandState.LiveActivity && state.expanded) {
            return 148f * density
        }
        return 0f
    }

    private fun getCameraBottomOffsetInExpanded(): Float {
        val cutoutTop = if (cutoutInfo.hasCutout && cutoutInfo.topPx >= 0f) cutoutInfo.topPx else 10f * density
        val cutoutH = if (cutoutInfo.hasCutout && cutoutInfo.heightPx > 0f) cutoutInfo.heightPx else 26f * density
        val baseOffset = if (currentSettings.position.coverStatusBarDuringAlerts &&
            currentSettings.position.compatibilityMode != CompatibilityMode.FALLBACK
        ) {
            cutoutTop + cutoutH
        } else {
            cutoutH
        }
        return baseOffset + currentSettings.appearance.cameraClearanceDp * density
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!currentGeometry.visible) return false
        return gestureHandler.onTouchEvent(event)
    }

    private fun handleClassifiedGesture(decision: GestureDecision, motionEvent: MotionEvent?) {
        if (decision == GestureDecision.TAP && motionEvent != null) {
            val hit = layoutCache.findHit(motionEvent.x + windowOffsetX, motionEvent.y + windowOffsetY)
            if (hit != null) {
                if (currentSettings.animation.hapticsEnabled) {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                }
                interactionListener?.onInteractiveHit(hit, currentState)
                return
            }
        }
        val event = when (decision) {
            GestureDecision.TAP -> IslandEvent.Tap
            GestureDecision.DOUBLE_TAP -> IslandEvent.DoubleTap
            GestureDecision.LONG_PRESS -> IslandEvent.LongPress
            GestureDecision.SWIPE_UP -> IslandEvent.SwipeUp
            GestureDecision.SWIPE_DOWN -> IslandEvent.SwipeDown
            GestureDecision.SWIPE_LEFT -> IslandEvent.SwipeLeft
            GestureDecision.SWIPE_RIGHT -> IslandEvent.SwipeRight
            GestureDecision.NONE -> return
        }
        if (currentSettings.animation.hapticsEnabled) {
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
        interactionListener?.onGestureEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val g = currentGeometry
        if (!g.visible || g.width <= 1f || g.height <= 1f) return

        canvas.save()
        canvas.translate(-windowOffsetX, -windowOffsetY)

        val rect = g.boundsRect()

        clipPath.reset()
        if (g.isFullWidthCover) {
            fullCoverRadii[0] = 0f; fullCoverRadii[1] = 0f
            fullCoverRadii[2] = 0f; fullCoverRadii[3] = 0f
            fullCoverRadii[4] = g.cornerRadius; fullCoverRadii[5] = g.cornerRadius
            fullCoverRadii[6] = g.cornerRadius; fullCoverRadii[7] = g.cornerRadius
            clipPath.addRoundRect(rect, fullCoverRadii, Path.Direction.CW)
        } else {
            clipPath.addRoundRect(rect, g.cornerRadius, g.cornerRadius, Path.Direction.CW)
        }

        // Optional shadow (disabled by default per spec)
        if (currentSettings.appearance.showShadow) {
            shadowPaint.color = Color.argb(90, 0, 0, 0)
            shadowPaint.maskFilter = BlurMaskFilter(8f * density, BlurMaskFilter.Blur.NORMAL)
            tempRect.set(rect)
            tempRect.offset(0f, 3f * density)
            canvas.drawRoundRect(tempRect, g.cornerRadius, g.cornerRadius, shadowPaint)
        }

        // Solid black pill surface (or user-configured background)
        if (g.isFullWidthCover) {
            canvas.drawPath(clipPath, bgPaint)
        } else {
            canvas.drawRoundRect(rect, g.cornerRadius, g.cornerRadius, bgPaint)
        }

        // Optional border (disabled by default per spec)
        if (currentSettings.appearance.showBorder) {
            if (g.isFullWidthCover) {
                canvas.drawPath(clipPath, borderPaint)
            } else {
                canvas.drawRoundRect(rect, g.cornerRadius, g.cornerRadius, borderPaint)
            }
        }

        // Secondary bubble for MultipleActivities
        if (g.secondaryWidth > 2f && g.secondaryAlpha > 0.05f && currentState is IslandState.MultipleActivities) {
            val bubbleLeft = rect.right + 8f * density
            val bubbleRect = RectF(bubbleLeft, rect.top, bubbleLeft + g.secondaryWidth, rect.top + g.secondaryWidth)
            val prevAlpha = bgPaint.alpha
            bgPaint.alpha = (prevAlpha * g.secondaryAlpha).toInt()
            canvas.drawRoundRect(bubbleRect, g.secondaryWidth / 2f, g.secondaryWidth / 2f, bgPaint)
            bgPaint.alpha = prevAlpha
            drawSecondaryActivityBubble(canvas, bubbleRect, (currentState as IslandState.MultipleActivities).secondary, g.secondaryAlpha)
        }

        // Clip interior content to island bounds
        canvas.save()
        canvas.clipPath(clipPath)

        if (g.contentAlpha > 0.02f) {
            canvas.save()
            canvas.scale(g.contentScale, g.contentScale, g.centerX, rect.centerY())
            layoutCache.clearHits()
            val zones = IslandGeometryCalculator.computeZones(g, currentSettings, density, cutoutInfo)

            when (val state = currentState) {
                is IslandState.Idle -> drawIdleIndicators(canvas, zones, state.systemStatus, g.contentAlpha)
                is IslandState.Compact -> drawCompactNotification(canvas, zones, state.notification, g.contentAlpha)
                is IslandState.Expanded -> drawExpandedNotification(canvas, rect, zones, state.notification, state.queueCount, g.contentAlpha)
                is IslandState.LiveActivity -> {
                    if (state.expanded) {
                        drawExpandedLiveActivity(canvas, rect, state.activity, g.contentAlpha)
                    } else {
                        drawCompactLiveActivity(canvas, zones, state.activity, g.contentAlpha)
                    }
                }
                is IslandState.MultipleActivities -> {
                    if (state.expanded) {
                        drawExpandedLiveActivity(canvas, rect, state.primary, g.contentAlpha)
                    } else {
                        drawCompactLiveActivity(canvas, zones, state.primary, g.contentAlpha)
                    }
                }
                is IslandState.Hidden -> Unit
            }
            canvas.restore()
        }

        // Calibration guide ONLY inside in-app preview, NEVER on system overlay
        if (showCalibrationGuide) {
            val zones = IslandGeometryCalculator.computeZones(g, currentSettings, density, cutoutInfo)
            val camR = min(zones.cameraExclusion.width(), zones.cameraExclusion.height()) * 0.36f
            canvas.drawCircle(zones.cameraExclusion.centerX(), zones.cameraExclusion.centerY(), camR, calibrationPaint)
        }

        canvas.restore() // clipPath
        canvas.restore() // windowOffset

        // Only continue frame ticks when a decorative music wave is actively playing
        val isPlayingMusic = (currentState as? IslandState.LiveActivity)?.activity?.let {
            it is ActivityModel.Music && it.isPlaying
        } == true || (currentState as? IslandState.MultipleActivities)?.primary?.let {
            it is ActivityModel.Music && it.isPlaying
        } == true

        if (isPlayingMusic && currentSettings.liveActivities.showDecorativePlaybackVisualizer && !isSystemReducedMotion()) {
            val now = System.currentTimeMillis()
            if (now - lastWaveTickMs > 48L) {
                playbackWavePhase += 0.28f
                lastWaveTickMs = now
                postInvalidateOnAnimation()
            }
        }
    }

    private fun drawIdleIndicators(
        canvas: Canvas,
        zones: IslandZones,
        status: SystemStatus,
        alpha: Float
    ) {
        val ind = currentSettings.indicators
        val leftActive = ind.leftIndicators.filter { it in ind.enabledIndicators }
        val rightActive = ind.rightIndicators.filter { it in ind.enabledIndicators }

        // Draw left indicators left-to-right within leftZone
        var cursorX = zones.leftZone.left
        val cy = zones.leftZone.centerY()
        val maxRight = zones.leftZone.right
        val gap = currentSettings.appearance.internalSpacingDp * density

        for (type in leftActive) {
            val itemW = measureIndicatorWidth(type, status)
            if (itemW <= 0f) continue
            if (cursorX + itemW > maxRight) break // Priority drop before touching camera!
            drawIndicatorItem(canvas, type, status, cursorX, cy, itemW, alpha)
            cursorX += itemW + gap
        }

        // Draw right indicators right-to-left (preserving visual order left-to-right from end)
        val rightItems = rightActive.mapNotNull { type ->
            val w = measureIndicatorWidth(type, status)
            if (w > 0f) type to w else null
        }
        val fittedRight = mutableListOf<Pair<IndicatorType, Float>>()
        var accumW = 0f
        for (pair in rightItems) {
            val needed = pair.second + if (fittedRight.isNotEmpty()) gap else 0f
            if (accumW + needed <= zones.rightZone.width()) {
                fittedRight.add(pair)
                accumW += needed
            } else break
        }

        var rightCursor = zones.rightZone.right - accumW
        for ((type, itemW) in fittedRight) {
            drawIndicatorItem(canvas, type, status, rightCursor, zones.rightZone.centerY(), itemW, alpha)
            rightCursor += itemW + gap
        }
    }

    private fun measureIndicatorWidth(type: IndicatorType, status: SystemStatus): Float {
        return when (type) {
            IndicatorType.CELLULAR_SIGNAL -> {
                if (currentSettings.indicators.showOnlyWhenActive &&
                    !status.network.isCellularRegistered &&
                    status.network.cellularLevel < 0
                ) 0f else 15f * density
            }
            IndicatorType.WIFI -> {
                if (currentSettings.indicators.showOnlyWhenActive && !status.network.isWifiConnected) 0f
                else 13f * density
            }
            IndicatorType.NETWORK_TYPE -> {
                if (status.network.isAirplaneMode) 0f
                else if (status.network.isWifiConnected && !currentSettings.indicators.wifiCoexistenceShowCellular) 0f
                else if (status.network.generation == NetworkGeneration.NONE) 0f
                else {
                    metaPaint.textSize = 10f * spScale
                    metaPaint.measureText(generationLabel(status.network.generation)) + 2f * density
                }
            }
            IndicatorType.SECONDARY_SIM -> if (status.network.secondarySimLevel >= 0) 13f * density else 0f
            IndicatorType.BLUETOOTH -> if (status.bluetooth.connectedCount > 0) 11f * density else 0f
            IndicatorType.VPN -> if (status.network.isVpnActive) 18f * density else 0f
            IndicatorType.AIRPLANE_MODE -> if (status.network.isAirplaneMode) 12f * density else 0f
            IndicatorType.NETWORK_SPEED -> {
                if (status.network.downloadBytesPerSec >= 0L) {
                    metaPaint.textSize = 9.5f * spScale
                    metaPaint.measureText(formatSpeed(status.network.downloadBytesPerSec))
                } else 0f
            }
            IndicatorType.BATTERY_PERCENTAGE -> {
                if (!currentSettings.indicators.showBatteryPercentage || status.battery.percentage < 0) 0f
                else {
                    metaPaint.textSize = 10.5f * spScale
                    metaPaint.measureText("${status.battery.percentage}%")
                }
            }
            IndicatorType.BATTERY_ICON -> if (status.battery.percentage >= 0) 20f * density else 0f
            IndicatorType.CHARGING_STATUS -> {
                if (currentSettings.indicators.showChargingIcon && status.battery.isCharging) 9f * density else 0f
            }
            IndicatorType.BATTERY_TEMP -> {
                val temp = status.battery.temperatureCelsius
                if (temp != null) {
                    metaPaint.textSize = 9.5f * spScale
                    metaPaint.measureText("${temp.toInt()}°")
                } else 0f
            }
            IndicatorType.BATTERY_SAVER -> if (status.battery.isBatterySaver) 11f * density else 0f
            IndicatorType.REMAINING_CHARGE_TIME -> {
                val mins = status.battery.remainingChargeMinutes
                if (mins != null && status.battery.isCharging) {
                    metaPaint.textSize = 9.5f * spScale
                    metaPaint.measureText("${mins}m")
                } else 0f
            }
            IndicatorType.LOW_BATTERY_ALERT -> {
                if (status.battery.percentage in 0..currentSettings.indicators.lowBatteryThreshold && !status.battery.isCharging) 10f * density else 0f
            }
            IndicatorType.CLOCK -> {
                metaPaint.textSize = 11.5f * spScale
                metaPaint.typeface = systemTypeface(600)
                metaPaint.measureText(formattedClockTime()) + 2f * density
            }
        }
    }

    private fun drawIndicatorItem(
        canvas: Canvas,
        type: IndicatorType,
        status: SystemStatus,
        x: Float,
        cy: Float,
        width: Float,
        alpha: Float
    ) {
        val intAlpha = (255 * alpha).toInt().coerceIn(0, 255)
        when (type) {
            IndicatorType.CELLULAR_SIGNAL -> drawCellularBars(canvas, x, cy, width, status.network.cellularLevel, intAlpha)
            IndicatorType.SECONDARY_SIM -> drawCellularBars(canvas, x, cy, width, status.network.secondarySimLevel, (intAlpha * 0.8f).toInt())
            IndicatorType.WIFI -> drawWifiIcon(canvas, x, cy, width, status.network.wifiLevel, intAlpha)
            IndicatorType.NETWORK_TYPE -> {
                metaPaint.textSize = 10f * spScale
                metaPaint.color = Color.argb(intAlpha, 232, 236, 242)
                metaPaint.typeface = systemTypeface(700)
                drawCenteredText(canvas, generationLabel(status.network.generation), x, cy, metaPaint)
            }
            IndicatorType.BLUETOOTH -> {
                badgePaint.color = Color.argb(intAlpha, 96, 165, 250)
                badgePaint.style = Paint.Style.FILL
                canvas.drawCircle(x + width / 2f, cy, 4f * density, badgePaint)
            }
            IndicatorType.VPN -> {
                metaPaint.textSize = 8.5f * spScale
                metaPaint.color = Color.argb(intAlpha, 167, 139, 250)
                metaPaint.typeface = systemTypeface(700)
                drawCenteredText(canvas, "VPN", x, cy, metaPaint)
            }
            IndicatorType.AIRPLANE_MODE -> {
                metaPaint.textSize = 9.5f * spScale
                metaPaint.color = Color.argb(intAlpha, 251, 191, 36)
                metaPaint.typeface = systemTypeface(400)
                drawCenteredText(canvas, "✈", x, cy, metaPaint)
            }
            IndicatorType.NETWORK_SPEED -> {
                metaPaint.textSize = 9.5f * spScale
                metaPaint.color = Color.argb(intAlpha, 180, 190, 205)
                metaPaint.typeface = systemTypeface(400)
                drawCenteredText(canvas, formatSpeed(status.network.downloadBytesPerSec), x, cy, metaPaint)
            }
            IndicatorType.BATTERY_PERCENTAGE -> {
                metaPaint.textSize = 10.5f * spScale
                metaPaint.color = Color.argb(intAlpha, 245, 247, 250)
                metaPaint.typeface = systemTypeface(600)
                drawCenteredText(canvas, "${status.battery.percentage}%", x, cy, metaPaint)
            }
            IndicatorType.BATTERY_ICON -> drawBatteryPill(canvas, x, cy, width, status.battery, intAlpha)
            IndicatorType.CHARGING_STATUS -> drawLightningBolt(canvas, x, cy, width, intAlpha)
            IndicatorType.BATTERY_TEMP -> {
                metaPaint.textSize = 9.5f * spScale
                metaPaint.color = Color.argb(intAlpha, 200, 205, 214)
                metaPaint.typeface = systemTypeface(400)
                drawCenteredText(canvas, "${status.battery.temperatureCelsius?.toInt() ?: 0}°", x, cy, metaPaint)
            }
            IndicatorType.BATTERY_SAVER -> {
                badgePaint.color = Color.argb(intAlpha, 251, 191, 36)
                badgePaint.style = Paint.Style.FILL
                canvas.drawCircle(x + width / 2f, cy, 4f * density, badgePaint)
            }
            IndicatorType.REMAINING_CHARGE_TIME -> {
                metaPaint.textSize = 9.5f * spScale
                metaPaint.color = Color.argb(intAlpha, 74, 222, 128)
                metaPaint.typeface = systemTypeface(500)
                drawCenteredText(canvas, "${status.battery.remainingChargeMinutes ?: 0}m", x, cy, metaPaint)
            }
            IndicatorType.LOW_BATTERY_ALERT -> {
                badgePaint.color = Color.argb(intAlpha, 245, 158, 11)
                badgePaint.style = Paint.Style.FILL
                canvas.drawCircle(x + width / 2f, cy, 3.5f * density, badgePaint)
            }
            IndicatorType.CLOCK -> {
                metaPaint.textSize = 11.5f * spScale
                metaPaint.color = Color.argb(intAlpha, 245, 247, 250)
                metaPaint.typeface = systemTypeface(600)
                drawCenteredText(canvas, formattedClockTime(), x, cy, metaPaint)
            }
        }
    }

    private fun formattedClockTime(): String =
        android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date())

    private fun drawCellularBars(canvas: Canvas, x: Float, cy: Float, width: Float, level: Int, alpha: Int) {
        val bars = 4
        val barW = width / 6f
        val gap = (width - bars * barW) / (bars - 1)
        val maxH = 10f * density
        val bottom = cy + maxH / 2f
        val activeBars = if (level < 0) 0 else level.coerceIn(0, 4)

        badgePaint.style = Paint.Style.FILL
        for (i in 0 until bars) {
            val h = maxH * ((i + 1) / 4f)
            val bx = x + i * (barW + gap)
            badgePaint.color = if (i < activeBars) {
                Color.argb(alpha, 245, 247, 250)
            } else {
                Color.argb((alpha * 0.28f).toInt(), 245, 247, 250)
            }
            tempRect.set(bx, bottom - h, bx + barW, bottom)
            canvas.drawRoundRect(tempRect, barW / 2f, barW / 2f, badgePaint)
        }
    }

    private fun drawWifiIcon(canvas: Canvas, x: Float, cy: Float, width: Float, level: Int, alpha: Int) {
        val cx = x + width / 2f
        val bottom = cy + 4.5f * density
        val activeLevel = if (level < 0) 3 else level.coerceIn(1, 4)
        badgePaint.style = Paint.Style.STROKE
        badgePaint.strokeWidth = 1.4f * density
        badgePaint.strokeCap = Paint.Cap.ROUND

        for (ring in 1..3) {
            val r = ring * 3.1f * density
            badgePaint.color = if (ring <= activeLevel) {
                Color.argb(alpha, 245, 247, 250)
            } else {
                Color.argb((alpha * 0.25f).toInt(), 245, 247, 250)
            }
            tempRect.set(cx - r, bottom - r, cx + r, bottom + r)
            canvas.drawArc(tempRect, -135f, 90f, false, badgePaint)
        }
        badgePaint.style = Paint.Style.FILL
        badgePaint.color = Color.argb(alpha, 245, 247, 250)
        canvas.drawCircle(cx, bottom, 1.3f * density, badgePaint)
    }

    private fun drawBatteryPill(canvas: Canvas, x: Float, cy: Float, width: Float, battery: BatteryState, alpha: Int) {
        val bodyW = width - 3f * density
        val bodyH = 10f * density
        val top = cy - bodyH / 2f

        badgePaint.style = Paint.Style.STROKE
        badgePaint.strokeWidth = 1.2f * density
        badgePaint.color = Color.argb((alpha * 0.65f).toInt(), 230, 234, 240)
        tempRect.set(x, top, x + bodyW, top + bodyH)
        canvas.drawRoundRect(tempRect, 2.5f * density, 2.5f * density, badgePaint)

        // Positive terminal nub
        badgePaint.style = Paint.Style.FILL
        tempRect.set(x + bodyW + 0.8f * density, cy - 2.2f * density, x + bodyW + 2.3f * density, cy + 2.2f * density)
        canvas.drawRoundRect(tempRect, 1f * density, 1f * density, badgePaint)

        val fillColor = when {
            battery.isCharging && currentSettings.indicators.chargingGreenFill -> Color.rgb(34, 197, 94)
            battery.percentage <= currentSettings.indicators.criticalBatteryThreshold -> parseHexColor(currentSettings.indicators.criticalBatteryColorHex, Color.RED)
            battery.percentage <= currentSettings.indicators.lowBatteryThreshold -> parseHexColor(currentSettings.indicators.lowBatteryColorHex, Color.YELLOW)
            else -> parseHexColor(currentSettings.indicators.normalBatteryColorHex, Color.WHITE)
        }
        badgePaint.color = withAlpha(fillColor, alpha)
        val innerPad = 1.8f * density
        val maxFillW = (bodyW - innerPad * 2f).coerceAtLeast(1f)
        val fillW = maxFillW * (battery.percentage.coerceIn(0, 100) / 100f)
        tempRect.set(x + innerPad, top + innerPad, x + innerPad + fillW, top + bodyH - innerPad)
        canvas.drawRoundRect(tempRect, 1.4f * density, 1.4f * density, badgePaint)
    }

    private fun drawLightningBolt(canvas: Canvas, x: Float, cy: Float, width: Float, alpha: Int) {
        val cx = x + width / 2f
        val path = Path().apply {
            moveTo(cx + 1.5f * density, cy - 5f * density)
            lineTo(cx - 2.8f * density, cy + 0.4f * density)
            lineTo(cx + 0.3f * density, cy + 0.4f * density)
            lineTo(cx - 1.5f * density, cy + 5f * density)
            lineTo(cx + 2.8f * density, cy - 0.4f * density)
            lineTo(cx - 0.3f * density, cy - 0.4f * density)
            close()
        }
        badgePaint.style = Paint.Style.FILL
        badgePaint.color = Color.argb(alpha, 74, 222, 128)
        canvas.drawPath(path, badgePaint)
    }

    private fun drawCompactNotification(
        canvas: Canvas,
        zones: IslandZones,
        notif: IslandNotification,
        alpha: Float
    ) {
        val app = currentSettings.appearance
        val notifCfg = currentSettings.notifications
        val intAlpha = (255 * alpha).toInt().coerceIn(0, 255)
        val cy = zones.leftZone.centerY()

        // LEFT ZONE: [App Icon] + Sender (no app name in compact mode by default)
        var leftCursor = zones.leftZone.left
        if (notifCfg.showAppIcon && notif.appIconBitmap != null) {
            val iconSize = min(app.compactIconSizeDp * density, zones.leftZone.height() - 6f * density)
            drawBitmapWithShape(
                canvas = canvas,
                bitmap = notif.appIconBitmap,
                left = leftCursor,
                top = cy - iconSize / 2f,
                size = iconSize,
                shape = app.iconShape,
                alpha = intAlpha
            )
            leftCursor += iconSize + app.internalSpacingDp * density
        }

        val senderLabel = buildString {
            if (notifCfg.showAppNameInCompact) {
                append(notif.appName)
                if (!notif.sender.isNullOrBlank()) append(" • ")
            }
            if (!notif.sender.isNullOrBlank()) {
                append(notif.sender)
            } else if (!notifCfg.showAppNameInCompact) {
                append(notif.appName)
            }
        }

        val availableSenderW = (zones.leftZone.right - leftCursor).coerceAtLeast(0f)
        if (senderLabel.isNotBlank() && availableSenderW > 8f * density) {
            senderPaint.textSize = app.senderFontSizeSp * spScale
            senderPaint.color = withAlpha(parseHexColor(app.senderColorHex, Color.WHITE), intAlpha)
            senderPaint.typeface = typefaceForWeight(app.senderFontWeight)
            val ellipsized = TextUtils.ellipsize(senderLabel, senderPaint, availableSenderW, TextUtils.TruncateAt.END).toString()
            drawCenteredText(canvas, ellipsized, leftCursor, cy, senderPaint)
        }

        // RIGHT ZONE: actual short message preview (grapheme-safe truncated)
        val msgRaw = notif.message?.takeIf { it.isNotBlank() } ?: notif.title?.takeIf { it != notif.sender } ?: ""
        val availableMsgW = zones.rightZone.width()
        if (msgRaw.isNotBlank() && availableMsgW > 12f * density) {
            val graphemeTruncated = NotificationParser.truncateGraphemes(msgRaw, app.compactMaxChars)
            messagePaint.textSize = app.messageFontSizeSp * spScale
            messagePaint.color = withAlpha(parseHexColor(app.messageColorHex, Color.LTGRAY), intAlpha)
            messagePaint.typeface = systemTypeface(400)
            val fitted = TextUtils.ellipsize(graphemeTruncated, messagePaint, availableMsgW, TextUtils.TruncateAt.END).toString()
            val textW = messagePaint.measureText(fitted)
            val drawX = when (app.messageAlignment) {
                ContentAlignmentOption.LEFT -> zones.rightZone.left
                ContentAlignmentOption.CENTER -> zones.rightZone.centerX() - textW / 2f
                ContentAlignmentOption.RIGHT -> (zones.rightZone.right - textW).coerceAtLeast(zones.rightZone.left)
            }
            drawCenteredText(canvas, fitted, drawX, cy, messagePaint)
        }
    }

    private fun drawExpandedNotification(
        canvas: Canvas,
        rect: RectF,
        zones: IslandZones,
        notif: IslandNotification,
        queueCount: Int,
        alpha: Float
    ) {
        val app = currentSettings.appearance
        val intAlpha = (255 * alpha).toInt().coerceIn(0, 255)
        val pad = 16f * density
        val contentTop = rect.top + getCameraBottomOffsetInExpanded()

        // Header row: [App icon] AppName ...... time (+queue)
        val headerIconSize = 18f * density
        var hx = rect.left + pad
        val headerCy = contentTop + 12f * density

        if (notif.appIconBitmap != null) {
            drawBitmapWithShape(canvas, notif.appIconBitmap, hx, headerCy - headerIconSize / 2f, headerIconSize, app.iconShape, intAlpha)
            hx += headerIconSize + 6f * density
        }

        metaPaint.textSize = 11.5f * spScale
        metaPaint.color = withAlpha(parseHexColor(app.metaColorHex, Color.GRAY), intAlpha)
        metaPaint.typeface = systemTypeface(500)
        drawCenteredText(canvas, notif.appName, hx, headerCy, metaPaint)

        val timeText = formatRelativeTime(notif.postedAt) + if (queueCount > 0) " • +$queueCount" else ""
        val timeW = metaPaint.measureText(timeText)
        drawCenteredText(canvas, timeText, rect.right - pad - timeW, headerCy, metaPaint)

        // Main sender + avatar row
        val mainTop = headerCy + 18f * density
        val avatarSize = app.expandedIconSizeDp * density
        val avatarBitmap = notif.largeIconBitmap ?: notif.appIconBitmap
        var textStartX = rect.left + pad
        if (avatarBitmap != null) {
            drawBitmapWithShape(canvas, avatarBitmap, rect.left + pad, mainTop, avatarSize, IconShapeOption.CIRCLE, intAlpha)
            textStartX += avatarSize + 10f * density
        }

        val textMaxW = (rect.right - pad - textStartX).coerceAtLeast(40f)
        val senderText = notif.sender ?: notif.title ?: notif.appName
        senderPaint.textSize = app.expandedSenderFontSizeSp * spScale
        senderPaint.color = withAlpha(parseHexColor(app.senderColorHex, Color.WHITE), intAlpha)
        senderPaint.typeface = typefaceForWeight(app.senderFontWeight)
        val ellipsizedSender = TextUtils.ellipsize(senderText, senderPaint, textMaxW, TextUtils.TruncateAt.END).toString()
        drawCenteredText(canvas, ellipsizedSender, textStartX, mainTop + 10f * density, senderPaint)

        val bodyText = notif.message?.takeIf { it.isNotBlank() } ?: notif.title ?: ""
        val bodyTop = mainTop + 24f * density
        messagePaint.textSize = app.expandedMessageFontSizeSp * spScale
        messagePaint.color = withAlpha(parseHexColor(app.messageColorHex, Color.LTGRAY), intAlpha)
        messagePaint.typeface = systemTypeface(400)
        val staticLayout = layoutCache.getOrCreateExpandedLayout(notif.key, bodyText, messagePaint, textMaxW.toInt())
        canvas.save()
        canvas.translate(textStartX, bodyTop)
        staticLayout.draw(canvas)
        canvas.restore()

        // Action pills row at bottom
        val actionsTop = (bodyTop + staticLayout.height + 12f * density).coerceAtLeast(mainTop + avatarSize + 10f * density)
        val actionsBottom = (rect.bottom - 12f * density).coerceAtLeast(actionsTop + 28f * density)
        if (actionsBottom - actionsTop >= 24f * density) {
            var ax = rect.left + pad
            val btnHeight = min(32f * density, actionsBottom - actionsTop)
            val btnTop = rect.bottom - 12f * density - btnHeight

            for (action in notif.actions.take(3)) {
                metaPaint.textSize = 11.5f * spScale
                val labelW = metaPaint.measureText(action.title)
                val btnW = (labelW + 22f * density).coerceAtMost((rect.width() - pad * 2f) * 0.48f)
                if (ax + btnW > rect.right - pad) break
                val btnRect = RectF(ax, btnTop, ax + btnW, btnTop + btnHeight)
                pillButtonPaint.color = Color.argb((intAlpha * 0.9f).toInt(), 36, 40, 48)
                canvas.drawRoundRect(btnRect, btnHeight / 2f, btnHeight / 2f, pillButtonPaint)
                metaPaint.color = Color.argb(intAlpha, 240, 244, 250)
                val textW = metaPaint.measureText(action.title)
                drawCenteredText(canvas, action.title, btnRect.centerX() - textW / 2f, btnRect.centerY(), metaPaint)
                layoutCache.hitRegions.add(HitRegion(RectF(btnRect), InteractiveHitTarget.NotificationAction(action)))
                ax += btnW + 8f * density
            }

            if (notif.contentIntent != null || notif.actions.isEmpty()) {
                val openLabel = "Open"
                metaPaint.textSize = 11.5f * spScale
                val btnW = metaPaint.measureText(openLabel) + 22f * density
                if (ax + btnW <= rect.right - pad) {
                    val btnRect = RectF(ax, btnTop, ax + btnW, btnTop + btnHeight)
                    pillButtonPaint.color = Color.argb((intAlpha * 0.9f).toInt(), 46, 52, 62)
                    canvas.drawRoundRect(btnRect, btnHeight / 2f, btnHeight / 2f, pillButtonPaint)
                    metaPaint.color = Color.argb(intAlpha, 255, 255, 255)
                    val textW = metaPaint.measureText(openLabel)
                    drawCenteredText(canvas, openLabel, btnRect.centerX() - textW / 2f, btnRect.centerY(), metaPaint)
                    layoutCache.hitRegions.add(HitRegion(RectF(btnRect), InteractiveHitTarget.OpenNotification))
                }
            }
        }
    }

    private fun drawCompactLiveActivity(
        canvas: Canvas,
        zones: IslandZones,
        activity: ActivityModel,
        alpha: Float
    ) {
        val intAlpha = (255 * alpha).toInt().coerceIn(0, 255)
        val leftCy = zones.leftZone.centerY()
        val rightCy = zones.rightZone.centerY()
        senderPaint.textSize = 11.5f * spScale
        senderPaint.color = Color.argb(intAlpha, 245, 247, 250)
        senderPaint.typeface = systemTypeface(500)

        when (activity) {
            is ActivityModel.Music -> {
                var lx = zones.leftZone.left
                if (activity.albumArt != null) {
                    val artSize = min(20f * density, zones.leftZone.height() - 6f * density)
                    drawBitmapWithShape(canvas, activity.albumArt, lx, leftCy - artSize / 2f, artSize, IconShapeOption.ROUNDED, intAlpha)
                    lx += artSize + 6f * density
                }
                val titleFit = TextUtils.ellipsize(activity.trackTitle, senderPaint, (zones.leftZone.right - lx).coerceAtLeast(10f), TextUtils.TruncateAt.END).toString()
                drawCenteredText(canvas, titleFit, lx, leftCy, senderPaint)
                drawDecorativeWaveform(canvas, zones.rightZone.right - 22f * density, rightCy, activity.isPlaying, intAlpha)
            }

            is ActivityModel.Timer -> {
                badgePaint.style = Paint.Style.STROKE
                badgePaint.strokeWidth = 1.5f * density
                badgePaint.color = Color.argb(intAlpha, 251, 146, 60)
                canvas.drawCircle(zones.leftZone.left + 8f * density, leftCy, 6f * density, badgePaint)
                val fitTitle = TextUtils.ellipsize(activity.title, senderPaint, (zones.leftZone.width() - 20f * density).coerceAtLeast(10f), TextUtils.TruncateAt.END).toString()
                drawCenteredText(canvas, fitTitle, zones.leftZone.left + 19f * density, leftCy, senderPaint)

                val formatted = formatDuration(activity.remainingSeconds)
                senderPaint.color = Color.argb(intAlpha, 251, 146, 60)
                val tw = senderPaint.measureText(formatted)
                drawCenteredText(canvas, formatted, (zones.rightZone.right - tw).coerceAtLeast(zones.rightZone.left), rightCy, senderPaint)
            }

            is ActivityModel.Flashlight -> {
                badgePaint.style = Paint.Style.FILL
                badgePaint.color = Color.argb(intAlpha, 250, 204, 21)
                canvas.drawCircle(zones.leftZone.left + 7f * density, leftCy, 5f * density, badgePaint)
                drawCenteredText(canvas, "Torch", zones.leftZone.left + 16f * density, leftCy, senderPaint)
                senderPaint.color = Color.argb(intAlpha, 250, 204, 21)
                val stateLabel = if (activity.isOn) "ON" else "OFF"
                val w = senderPaint.measureText(stateLabel)
                drawCenteredText(canvas, stateLabel, zones.rightZone.right - w, rightCy, senderPaint)
            }

            is ActivityModel.Charging -> {
                drawLightningBolt(canvas, zones.leftZone.left, leftCy, 10f * density, intAlpha)
                drawCenteredText(canvas, "Charging", zones.leftZone.left + 14f * density, leftCy, senderPaint)
                senderPaint.color = Color.argb(intAlpha, 74, 222, 128)
                val pct = "${activity.percentage}%"
                drawCenteredText(canvas, pct, zones.rightZone.right - senderPaint.measureText(pct), rightCy, senderPaint)
            }

            is ActivityModel.BluetoothDevice -> {
                badgePaint.style = Paint.Style.FILL
                badgePaint.color = Color.argb(intAlpha, 96, 165, 250)
                canvas.drawCircle(zones.leftZone.left + 6f * density, leftCy, 4.5f * density, badgePaint)
                val fitName = TextUtils.ellipsize(activity.deviceName, senderPaint, (zones.leftZone.width() - 16f * density).coerceAtLeast(10f), TextUtils.TruncateAt.END).toString()
                drawCenteredText(canvas, fitName, zones.leftZone.left + 14f * density, leftCy, senderPaint)
                val bat = activity.batteryPercent?.let { "$it%" } ?: "BT"
                drawCenteredText(canvas, bat, zones.rightZone.right - senderPaint.measureText(bat), rightCy, senderPaint)
            }

            is ActivityModel.Call -> {
                badgePaint.style = Paint.Style.FILL
                badgePaint.color = Color.argb(intAlpha, 34, 197, 94)
                canvas.drawCircle(zones.leftZone.left + 6f * density, leftCy, 5f * density, badgePaint)
                val fitCaller = TextUtils.ellipsize(activity.callerName, senderPaint, (zones.leftZone.width() - 16f * density).coerceAtLeast(10f), TextUtils.TruncateAt.END).toString()
                drawCenteredText(canvas, fitCaller, zones.leftZone.left + 15f * density, leftCy, senderPaint)
                val dur = if (activity.isIncoming) "Call" else formatDuration(activity.elapsedSeconds)
                senderPaint.color = Color.argb(intAlpha, 74, 222, 128)
                drawCenteredText(canvas, dur, zones.rightZone.right - senderPaint.measureText(dur), rightCy, senderPaint)
            }

            is ActivityModel.Navigation -> {
                val fitDir = TextUtils.ellipsize(activity.directionText, senderPaint, zones.leftZone.width(), TextUtils.TruncateAt.END).toString()
                drawCenteredText(canvas, fitDir, zones.leftZone.left, leftCy, senderPaint)
                val fitDist = TextUtils.ellipsize(activity.distanceText, senderPaint, zones.rightZone.width(), TextUtils.TruncateAt.END).toString()
                drawCenteredText(canvas, fitDist, zones.rightZone.right - senderPaint.measureText(fitDist), rightCy, senderPaint)
            }

            is ActivityModel.Progress -> {
                val fitTitle = TextUtils.ellipsize(activity.title, senderPaint, zones.leftZone.width(), TextUtils.TruncateAt.END).toString()
                drawCenteredText(canvas, fitTitle, zones.leftZone.left, leftCy, senderPaint)
                val pct = activity.progressPercent?.let { "$it%" } ?: "•"
                drawCenteredText(canvas, pct, zones.rightZone.right - senderPaint.measureText(pct), rightCy, senderPaint)
            }
        }
    }

    private fun drawExpandedLiveActivity(
        canvas: Canvas,
        rect: RectF,
        activity: ActivityModel,
        alpha: Float
    ) {
        val intAlpha = (255 * alpha).toInt().coerceIn(0, 255)
        val pad = 16f * density
        val topY = rect.top + getCameraBottomOffsetInExpanded() + 4f * density

        when (activity) {
            is ActivityModel.Music -> {
                val artSize = 44f * density
                if (activity.albumArt != null) {
                    drawBitmapWithShape(canvas, activity.albumArt, rect.left + pad, topY, artSize, IconShapeOption.ROUNDED, intAlpha)
                } else {
                    pillButtonPaint.color = Color.argb(intAlpha, 36, 42, 52)
                    tempRect.set(rect.left + pad, topY, rect.left + pad + artSize, topY + artSize)
                    canvas.drawRoundRect(tempRect, 10f * density, 10f * density, pillButtonPaint)
                }
                val tx = rect.left + pad + artSize + 12f * density
                val maxW = (rect.right - pad - tx - 30f * density).coerceAtLeast(40f)
                senderPaint.textSize = 14f * spScale
                senderPaint.color = Color.argb(intAlpha, 255, 255, 255)
                senderPaint.typeface = systemTypeface(700)
                val t = TextUtils.ellipsize(activity.trackTitle, senderPaint, maxW, TextUtils.TruncateAt.END).toString()
                drawCenteredText(canvas, t, tx, topY + 12f * density, senderPaint)

                metaPaint.textSize = 12f * spScale
                metaPaint.color = Color.argb(intAlpha, 165, 175, 190)
                metaPaint.typeface = systemTypeface(400)
                val a = TextUtils.ellipsize(activity.artist, metaPaint, maxW, TextUtils.TruncateAt.END).toString()
                drawCenteredText(canvas, a, tx, topY + 30f * density, metaPaint)

                drawDecorativeWaveform(canvas, rect.right - pad - 22f * density, topY + 20f * density, activity.isPlaying, intAlpha)

                // Progress bar
                val barTop = topY + artSize + 10f * density
                val barW = rect.width() - pad * 2f
                badgePaint.style = Paint.Style.FILL
                badgePaint.color = Color.argb((intAlpha * 0.25f).toInt(), 255, 255, 255)
                tempRect.set(rect.left + pad, barTop, rect.right - pad, barTop + 3f * density)
                canvas.drawRoundRect(tempRect, 1.5f * density, 1.5f * density, badgePaint)
                val ratio = if (activity.durationMs > 0L) (activity.positionMs.toFloat() / activity.durationMs).coerceIn(0f, 1f) else 0f
                badgePaint.color = Color.argb(intAlpha, 255, 255, 255)
                tempRect.set(rect.left + pad, barTop, rect.left + pad + barW * ratio, barTop + 3f * density)
                canvas.drawRoundRect(tempRect, 1.5f * density, 1.5f * density, badgePaint)

                // Controls row: Prev | Play/Pause | Next
                val ctrlCy = (rect.bottom - 22f * density).coerceAtLeast(barTop + 18f * density)
                val btnW = 58f * density
                val btnH = 28f * density
                val prevRect = RectF(rect.centerX() - btnW * 1.7f, ctrlCy - btnH / 2f, rect.centerX() - btnW * 0.7f, ctrlCy + btnH / 2f)
                val playRect = RectF(rect.centerX() - btnW * 0.5f, ctrlCy - btnH / 2f, rect.centerX() + btnW * 0.5f, ctrlCy + btnH / 2f)
                val nextRect = RectF(rect.centerX() + btnW * 0.7f, ctrlCy - btnH / 2f, rect.centerX() + btnW * 1.7f, ctrlCy + btnH / 2f)

                drawControlPill(canvas, prevRect, "Prev", intAlpha)
                drawControlPill(canvas, playRect, if (activity.isPlaying) "Pause" else "Play", intAlpha)
                drawControlPill(canvas, nextRect, "Next", intAlpha)

                layoutCache.hitRegions.add(HitRegion(prevRect, InteractiveHitTarget.MediaPrevious))
                layoutCache.hitRegions.add(HitRegion(playRect, InteractiveHitTarget.MediaPlayPause))
                layoutCache.hitRegions.add(HitRegion(nextRect, InteractiveHitTarget.MediaNext))
            }

            is ActivityModel.Timer -> {
                senderPaint.textSize = 14f * spScale
                senderPaint.color = Color.argb(intAlpha, 255, 255, 255)
                drawCenteredText(canvas, activity.title, rect.left + pad, topY + 14f * density, senderPaint)

                senderPaint.textSize = 24f * spScale
                senderPaint.color = Color.argb(intAlpha, 251, 146, 60)
                val dur = formatDuration(activity.remainingSeconds)
                drawCenteredText(canvas, dur, rect.left + pad, topY + 46f * density, senderPaint)

                val btnH = 30f * density
                val btnTop = rect.bottom - 14f * density - btnH
                val pauseRect = RectF(rect.left + pad, btnTop, rect.left + pad + 92f * density, btnTop + btnH)
                val stopRect = RectF(pauseRect.right + 10f * density, btnTop, pauseRect.right + 86f * density, btnTop + btnH)
                drawControlPill(canvas, pauseRect, if (activity.isRunning) "Pause" else "Resume", intAlpha)
                drawControlPill(canvas, stopRect, "Stop", intAlpha)
                layoutCache.hitRegions.add(HitRegion(pauseRect, InteractiveHitTarget.TimerPlayPause))
                layoutCache.hitRegions.add(HitRegion(stopRect, InteractiveHitTarget.TimerStop))
            }

            is ActivityModel.Flashlight -> {
                senderPaint.textSize = 15f * spScale
                senderPaint.color = Color.argb(intAlpha, 255, 255, 255)
                drawCenteredText(canvas, if (activity.isOn) "Flashlight Active" else "Flashlight Off", rect.left + pad, topY + 16f * density, senderPaint)

                val btnH = 32f * density
                val btnTop = rect.bottom - 14f * density - btnH
                val toggleRect = RectF(rect.left + pad, btnTop, rect.left + pad + 120f * density, btnTop + btnH)
                drawControlPill(canvas, toggleRect, if (activity.isOn) "Turn Off" else "Turn On", intAlpha)
                layoutCache.hitRegions.add(HitRegion(toggleRect, InteractiveHitTarget.FlashlightToggle))
            }

            else -> {
                senderPaint.textSize = 14f * spScale
                senderPaint.color = Color.argb(intAlpha, 255, 255, 255)
                drawCenteredText(canvas, activity.label, rect.left + pad, topY + 18f * density, senderPaint)
                metaPaint.textSize = 12f * spScale
                metaPaint.color = Color.argb(intAlpha, 180, 186, 198)
                val sub = when (activity) {
                    is ActivityModel.Call -> if (activity.isIncoming) "Incoming call" else formatDuration(activity.elapsedSeconds)
                    is ActivityModel.Navigation -> activity.distanceText
                    is ActivityModel.Progress -> activity.subtitle ?: "${activity.progressPercent ?: 0}%"
                    is ActivityModel.Charging -> "${activity.percentage}% • ${activity.remainingMinutes ?: "--"} min"
                    is ActivityModel.BluetoothDevice -> activity.batteryPercent?.let { "Battery $it%" } ?: "Connected"
                    else -> ""
                }
                drawCenteredText(canvas, sub, rect.left + pad, topY + 42f * density, metaPaint)
            }
        }
    }

    private fun drawSecondaryActivityBubble(
        canvas: Canvas,
        bubbleRect: RectF,
        activity: ActivityModel,
        alpha: Float
    ) {
        val intAlpha = (255 * alpha).toInt().coerceIn(0, 255)
        val cx = bubbleRect.centerX()
        val cy = bubbleRect.centerY()
        metaPaint.textSize = 9.5f * spScale
        metaPaint.typeface = systemTypeface(700)
        when (activity) {
            is ActivityModel.Timer -> {
                metaPaint.color = Color.argb(intAlpha, 251, 146, 60)
                val label = "${activity.remainingSeconds}s"
                drawCenteredText(canvas, label, cx - metaPaint.measureText(label) / 2f, cy, metaPaint)
            }
            is ActivityModel.Flashlight -> {
                badgePaint.style = Paint.Style.FILL
                badgePaint.color = Color.argb(intAlpha, 250, 204, 21)
                canvas.drawCircle(cx, cy, 5f * density, badgePaint)
            }
            is ActivityModel.Music -> drawDecorativeWaveform(canvas, cx - 8f * density, cy, activity.isPlaying, intAlpha)
            else -> {
                badgePaint.style = Paint.Style.FILL
                badgePaint.color = Color.argb(intAlpha, 74, 222, 128)
                canvas.drawCircle(cx, cy, 4.5f * density, badgePaint)
            }
        }
    }

    private fun drawDecorativeWaveform(canvas: Canvas, startX: Float, cy: Float, isPlaying: Boolean, alpha: Int) {
        val bars = 4
        val barW = 2.4f * density
        val gap = 2.2f * density
        badgePaint.style = Paint.Style.FILL
        badgePaint.color = Color.argb(alpha, 52, 211, 153)
        for (i in 0 until bars) {
            val factor = if (isPlaying) {
                0.35f + 0.65f * abs(sin(playbackWavePhase + i * 0.9f))
            } else 0.3f
            val h = 12f * density * factor
            val bx = startX + i * (barW + gap)
            tempRect.set(bx, cy - h / 2f, bx + barW, cy + h / 2f)
            canvas.drawRoundRect(tempRect, barW / 2f, barW / 2f, badgePaint)
        }
    }

    private fun drawControlPill(canvas: Canvas, rect: RectF, label: String, alpha: Int) {
        pillButtonPaint.color = Color.argb((alpha * 0.92f).toInt(), 42, 47, 57)
        canvas.drawRoundRect(rect, rect.height() / 2f, rect.height() / 2f, pillButtonPaint)
        metaPaint.textSize = 11.5f * spScale
        metaPaint.color = Color.argb(alpha, 245, 247, 252)
        metaPaint.typeface = systemTypeface(500)
        drawCenteredText(canvas, label, rect.centerX() - metaPaint.measureText(label) / 2f, rect.centerY(), metaPaint)
    }

    private fun drawBitmapWithShape(
        canvas: Canvas,
        bitmap: Bitmap,
        left: Float,
        top: Float,
        size: Float,
        shape: IconShapeOption,
        alpha: Int
    ) {
        bitmapDestRect.set(left, top, left + size, top + size)
        iconPaint.alpha = alpha
        iconPaint.colorFilter = if (shape == IconShapeOption.MONOCHROME) {
            ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
        } else null

        canvas.save()
        when (shape) {
            IconShapeOption.CIRCLE -> {
                clipPath.reset()
                clipPath.addOval(bitmapDestRect, Path.Direction.CW)
                canvas.clipPath(clipPath)
            }
            IconShapeOption.ROUNDED, IconShapeOption.ORIGINAL, IconShapeOption.MONOCHROME -> {
                val r = size * 0.24f
                clipPath.reset()
                clipPath.addRoundRect(bitmapDestRect, r, r, Path.Direction.CW)
                canvas.clipPath(clipPath)
            }
        }
        canvas.drawBitmap(bitmap, null, bitmapDestRect, iconPaint)
        canvas.restore()
    }

    private fun drawCenteredText(canvas: Canvas, text: String, x: Float, cy: Float, paint: TextPaint) {
        val fm = paint.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) / 2f
        canvas.drawText(text, x, baseline, paint)
    }

    private fun configurePaints() {
        val app = currentSettings.appearance
        val baseBg = if (app.glassPresetEnabled) {
            Color.argb((255 * 0.82f).toInt(), 18, 20, 26)
        } else {
            parseHexColor(app.backgroundColorHex, Color.BLACK)
        }
        bgPaint.color = withAlpha(baseBg, (255 * app.opacity.coerceIn(0.1f, 1.0f)).toInt())
        borderPaint.color = parseHexColor(app.borderColorHex, Color.DKGRAY)
        borderPaint.strokeWidth = app.borderWidthDp * density
    }

    private fun isSystemReducedMotion(): Boolean {
        val scale = runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
        return scale == 0f
    }

    private fun parseHexColor(hex: String, fallback: Int): Int =
        runCatching { Color.parseColor(hex) }.getOrDefault(fallback)

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private fun systemTypeface(weight: Int): Typeface {
        return if (Build.VERSION.SDK_INT >= 28) {
            Typeface.create(Typeface.DEFAULT, weight, false)
        } else {
            if (weight >= 600) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
    }

    private fun typefaceForWeight(weight: FontWeightOption): Typeface = when (weight) {
        FontWeightOption.REGULAR -> systemTypeface(400)
        FontWeightOption.MEDIUM -> systemTypeface(500)
        FontWeightOption.SEMIBOLD -> systemTypeface(600)
        FontWeightOption.BOLD -> systemTypeface(700)
    }

    private fun generationLabel(gen: NetworkGeneration): String = when (gen) {
        NetworkGeneration.NONE -> ""
        NetworkGeneration.G2 -> "2G"
        NetworkGeneration.G3 -> "3G"
        NetworkGeneration.G4 -> "4G"
        NetworkGeneration.G5 -> "5G"
        NetworkGeneration.G5_PLUS -> "5G+"
    }

    private fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec < 0L) return ""
        val kb = bytesPerSec / 1024.0
        return if (kb >= 1000.0) String.format("%.1fM", kb / 1024.0) else "${kb.toInt()}K"
    }

    private fun formatDuration(totalSeconds: Long): String {
        val clamped = totalSeconds.coerceAtLeast(0L)
        val mins = clamped / 60L
        val secs = clamped % 60L
        return String.format("%d:%02d", mins, secs)
    }

    private fun formatRelativeTime(postedAtMs: Long): String {
        val diffMin = ((System.currentTimeMillis() - postedAtMs) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMin < 1L -> "now"
            diffMin < 60L -> "${diffMin}m"
            else -> "${diffMin / 60L}h"
        }
    }
}
