package com.example.island

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import android.view.WindowMetrics
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.core.diagnostics.DiagnosticsManager
import com.example.core.diagnostics.OverlayBackendStatus
import com.example.core.model.IslandSettings
import com.example.core.model.IslandState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.ceil
import kotlin.math.floor

class OverlayWindowController(
    private val context: Context,
    private val diagnostics: DiagnosticsManager
) {
    private var activeWindowManager: WindowManager? = null
    private var overlayView: FluidIslandView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isAttached = false

    private var accessibilityWindowManager: WindowManager? = null
    private val _accessibilityAvailable = MutableStateFlow(false)
    val accessibilityAvailable: StateFlow<Boolean> = _accessibilityAvailable.asStateFlow()

    private var currentCutout: CutoutInfo = CutoutInfo()

    val cutoutInfo: CutoutInfo get() = currentCutout

    fun registerAccessibilityWindowManager(wm: WindowManager?) {
        accessibilityWindowManager = wm
        _accessibilityAvailable.value = (wm != null)
    }

    fun attachIfPermitted(
        settings: IslandSettings,
        interactionListener: IslandInteractionListener,
        onCutoutMeasured: (CutoutInfo) -> Unit = {}
    ): Boolean {
        val useA11y = settings.useAccessibilityBackend && accessibilityWindowManager != null
        val targetWm = if (useA11y) {
            accessibilityWindowManager
        } else {
            if (!android.provider.Settings.canDrawOverlays(context)) {
                diagnostics.setActiveBackend(OverlayBackendStatus.NONE)
                return false
            }
            context.getSystemService(WindowManager::class.java)
        }

        if (targetWm == null) {
            diagnostics.setActiveBackend(OverlayBackendStatus.NONE)
            return false
        }

        if (isAttached && activeWindowManager === targetWm) {
            return true
        }

        detach()

        val windowType = if (useA11y) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        }

        val view = FluidIslandView(context, showCalibrationGuide = false).apply {
            this.interactionListener = interactionListener
        }

        val params = WindowManager.LayoutParams(
            10,
            10,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= 30) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            preferredRefreshRate = when (settings.animation.refreshRatePreference) {
                com.example.core.model.RefreshRatePreference.HZ_60 -> 60f
                com.example.core.model.RefreshRatePreference.HZ_120 -> 120f
                com.example.core.model.RefreshRatePreference.AUTO -> 0f
            }
        }

        view.addOnLayoutChangeListener { _, left, _, right, _, _, _, _, _ ->
            if (right - left == layoutParams?.width) {
                view.setWindowOrigin((layoutParams?.x ?: 0).toFloat(), 0f)
            }
        }

        view.onBoundsWindowSync = { bounds, settled ->
            syncWindowBounds(bounds, settled)
        }

        ViewCompat.setOnApplyWindowInsetsListener(view) { _, insets ->
            val displayCutout = insets.displayCutout
            val statusBars = insets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars())
            val rect = displayCutout?.boundingRects?.firstOrNull()
            val measured = if (rect != null && !rect.isEmpty) {
                CutoutInfo(
                    hasCutout = true,
                    centerXPx = rect.exactCenterX(),
                    topPx = rect.top.toFloat(),
                    widthPx = rect.width().toFloat(),
                    heightPx = rect.height().toFloat(),
                    statusBarHeightPx = statusBars.top.toFloat()
                )
            } else {
                CutoutInfo(
                    hasCutout = false,
                    statusBarHeightPx = statusBars.top.toFloat()
                )
            }
            currentCutout = measured
            diagnostics.setCutoutSummary(
                if (measured.hasCutout) {
                    "Detected cx=${measured.centerXPx.toInt()}px, top=${measured.topPx.toInt()}px, ${measured.widthPx.toInt()}x${measured.heightPx.toInt()}px"
                } else {
                    "No cutout reported via insets (statusBar=${measured.statusBarHeightPx.toInt()}px)"
                }
            )
            onCutoutMeasured(measured)
            insets
        }

        return try {
            targetWm.addView(view, params)
            activeWindowManager = targetWm
            overlayView = view
            layoutParams = params
            isAttached = true
            diagnostics.setActiveBackend(
                if (useA11y) OverlayBackendStatus.ACCESSIBILITY_OVERLAY
                else OverlayBackendStatus.APPLICATION_OVERLAY
            )
            diagnostics.recordError(null)
            refreshDisplayMetrics(targetWm)
            true
        } catch (t: Throwable) {
            diagnostics.recordError("OVERLAY_ATTACH_FAILED: ${t.javaClass.simpleName}")
            diagnostics.setActiveBackend(OverlayBackendStatus.NONE)
            false
        }
    }

    fun render(state: IslandState, settings: IslandSettings) {
        val view = overlayView ?: return
        val wm = activeWindowManager
        if (wm != null) refreshDisplayMetrics(wm)
        if (state is IslandState.Hidden) {
            view.visibility = android.view.View.GONE
        } else {
            view.visibility = android.view.View.VISIBLE
            view.renderState(state, settings, snap = false)
        }
    }

    fun refreshConfiguration() {
        val wm = activeWindowManager ?: return
        refreshDisplayMetrics(wm)
    }

    fun refreshClock() {
        overlayView?.redrawClockIfVisible()
    }

    fun detach() {
        val view = overlayView
        val wm = activeWindowManager
        if (isAttached && view != null && wm != null) {
            runCatching { wm.removeViewImmediate(view) }
        }
        isAttached = false
        overlayView = null
        layoutParams = null
        activeWindowManager = null
        diagnostics.setActiveBackend(OverlayBackendStatus.NONE)
    }

    private fun refreshDisplayMetrics(wm: WindowManager) {
        val (w, h) = readScreenSize(wm)
        if (Build.VERSION.SDK_INT >= 30) {
            val metrics: WindowMetrics = wm.currentWindowMetrics
            val cutout = metrics.windowInsets.displayCutout
            val rect = cutout?.boundingRects?.firstOrNull()
            val statusTop = metrics.windowInsets.getInsetsIgnoringVisibility(android.view.WindowInsets.Type.statusBars()).top
            if (rect != null && !rect.isEmpty) {
                currentCutout = CutoutInfo(
                    hasCutout = true,
                    centerXPx = rect.exactCenterX(),
                    topPx = rect.top.toFloat(),
                    widthPx = rect.width().toFloat(),
                    heightPx = rect.height().toFloat(),
                    statusBarHeightPx = statusTop.toFloat()
                )
            } else if (!currentCutout.hasCutout) {
                currentCutout = currentCutout.copy(statusBarHeightPx = statusTop.toFloat())
            }
        }
        overlayView?.updateDisplayMetrics(w, h, currentCutout)
    }

    private fun readScreenSize(wm: WindowManager): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= 30) {
            val bounds = wm.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val dm = context.resources.displayMetrics
            dm.widthPixels to dm.heightPixels
        }
    }

    private fun syncWindowBounds(bounds: RectF, settled: Boolean) {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        val wm = activeWindowManager ?: return
        if (!isAttached) return

        val (maxW, maxH) = readScreenSize(wm)
        val left = floor(bounds.left.toDouble()).toInt().coerceIn(0, (maxW - 1).coerceAtLeast(0))
        val top = 0
        val w = ceil((bounds.right - left).toDouble()).toInt().coerceIn(1, (maxW - left).coerceAtLeast(1))
        val h = ceil(bounds.bottom.toDouble()).toInt().coerceIn(1, maxH)

        val xChanged = params.x != left
        val widthChanged = params.width != w
        val boundsChanged = xChanged || params.y != top || widthChanged || params.height != h

        if (!boundsChanged) {
            view.setWindowOrigin(left.toFloat(), 0f)
            return
        }

        params.x = left
        params.y = top
        params.width = w
        params.height = h
        runCatching { wm.updateViewLayout(view, params) }

        if (!widthChanged) {
            if (xChanged && !settled) {
                view.postOnAnimation { view.setWindowOrigin(left.toFloat(), 0f) }
            } else {
                view.setWindowOrigin(left.toFloat(), 0f)
            }
        }
    }
}
