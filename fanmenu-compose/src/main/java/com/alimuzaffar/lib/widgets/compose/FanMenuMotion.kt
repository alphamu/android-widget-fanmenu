package com.alimuzaffar.lib.widgets.compose

import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import kotlin.math.max
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Everything about a [FanMenu] that moves. Only read while drawing, so moving never recomposes. */
internal class FanMenuMotion(expanded: Boolean, movedAngle: Float) {
    private val initial = if (expanded) 1f else 0f

    /** How much of their length the buttons have, from 0 to 1. */
    val grow = Animatable(initial)

    /** How far the fan is open, from 0 (all buttons on top of each other) to 1. */
    val spread = Animatable(initial)

    val background = Animatable(initial)

    /** How far the fan was moved by touch, in degrees. */
    val movedAngle = Animatable(movedAngle)

    var isDragging by mutableStateOf(false)

    val isMoving
        get() = isDragging || grow.isRunning || spread.isRunning || movedAngle.isRunning

    /**
     * Starts from wherever the previous animation got to, if it was interrupted.
     *
     * @return whether there was anything to animate
     */
    suspend fun toggle(expanded: Boolean, durationMillis: Int): Boolean {
        val target = if (expanded) 1f else 0f
        if (grow.value == target && spread.value == target) return false
        movedAngle.stop()
        coroutineScope {
            launch { background.animateTo(target, tween(durationMillis)) }
            if (expanded) {
                grow.animateIfNeeded(target, durationMillis, Decelerate)
                spread.animateIfNeeded(target, durationMillis, Overshoot)
            } else {
                spread.animateIfNeeded(target, durationMillis, Decelerate)
                grow.animateIfNeeded(target, durationMillis, Accelerate)
            }
        }
        if (!expanded) movedAngle.snapTo(0f)
        return true
    }

    private suspend fun Animatable<Float, *>.animateIfNeeded(
        target: Float,
        durationMillis: Int,
        easing: Easing,
    ) {
        if (value != target) animateTo(target, tween(durationMillis, easing = easing))
    }

    suspend fun bounceBack(delayMillis: Int) {
        movedAngle.animateTo(0f, tween(BOUNCE_MILLIS, delayMillis, Overshoot))
    }

    /**
     * Turns the fan so that it follows the finger.
     *
     * @param position of the finger, relative to the pivot of a fan that opens to the left
     */
    suspend fun drag(position: Offset, change: Offset, minRadius: Float) {
        val radius = position.getDistance().coerceAtLeast(1f)
        val sideways = (position.x * change.y - position.y * change.x) / radius
        // Right next to the pivot, the smallest movement would spin the fan around.
        val angle = sideways / max(radius, minRadius)
        movedAngle.snapTo(movedAngle.value + Math.toDegrees(angle.toDouble()).toFloat())
    }

    private companion object {
        const val BOUNCE_MILLIS = 300
        val Accelerate = Easing(AccelerateInterpolator()::getInterpolation)
        val Decelerate = Easing(DecelerateInterpolator()::getInterpolation)
        val Overshoot = Easing(OvershootInterpolator()::getInterpolation)
    }
}
