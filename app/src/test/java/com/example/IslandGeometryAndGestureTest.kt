package com.example

import com.example.core.model.*
import com.example.island.CutoutInfo
import com.example.island.GestureDecision
import com.example.island.IslandGeometryCalculator
import com.example.island.IslandGestureClassifier
import org.junit.Assert.*
import org.junit.Test

class IslandGeometryAndGestureTest {

    @Test
    fun `camera anchor remains centered and zones never overlap camera exclusion`() {
        val settings = IslandSettings()
        val cutout = CutoutInfo(
            hasCutout = true,
            centerXPx = 540f,
            topPx = 30f,
            widthPx = 60f,
            heightPx = 60f,
            statusBarHeightPx = 100f
        )

        val idle = IslandGeometryCalculator.computeTarget(
            state = IslandState.Idle(SystemStatus()),
            settings = settings,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            density = 3f,
            cutout = cutout
        )
        val compact = IslandGeometryCalculator.computeTarget(
            state = IslandState.Compact(
                IslandNotification("k", "p", "a", "s", "t", "m", 0L, null, null, null, 3, null, false, false, false, false),
                SystemStatus()
            ),
            settings = settings,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            density = 3f,
            cutout = cutout
        )
        val expanded = IslandGeometryCalculator.computeTarget(
            state = IslandState.Expanded(
                IslandNotification("k", "p", "a", "s", "t", "m", 0L, null, null, null, 3, null, false, false, false, false),
                SystemStatus()
            ),
            settings = settings,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            density = 3f,
            cutout = cutout
        )

        assertEquals(540f, idle.centerX, 1f)
        assertEquals(540f, compact.centerX, 1f)
        assertEquals(540f, expanded.centerX, 1f)
        assertTrue(idle.isFullWidthCover)
        assertTrue(compact.isFullWidthCover)
        assertEquals(1080f, idle.width, 0.1f)
        assertEquals(1080f, compact.width, 0.1f)
        assertTrue(compact.height > idle.height)
        assertTrue(compact.bottom - compact.cornerRadius >= cutout.statusBarHeightPx)
        assertTrue(expanded.height > compact.height)

        val floatingSettings = settings.copy(
            position = settings.position.copy(
                coverStatusBarInIdle = false,
                coverStatusBarDuringAlerts = false
            )
        )
        val floatingIdle = IslandGeometryCalculator.computeTarget(
            state = IslandState.Idle(SystemStatus()),
            settings = floatingSettings,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            density = 3f,
            cutout = cutout
        )
        val floatingCompact = IslandGeometryCalculator.computeTarget(
            state = IslandState.Compact(
                IslandNotification("k", "p", "a", "s", "t", "m", 0L, null, null, null, 3, null, false, false, false, false),
                SystemStatus()
            ),
            settings = floatingSettings,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            density = 3f,
            cutout = cutout
        )
        assertTrue(floatingCompact.width > floatingIdle.width)

        val zones = IslandGeometryCalculator.computeZones(compact, settings, 3f, cutout)
        assertTrue(zones.leftZone.right <= zones.cameraExclusion.left)
        assertTrue(zones.rightZone.left >= zones.cameraExclusion.right)
    }

    @Test
    fun `fallback compatibility mode positions island below status bar`() {
        val settings = IslandSettings(
            position = PositionSettings(compatibilityMode = CompatibilityMode.FALLBACK)
        )
        val cutout = CutoutInfo(hasCutout = true, centerXPx = 540f, topPx = 24f, widthPx = 60f, heightPx = 60f, statusBarHeightPx = 110f)
        val idle = IslandGeometryCalculator.computeTarget(
            state = IslandState.Idle(SystemStatus()),
            settings = settings,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            density = 3f,
            cutout = cutout
        )
        assertTrue(idle.top >= 110f)
    }

    @Test
    fun `top offset allows moving pill edge down or up to 0dp and status bar cover spans full width`() {
        val cutout = CutoutInfo(hasCutout = true, centerXPx = 540f, topPx = 30f, widthPx = 60f, heightPx = 60f, statusBarHeightPx = 100f)

        val floatingSettings = IslandSettings(
            position = PositionSettings(
                coverStatusBarDuringAlerts = false,
                coverStatusBarInIdle = false,
                verticalOffsetDp = -20f
            )
        )
        val flushTopIdle = IslandGeometryCalculator.computeTarget(
            state = IslandState.Idle(SystemStatus()),
            settings = floatingSettings,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            density = 3f,
            cutout = cutout
        )
        assertEquals(0f, flushTopIdle.top, 0.5f)
        assertFalse(flushTopIdle.isFullWidthCover)

        val pushedDownSettings = IslandSettings(
            position = PositionSettings(
                coverStatusBarDuringAlerts = false,
                coverStatusBarInIdle = false,
                verticalOffsetDp = 16f
            )
        )
        val pushedDownCompact = IslandGeometryCalculator.computeTarget(
            state = IslandState.Compact(
                IslandNotification("k", "p", "a", "s", "t", "m", 0L, null, null, null, 3, null, false, false, false, false),
                SystemStatus()
            ),
            settings = pushedDownSettings,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            density = 3f,
            cutout = cutout
        )
        assertTrue(pushedDownCompact.top > flushTopIdle.top)

        val coverSettings = IslandSettings(
            position = PositionSettings(
                coverStatusBarDuringAlerts = true,
                coverStatusBarInIdle = true,
                verticalOffsetDp = 16f
            )
        )
        val coveredIdle = IslandGeometryCalculator.computeTarget(
            state = IslandState.Idle(SystemStatus()),
            settings = coverSettings,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            density = 3f,
            cutout = cutout
        )
        assertTrue(coveredIdle.isFullWidthCover)
        assertEquals(0f, coveredIdle.top, 0.1f)
        assertEquals(1080f, coveredIdle.width, 0.1f)
        assertTrue(coveredIdle.height >= 100f)
        assertTrue(coveredIdle.contentTop > 0f)
    }

    @Test
    fun `gesture classifier differentiates swipe up, swipe right, and tap`() {
        assertEquals(
            GestureDecision.SWIPE_UP,
            IslandGestureClassifier.classifyRelease(
                dxPx = 4f,
                dyPx = -90f,
                velocityXPxPerSec = 0f,
                velocityYPxPerSec = -200f,
                touchSlopPx = 24f,
                swipeUpThresholdPx = 72f,
                velocityThresholdPxPerSec = 1350f
            )
        )
        assertEquals(
            GestureDecision.SWIPE_RIGHT,
            IslandGestureClassifier.classifyRelease(
                dxPx = 110f,
                dyPx = 5f,
                velocityXPxPerSec = 500f,
                velocityYPxPerSec = 0f,
                touchSlopPx = 24f,
                swipeUpThresholdPx = 72f,
                velocityThresholdPxPerSec = 1350f
            )
        )
        assertEquals(
            GestureDecision.TAP,
            IslandGestureClassifier.classifyRelease(
                dxPx = 5f,
                dyPx = -4f,
                velocityXPxPerSec = 10f,
                velocityYPxPerSec = 10f,
                touchSlopPx = 24f,
                swipeUpThresholdPx = 72f,
                velocityThresholdPxPerSec = 1350f
            )
        )
    }
}
