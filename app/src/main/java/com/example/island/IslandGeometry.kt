package com.example.island

import android.graphics.RectF
import com.example.core.model.*
import kotlin.math.max
import kotlin.math.min

data class CutoutInfo(
    val hasCutout: Boolean = false,
    val centerXPx: Float = -1f,
    val topPx: Float = 0f,
    val widthPx: Float = 0f,
    val heightPx: Float = 0f,
    val statusBarHeightPx: Float = 0f
)

data class IslandGeometry(
    val width: Float = 0f,
    val height: Float = 0f,
    val top: Float = 0f,
    val centerX: Float = 0f,
    val cornerRadius: Float = 0f,
    val contentAlpha: Float = 1f,
    val contentScale: Float = 1f,
    val visible: Boolean = true,
    val secondaryWidth: Float = 0f,
    val secondaryAlpha: Float = 0f,
    val isFullWidthCover: Boolean = false,
    val contentTop: Float = top,
    val contentBottom: Float = top + height
) {
    val left: Float get() = centerX - width / 2f
    val right: Float get() = centerX + width / 2f
    val bottom: Float get() = top + height

    fun boundsRect(): RectF = RectF(left, top, right, bottom)
}

data class IslandZones(
    val leftZone: RectF,
    val cameraExclusion: RectF,
    val rightZone: RectF
)

object IslandGeometryCalculator {

    fun computeTarget(
        state: IslandState,
        settings: IslandSettings,
        screenWidthPx: Int,
        screenHeightPx: Int,
        density: Float,
        cutout: CutoutInfo,
        expandedContentHeightPx: Float = 0f
    ): IslandGeometry {
        if (screenWidthPx <= 0 || screenHeightPx <= 0) return IslandGeometry(visible = false)

        val dp = { v: Float -> v * density }
        val pos = settings.position
        val app = settings.appearance

        val cameraCenterX = when {
            pos.autoDetectCamera && cutout.hasCutout && cutout.centerXPx > 0f -> cutout.centerXPx
            pos.detectedCutoutCenterXPx > 0f -> pos.detectedCutoutCenterXPx
            else -> screenWidthPx / 2f
        } + dp(if (stateSystemLandscape(state)) pos.landscapeHorizontalOffsetDp else pos.horizontalOffsetDp)

        val safeMarginPx = dp(pos.safeMarginDp)
        val usableWidth = max(120f, screenWidthPx - safeMarginPx * 2f)

        val baseTopPx = when (pos.compatibilityMode) {
            CompatibilityMode.FALLBACK -> {
                max(cutout.statusBarHeightPx, dp(36f)) + dp(4f)
            }
            CompatibilityMode.SEAMLESS, CompatibilityMode.COEXISTENCE -> {
                val detectedTop = when {
                    pos.autoDetectCamera && cutout.hasCutout && cutout.topPx >= 0f -> cutout.topPx
                    pos.detectedCutoutTopPx >= 0f -> pos.detectedCutoutTopPx
                    else -> dp(10f)
                }
                val detectedH = if (cutout.hasCutout && cutout.heightPx > 0f) cutout.heightPx else dp(28f)
                val idleH = dp(app.idleHeightDp)
                // Vertically center the idle pill around the physical camera cutout center
                (detectedTop + detectedH / 2f) - idleH / 2f
            }
        } + dp(if (stateSystemLandscape(state)) pos.landscapeVerticalOffsetDp else pos.verticalOffsetDp)

        val clampedTop = baseTopPx.coerceIn(0f, max(0f, screenHeightPx * 0.25f))
        val canCoverStatusBar = pos.compatibilityMode != CompatibilityMode.FALLBACK
        val statusBarBottomPx = max(
            cutout.statusBarHeightPx + dp(2f),
            if (cutout.hasCutout) cutout.topPx + cutout.heightPx + dp(6f) else dp(40f)
        )

        return when (state) {
            is IslandState.Hidden -> {
                val collapsedW = dp(pos.cameraExclusionWidthDp).coerceAtLeast(dp(36f))
                val collapsedH = dp(app.idleHeightDp).coerceAtLeast(dp(28f))
                IslandGeometry(
                    width = collapsedW,
                    height = collapsedH,
                    top = clampedTop,
                    centerX = clampCenterX(cameraCenterX, collapsedW, screenWidthPx, safeMarginPx),
                    cornerRadius = collapsedH / 2f,
                    contentAlpha = 0f,
                    contentScale = 0.85f,
                    visible = false
                )
            }

            is IslandState.Idle -> {
                val targetH = dp(app.idleHeightDp).coerceIn(dp(26f), dp(64f))
                if (canCoverStatusBar && pos.coverStatusBarInIdle) {
                    val barBottom = max(statusBarBottomPx, clampedTop + targetH)
                    IslandGeometry(
                        width = screenWidthPx.toFloat(),
                        height = barBottom,
                        top = 0f,
                        centerX = screenWidthPx / 2f,
                        cornerRadius = 0f,
                        contentAlpha = 1f,
                        contentScale = 1f,
                        visible = true,
                        isFullWidthCover = true,
                        contentTop = clampedTop.coerceAtLeast(0f),
                        contentBottom = (clampedTop + targetH).coerceAtMost(barBottom)
                    )
                } else {
                    val targetW = dp(app.idleWidthDp).coerceIn(dp(120f), usableWidth)
                    val radius = app.idleCornerRadiusDp.let { dp(it) }.coerceIn(dp(4f), targetH / 2f)
                    IslandGeometry(
                        width = targetW,
                        height = targetH,
                        top = clampedTop,
                        centerX = clampCenterX(cameraCenterX, targetW, screenWidthPx, safeMarginPx),
                        cornerRadius = radius,
                        contentAlpha = 1f,
                        contentScale = 1f,
                        visible = true
                    )
                }
            }

            is IslandState.Compact -> {
                val targetH = dp(app.compactHeightDp).coerceIn(dp(28f), dp(64f))
                if (canCoverStatusBar && pos.coverStatusBarDuringAlerts) {
                    val cornerR = dp(14f)
                    val barBottom = max(statusBarBottomPx + cornerR, clampedTop + targetH + dp(6f))
                    val radius = cornerR.coerceIn(dp(4f), barBottom / 2f)
                    IslandGeometry(
                        width = screenWidthPx.toFloat(),
                        height = barBottom,
                        top = 0f,
                        centerX = screenWidthPx / 2f,
                        cornerRadius = radius,
                        contentAlpha = 1f,
                        contentScale = 1f,
                        visible = true,
                        isFullWidthCover = true,
                        contentTop = clampedTop.coerceAtLeast(0f),
                        contentBottom = (clampedTop + targetH).coerceAtMost(barBottom - dp(4f))
                    )
                } else {
                    val rawW = usableWidth * (app.compactWidthPercent / 100f)
                    val targetW = rawW.coerceIn(dp(180f), usableWidth)
                    val radius = app.compactCornerRadiusDp.let { dp(it) }.coerceIn(dp(4f), targetH / 2f)
                    IslandGeometry(
                        width = targetW,
                        height = targetH,
                        top = clampedTop,
                        centerX = clampCenterX(cameraCenterX, targetW, screenWidthPx, safeMarginPx),
                        cornerRadius = radius,
                        contentAlpha = 1f,
                        contentScale = 1f,
                        visible = true
                    )
                }
            }

            is IslandState.Expanded -> {
                val maxH = min(dp(app.expandedMaxHeightDp), screenHeightPx * 0.45f)
                val desiredH = if (expandedContentHeightPx > 0f) expandedContentHeightPx else dp(176f)
                val targetH = desiredH.coerceIn(dp(132f), max(dp(132f), maxH))
                if (canCoverStatusBar && pos.coverStatusBarDuringAlerts) {
                    val barBottom = max(statusBarBottomPx + dp(72f), targetH)
                    val radius = dp(app.expandedCornerRadiusDp).coerceIn(dp(12f), barBottom / 2f)
                    IslandGeometry(
                        width = screenWidthPx.toFloat(),
                        height = barBottom,
                        top = 0f,
                        centerX = screenWidthPx / 2f,
                        cornerRadius = radius,
                        contentAlpha = 1f,
                        contentScale = 1f,
                        visible = true,
                        isFullWidthCover = true,
                        contentTop = 0f,
                        contentBottom = barBottom
                    )
                } else {
                    val rawW = usableWidth * (app.expandedWidthPercent / 100f)
                    val targetW = rawW.coerceIn(dp(240f), usableWidth)
                    val radius = dp(app.expandedCornerRadiusDp).coerceIn(dp(12f), targetH / 2f)
                    IslandGeometry(
                        width = targetW,
                        height = targetH,
                        top = clampedTop,
                        centerX = clampCenterX(cameraCenterX, targetW, screenWidthPx, safeMarginPx),
                        cornerRadius = radius,
                        contentAlpha = 1f,
                        contentScale = 1f,
                        visible = true
                    )
                }
            }

            is IslandState.LiveActivity -> {
                if (state.expanded) {
                    val maxH = min(dp(app.expandedMaxHeightDp), screenHeightPx * 0.42f)
                    val desiredH = if (expandedContentHeightPx > 0f) expandedContentHeightPx else dp(156f)
                    val targetH = desiredH.coerceIn(dp(120f), max(dp(120f), maxH))
                    if (canCoverStatusBar && pos.coverStatusBarDuringAlerts) {
                        val barBottom = max(statusBarBottomPx + dp(68f), targetH)
                        val radius = dp(app.expandedCornerRadiusDp).coerceIn(dp(12f), barBottom / 2f)
                        IslandGeometry(
                            width = screenWidthPx.toFloat(),
                            height = barBottom,
                            top = 0f,
                            centerX = screenWidthPx / 2f,
                            cornerRadius = radius,
                            contentAlpha = 1f,
                            contentScale = 1f,
                            visible = true,
                            isFullWidthCover = true,
                            contentTop = 0f,
                            contentBottom = barBottom
                        )
                    } else {
                        val rawW = usableWidth * (app.expandedWidthPercent / 100f)
                        val targetW = rawW.coerceIn(dp(240f), usableWidth)
                        val radius = dp(app.expandedCornerRadiusDp).coerceIn(dp(12f), targetH / 2f)
                        IslandGeometry(
                            width = targetW,
                            height = targetH,
                            top = clampedTop,
                            centerX = clampCenterX(cameraCenterX, targetW, screenWidthPx, safeMarginPx),
                            cornerRadius = radius,
                            contentAlpha = 1f,
                            contentScale = 1f,
                            visible = true
                        )
                    }
                } else {
                    val targetH = dp(app.compactHeightDp).coerceIn(dp(28f), dp(58f))
                    if (canCoverStatusBar && pos.coverStatusBarDuringAlerts) {
                        val cornerR = dp(14f)
                        val barBottom = max(statusBarBottomPx + cornerR, clampedTop + targetH + dp(6f))
                        val radius = cornerR.coerceIn(dp(4f), barBottom / 2f)
                        IslandGeometry(
                            width = screenWidthPx.toFloat(),
                            height = barBottom,
                            top = 0f,
                            centerX = screenWidthPx / 2f,
                            cornerRadius = radius,
                            contentAlpha = 1f,
                            contentScale = 1f,
                            visible = true,
                            isFullWidthCover = true,
                            contentTop = clampedTop.coerceAtLeast(0f),
                            contentBottom = (clampedTop + targetH).coerceAtMost(barBottom - dp(4f))
                        )
                    } else {
                        val rawW = usableWidth * (min(app.compactWidthPercent, 78f) / 100f)
                        val targetW = rawW.coerceIn(dp(190f), usableWidth)
                        val radius = app.compactCornerRadiusDp.let { dp(it) }.coerceIn(dp(4f), targetH / 2f)
                        IslandGeometry(
                            width = targetW,
                            height = targetH,
                            top = clampedTop,
                            centerX = clampCenterX(cameraCenterX, targetW, screenWidthPx, safeMarginPx),
                            cornerRadius = radius,
                            contentAlpha = 1f,
                            contentScale = 1f,
                            visible = true
                        )
                    }
                }
            }

            is IslandState.MultipleActivities -> {
                val targetH = dp(app.compactHeightDp).coerceIn(dp(28f), dp(58f))
                if (canCoverStatusBar && pos.coverStatusBarDuringAlerts) {
                    val cornerR = dp(14f)
                    val barBottom = max(statusBarBottomPx + cornerR, clampedTop + targetH + dp(6f))
                    val radius = cornerR.coerceIn(dp(4f), barBottom / 2f)
                    IslandGeometry(
                        width = screenWidthPx.toFloat(),
                        height = barBottom,
                        top = 0f,
                        centerX = screenWidthPx / 2f,
                        cornerRadius = radius,
                        contentAlpha = 1f,
                        contentScale = 1f,
                        visible = true,
                        isFullWidthCover = true,
                        contentTop = clampedTop.coerceAtLeast(0f),
                        contentBottom = (clampedTop + targetH).coerceAtMost(barBottom - dp(4f))
                    )
                } else {
                    val bubbleSize = dp(app.compactHeightDp).coerceIn(dp(28f), dp(48f))
                    val gap = dp(8f)
                    val maxMainW = usableWidth - bubbleSize - gap
                    val rawW = usableWidth * (min(app.compactWidthPercent, 74f) / 100f)
                    val targetW = rawW.coerceIn(dp(170f), max(dp(170f), maxMainW))
                    val radius = app.compactCornerRadiusDp.let { dp(it) }.coerceIn(dp(4f), targetH / 2f)
                    IslandGeometry(
                        width = targetW,
                        height = targetH,
                        top = clampedTop,
                        centerX = clampCenterX(cameraCenterX, targetW, screenWidthPx, safeMarginPx),
                        cornerRadius = radius,
                        contentAlpha = 1f,
                        contentScale = 1f,
                        visible = true,
                        secondaryWidth = bubbleSize,
                        secondaryAlpha = 1f
                    )
                }
            }
        }
    }

    fun computeZones(
        geometry: IslandGeometry,
        settings: IslandSettings,
        density: Float,
        cutout: CutoutInfo
    ): IslandZones {
        val hPad = (if (geometry.isFullWidthCover) max(settings.appearance.horizontalPaddingDp, 16f) else settings.appearance.horizontalPaddingDp) * density
        val clearance = settings.appearance.cameraClearanceDp * density
        val exclusionWidth = max(
            settings.position.cameraExclusionWidthDp * density,
            if (cutout.hasCutout && cutout.widthPx > 0f) cutout.widthPx else 0f
        ) + settings.position.cameraExclusionPaddingDp * density * 2f

        val exclusionHalf = exclusionWidth / 2f
        val camCenterX = if (cutout.hasCutout && cutout.centerXPx > 0f && settings.position.autoDetectCamera) {
            cutout.centerXPx + settings.position.horizontalOffsetDp * density
        } else {
            geometry.centerX
        }

        val zoneTop = geometry.contentTop
        val zoneBottom = max(zoneTop + 1f, geometry.contentBottom)

        val exclusionRect = RectF(
            camCenterX - exclusionHalf,
            zoneTop,
            camCenterX + exclusionHalf,
            zoneBottom
        )

        val leftStart = geometry.left + hPad
        val leftEnd = (exclusionRect.left - clearance).coerceAtLeast(leftStart)
        val rightStart = (exclusionRect.right + clearance).coerceAtMost(geometry.right - hPad)
        val rightEnd = (geometry.right - hPad).coerceAtLeast(rightStart)

        return IslandZones(
            leftZone = RectF(leftStart, zoneTop, leftEnd, zoneBottom),
            cameraExclusion = exclusionRect,
            rightZone = RectF(rightStart, zoneTop, rightEnd, zoneBottom)
        )
    }

    private fun clampCenterX(
        desiredCenterX: Float,
        width: Float,
        screenWidthPx: Int,
        safeMarginPx: Float
    ): Float {
        val half = width / 2f
        val minCenter = safeMarginPx + half
        val maxCenter = screenWidthPx - safeMarginPx - half
        return if (minCenter <= maxCenter) {
            desiredCenterX.coerceIn(minCenter, maxCenter)
        } else {
            screenWidthPx / 2f
        }
    }

    private fun stateSystemLandscape(state: IslandState): Boolean = when (state) {
        is IslandState.Idle -> state.systemStatus.isLandscape
        is IslandState.Compact -> state.systemStatus.isLandscape
        is IslandState.Expanded -> state.systemStatus.isLandscape
        is IslandState.LiveActivity -> state.systemStatus.isLandscape
        is IslandState.MultipleActivities -> state.systemStatus.isLandscape
        is IslandState.Hidden -> state.systemStatus.isLandscape
    }
}
