package com.example.island

import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.core.model.IslandAction
import kotlin.math.roundToInt

sealed interface InteractiveHitTarget {
    data class NotificationAction(val action: IslandAction) : InteractiveHitTarget
    data object OpenNotification : InteractiveHitTarget
    data object MediaPrevious : InteractiveHitTarget
    data object MediaPlayPause : InteractiveHitTarget
    data object MediaNext : InteractiveHitTarget
    data object TimerPlayPause : InteractiveHitTarget
    data object TimerStop : InteractiveHitTarget
    data object FlashlightToggle : InteractiveHitTarget
}

data class HitRegion(
    val rect: RectF,
    val target: InteractiveHitTarget
)

class IslandContentLayoutCache {
    private var lastKey: String? = null
    private var lastWidth: Int = -1
    private var cachedLayout: StaticLayout? = null

    val hitRegions = mutableListOf<HitRegion>()

    fun clearHits() {
        hitRegions.clear()
    }

    fun findHit(x: Float, y: Float): InteractiveHitTarget? {
        return hitRegions.firstOrNull { it.rect.contains(x, y) }?.target
    }

    fun getOrCreateExpandedLayout(
        key: String,
        text: String,
        paint: TextPaint,
        widthPx: Int
    ): StaticLayout {
        val safeW = widthPx.coerceAtLeast(40)
        val existing = cachedLayout
        if (existing != null && lastKey == key && lastWidth == safeW && existing.text.toString() == text) {
            return existing
        }
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, safeW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.12f)
            .setIncludePad(false)
            .build()
        lastKey = key
        lastWidth = safeW
        cachedLayout = layout
        return layout
    }

    fun estimateExpandedHeight(
        key: String,
        text: String,
        paint: TextPaint,
        widthPx: Int,
        headerHeightPx: Float,
        actionsRowHeightPx: Float,
        paddingPx: Float
    ): Float {
        val layout = getOrCreateExpandedLayout(key, text, paint, widthPx)
        val textH = layout.height.toFloat()
        return (headerHeightPx + textH + actionsRowHeightPx + paddingPx).roundToInt().toFloat()
    }
}
