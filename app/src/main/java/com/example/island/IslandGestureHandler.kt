package com.example.island

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import kotlin.math.abs

enum class GestureDecision {
    NONE,
    TAP,
    DOUBLE_TAP,
    LONG_PRESS,
    SWIPE_UP,
    SWIPE_DOWN,
    SWIPE_LEFT,
    SWIPE_RIGHT
}

object IslandGestureClassifier {

    fun classifyRelease(
        dxPx: Float,
        dyPx: Float,
        velocityXPxPerSec: Float,
        velocityYPxPerSec: Float,
        touchSlopPx: Float,
        swipeUpThresholdPx: Float,
        velocityThresholdPxPerSec: Float
    ): GestureDecision {
        val absX = abs(dxPx)
        val absY = abs(dyPx)

        // Vertical swipe takes priority if vertical displacement exceeds horizontal
        if (absY >= absX && (absY >= swipeUpThresholdPx || abs(velocityYPxPerSec) >= velocityThresholdPxPerSec)) {
            return if (dyPx < 0 || velocityYPxPerSec < -velocityThresholdPxPerSec) {
                GestureDecision.SWIPE_UP
            } else {
                GestureDecision.SWIPE_DOWN
            }
        }

        // Horizontal swipe
        val horizontalThreshold = swipeUpThresholdPx * 1.25f
        if (absX > absY && (absX >= horizontalThreshold || abs(velocityXPxPerSec) >= velocityThresholdPxPerSec)) {
            return if (dxPx < 0 || velocityXPxPerSec < -velocityThresholdPxPerSec) {
                GestureDecision.SWIPE_LEFT
            } else {
                GestureDecision.SWIPE_RIGHT
            }
        }

        // Tap if within touch slop
        if (absX < touchSlopPx && absY < touchSlopPx) {
            return GestureDecision.TAP
        }

        return GestureDecision.NONE
    }
}

class IslandGestureHandler(
    context: Context,
    private val onUpwardDrag: (upwardDistancePx: Float) -> Unit,
    private val onDragCanceled: () -> Unit,
    private val onGesture: (GestureDecision, MotionEvent?) -> Unit
) {
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val longPressTimeoutMs = ViewConfiguration.getLongPressTimeout().toLong()
    private val doubleTapTimeoutMs = ViewConfiguration.getDoubleTapTimeout().toLong()
    private val density = context.resources.displayMetrics.density
    private val handler = Handler(Looper.getMainLooper())

    private var velocityTracker: VelocityTracker? = null
    private var downX = 0f
    private var downY = 0f
    private var isDragging = false
    private var isUpwardDragging = false
    private var longPressTriggered = false
    private var lastTapTimestamp = 0L
    private var pendingSingleTapRunnable: Runnable? = null

    private var swipeUpThresholdDp = 24f
    private var dismissVelocityThresholdDp = 450f
    private var doubleTapEnabled = false

    fun updateThresholds(
        swipeUpDp: Float,
        dismissVelocityDpPerSec: Float,
        hasDoubleTapAction: Boolean
    ) {
        swipeUpThresholdDp = swipeUpDp
        dismissVelocityThresholdDp = dismissVelocityDpPerSec
        doubleTapEnabled = hasDoubleTapAction
    }

    private val longPressRunnable = Runnable {
        if (!isDragging) {
            longPressTriggered = true
            pendingSingleTapRunnable?.let { handler.removeCallbacks(it) }
            onGesture(GestureDecision.LONG_PRESS, null)
        }
    }

    fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                isDragging = false
                isUpwardDragging = false
                longPressTriggered = false
                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain().apply { addMovement(event) }
                handler.removeCallbacks(longPressRunnable)
                handler.postDelayed(longPressRunnable, longPressTimeoutMs)
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                velocityTracker?.addMovement(event)
                val dx = event.x - downX
                val dy = event.y - downY
                if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                    isDragging = true
                    handler.removeCallbacks(longPressRunnable)
                }
                if (isDragging && dy < -touchSlop && abs(dy) >= abs(dx)) {
                    isUpwardDragging = true
                    onUpwardDrag((-dy).coerceAtLeast(0f))
                }
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                // Multi-pointer cancels drag safely
                handler.removeCallbacks(longPressRunnable)
                if (isUpwardDragging) {
                    isUpwardDragging = false
                    onDragCanceled()
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longPressRunnable)
                velocityTracker?.addMovement(event)
                velocityTracker?.computeCurrentVelocity(1000)
                val vx = velocityTracker?.xVelocity ?: 0f
                val vy = velocityTracker?.yVelocity ?: 0f
                velocityTracker?.recycle()
                velocityTracker = null

                if (longPressTriggered) return true

                val decision = IslandGestureClassifier.classifyRelease(
                    dxPx = event.x - downX,
                    dyPx = event.y - downY,
                    velocityXPxPerSec = vx,
                    velocityYPxPerSec = vy,
                    touchSlopPx = touchSlop,
                    swipeUpThresholdPx = swipeUpThresholdDp * density,
                    velocityThresholdPxPerSec = dismissVelocityThresholdDp * density
                )

                if (isUpwardDragging && decision != GestureDecision.SWIPE_UP) {
                    onDragCanceled()
                }
                isUpwardDragging = false

                when (decision) {
                    GestureDecision.TAP -> handleTap(event)
                    GestureDecision.NONE -> {
                        if (isDragging) onDragCanceled()
                    }
                    else -> onGesture(decision, event)
                }
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressRunnable)
                velocityTracker?.recycle()
                velocityTracker = null
                if (isUpwardDragging) {
                    isUpwardDragging = false
                    onDragCanceled()
                }
                return true
            }
        }
        return false
    }

    private fun handleTap(event: MotionEvent) {
        val now = System.currentTimeMillis()
        if (!doubleTapEnabled) {
            onGesture(GestureDecision.TAP, event)
            return
        }
        if (now - lastTapTimestamp <= doubleTapTimeoutMs) {
            pendingSingleTapRunnable?.let { handler.removeCallbacks(it) }
            lastTapTimestamp = 0L
            onGesture(GestureDecision.DOUBLE_TAP, event)
        } else {
            lastTapTimestamp = now
            val copy = MotionEvent.obtain(event)
            val runnable = Runnable {
                onGesture(GestureDecision.TAP, copy)
                copy.recycle()
            }
            pendingSingleTapRunnable = runnable
            handler.postDelayed(runnable, doubleTapTimeoutMs)
        }
    }
}
