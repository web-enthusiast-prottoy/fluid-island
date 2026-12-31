package com.example.island

import android.os.Looper
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.FloatValueHolder
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import com.example.core.model.AnimationSettings

class IslandAnimationEngine(
    private val onFrameUpdate: (IslandGeometry) -> Unit,
    private val onSettled: () -> Unit = {}
) {
    private var current = IslandGeometry(visible = false)
    private var target = IslandGeometry(visible = false)
    private var initialized = false

    private val widthHolder = FloatValueHolder(0f)
    private val heightHolder = FloatValueHolder(0f)
    private val topHolder = FloatValueHolder(0f)
    private val centerXHolder = FloatValueHolder(0f)
    private val radiusHolder = FloatValueHolder(0f)
    private val alphaHolder = FloatValueHolder(1f)
    private val scaleHolder = FloatValueHolder(1f)
    private val secondaryWidthHolder = FloatValueHolder(0f)
    private val secondaryAlphaHolder = FloatValueHolder(0f)

    private var widthSpring: SpringAnimation? = null
    private var heightSpring: SpringAnimation? = null
    private var topSpring: SpringAnimation? = null
    private var centerXSpring: SpringAnimation? = null
    private var radiusSpring: SpringAnimation? = null
    private var alphaSpring: SpringAnimation? = null
    private var scaleSpring: SpringAnimation? = null
    private var secondaryWidthSpring: SpringAnimation? = null
    private var secondaryAlphaSpring: SpringAnimation? = null

    private var dragOverrideActive = false

    val currentGeometry: IslandGeometry get() = current

    fun isRunning(): Boolean {
        return listOfNotNull(
            widthSpring, heightSpring, topSpring, centerXSpring,
            radiusSpring, alphaSpring, scaleSpring,
            secondaryWidthSpring, secondaryAlphaSpring
        ).any { it.isRunning }
    }

    fun snapTo(geometry: IslandGeometry) {
        cancelAll()
        initialized = true
        current = geometry
        target = geometry
        syncHolders(geometry)
        onFrameUpdate(current)
        onSettled()
    }

    fun applyDragProgress(
        baseGeometry: IslandGeometry,
        idleGeometry: IslandGeometry,
        upwardDragPx: Float,
        resistance: Float
    ) {
        dragOverrideActive = true
        cancelAll()
        val progress = (upwardDragPx / 180f).coerceIn(0f, 1f)
        val damped = progress * (1f - resistance * 0.45f)
        val interpolated = IslandGeometry(
            width = lerp(baseGeometry.width, idleGeometry.width, damped),
            height = lerp(baseGeometry.height, idleGeometry.height, damped),
            top = (baseGeometry.top - upwardDragPx * 0.14f).coerceAtLeast(idleGeometry.top - 12f),
            centerX = baseGeometry.centerX,
            cornerRadius = lerp(baseGeometry.cornerRadius, idleGeometry.cornerRadius, damped),
            contentAlpha = (1f - damped * 1.15f).coerceIn(0f, 1f),
            contentScale = lerp(1f, 0.92f, damped),
            visible = true,
            secondaryWidth = lerp(baseGeometry.secondaryWidth, 0f, damped),
            secondaryAlpha = (1f - damped * 1.3f).coerceIn(0f, 1f),
            isFullWidthCover = baseGeometry.isFullWidthCover,
            contentTop = baseGeometry.contentTop,
            contentBottom = baseGeometry.contentBottom
        )
        current = interpolated
        syncHolders(interpolated)
        onFrameUpdate(current)
    }

    fun animateTo(
        newTarget: IslandGeometry,
        settings: AnimationSettings,
        systemReducedMotion: Boolean = false
    ) {
        dragOverrideActive = false
        if (initialized && !dragOverrideActive && roughlySameGeometry(target, newTarget)) {
            target = newTarget
            if (!isRunning()) {
                current = newTarget
                onFrameUpdate(current)
            }
            return
        }
        target = newTarget

        if (!initialized || (settings.respectReducedMotion && systemReducedMotion) || Looper.myLooper() == null) {
            snapTo(newTarget)
            return
        }

        ensureSprings()

        val stiffness = (settings.stiffness / settings.speedScale.coerceIn(0.4f, 2.0f)).coerceIn(150f, 1600f)
        val damping = settings.dampingRatio.coerceIn(0.45f, 1.0f)

        val alphaStiffness = (stiffness * 1.35f).coerceIn(250f, 1800f)
        val alphaDamping = 0.96f

        configureAndStart(widthSpring!!, stiffness, damping, newTarget.width)
        configureAndStart(heightSpring!!, stiffness, damping, newTarget.height)
        configureAndStart(topSpring!!, stiffness, damping, newTarget.top)
        configureAndStart(centerXSpring!!, stiffness, damping, newTarget.centerX)
        configureAndStart(radiusSpring!!, stiffness, damping, newTarget.cornerRadius)
        configureAndStart(alphaSpring!!, alphaStiffness, alphaDamping, newTarget.contentAlpha)
        configureAndStart(scaleSpring!!, stiffness, damping, newTarget.contentScale)
        configureAndStart(secondaryWidthSpring!!, stiffness, damping, newTarget.secondaryWidth)
        configureAndStart(secondaryAlphaSpring!!, alphaStiffness, alphaDamping, newTarget.secondaryAlpha)
    }

    fun cancelAll() {
        listOfNotNull(
            widthSpring, heightSpring, topSpring, centerXSpring,
            radiusSpring, alphaSpring, scaleSpring,
            secondaryWidthSpring, secondaryAlphaSpring
        ).forEach { it.cancel() }
    }

    private fun ensureSprings() {
        if (widthSpring != null) return

        val updateListener = DynamicAnimation.OnAnimationUpdateListener { _, _, _ ->
            if (!dragOverrideActive) {
                val curTop = topHolder.value
                val curHeight = heightHolder.value.coerceAtLeast(0f)
                val curContentTop = if (target.isFullWidthCover) target.contentTop else curTop
                val curContentBottom = if (target.isFullWidthCover) target.contentBottom.coerceAtMost(curTop + curHeight) else curTop + curHeight
                current = IslandGeometry(
                    width = widthHolder.value.coerceAtLeast(0f),
                    height = curHeight,
                    top = curTop,
                    centerX = centerXHolder.value,
                    cornerRadius = radiusHolder.value.coerceAtLeast(0f),
                    contentAlpha = alphaHolder.value.coerceIn(0f, 1f),
                    contentScale = scaleHolder.value.coerceIn(0.75f, 1.15f),
                    visible = target.visible || alphaHolder.value > 0.02f,
                    secondaryWidth = secondaryWidthHolder.value.coerceAtLeast(0f),
                    secondaryAlpha = secondaryAlphaHolder.value.coerceIn(0f, 1f),
                    isFullWidthCover = target.isFullWidthCover,
                    contentTop = curContentTop,
                    contentBottom = curContentBottom.coerceAtLeast(curContentTop + 1f)
                )
                onFrameUpdate(current)
            }
        }

        val endListener = DynamicAnimation.OnAnimationEndListener { _, _, _, _ ->
            if (!isRunning() && !dragOverrideActive) {
                current = target
                onFrameUpdate(current)
                onSettled()
            }
        }

        widthSpring = createSpring(widthHolder, 0.5f, updateListener, endListener)
        heightSpring = createSpring(heightHolder, 0.5f, updateListener, endListener)
        topSpring = createSpring(topHolder, 0.5f, updateListener, endListener)
        centerXSpring = createSpring(centerXHolder, 0.5f, updateListener, endListener)
        radiusSpring = createSpring(radiusHolder, 0.5f, updateListener, endListener)
        alphaSpring = createSpring(alphaHolder, 0.005f, updateListener, endListener)
        scaleSpring = createSpring(scaleHolder, 0.005f, updateListener, endListener)
        secondaryWidthSpring = createSpring(secondaryWidthHolder, 0.5f, updateListener, endListener)
        secondaryAlphaSpring = createSpring(secondaryAlphaHolder, 0.005f, updateListener, endListener)
    }

    private fun createSpring(
        holder: FloatValueHolder,
        minVisibleChange: Float,
        updateListener: DynamicAnimation.OnAnimationUpdateListener?,
        endListener: DynamicAnimation.OnAnimationEndListener
    ): SpringAnimation {
        return SpringAnimation(holder).apply {
            spring = SpringForce().apply {
                stiffness = 450f
                dampingRatio = 0.82f
            }
            minimumVisibleChange = minVisibleChange
            if (updateListener != null) addUpdateListener(updateListener)
            addEndListener(endListener)
        }
    }

    private fun configureAndStart(
        springAnim: SpringAnimation,
        stiffness: Float,
        dampingRatio: Float,
        finalValue: Float
    ) {
        springAnim.spring.stiffness = stiffness
        springAnim.spring.dampingRatio = dampingRatio
        springAnim.animateToFinalPosition(finalValue)
    }

    private fun syncHolders(g: IslandGeometry) {
        widthHolder.value = g.width
        heightHolder.value = g.height
        topHolder.value = g.top
        centerXHolder.value = g.centerX
        radiusHolder.value = g.cornerRadius
        alphaHolder.value = g.contentAlpha
        scaleHolder.value = g.contentScale
        secondaryWidthHolder.value = g.secondaryWidth
        secondaryAlphaHolder.value = g.secondaryAlpha
    }

    private fun roughlySameGeometry(a: IslandGeometry, b: IslandGeometry): Boolean {
        return a.visible == b.visible &&
            a.isFullWidthCover == b.isFullWidthCover &&
            kotlin.math.abs(a.width - b.width) < 0.5f &&
            kotlin.math.abs(a.height - b.height) < 0.5f &&
            kotlin.math.abs(a.top - b.top) < 0.5f &&
            kotlin.math.abs(a.centerX - b.centerX) < 0.5f &&
            kotlin.math.abs(a.cornerRadius - b.cornerRadius) < 0.5f &&
            kotlin.math.abs(a.contentAlpha - b.contentAlpha) < 0.01f &&
            kotlin.math.abs(a.secondaryWidth - b.secondaryWidth) < 0.5f &&
            kotlin.math.abs(a.contentTop - b.contentTop) < 0.5f &&
            kotlin.math.abs(a.contentBottom - b.contentBottom) < 0.5f
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
