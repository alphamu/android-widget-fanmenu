package com.alimuzaffar.lib.widgets

import android.R as AndroidR
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.TypedArray
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Parcelable
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.SoundEffectConstants
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityEvent
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.Button
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.os.BundleCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.customview.widget.ExploreByTouchHelper
import com.alimuzaffar.lib.widgets.fanmenu.R
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * A menu whose buttons grow out of the bottom end corner and then open like a fan.
 *
 * It is a TextView only for its text attributes: size, color, typeface and so on apply to the
 * labels of the buttons.
 *
 * The menu is open when the view is visible. [animateIn], [animateOut] and [toggleShow] animate
 * between the two, `setVisibility` opens or closes it at once.
 */
public open class FanMenuButtons @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = AndroidR.attr.textViewStyle,
) : AppCompatTextView(context, attrs, defStyleAttr) {

    public fun interface OnFanClickListener {
        public fun onFanButtonClicked(index: Int)
    }

    public interface OnFanAnimationListener {
        public fun onAnimateInStarted()
        public fun onAnimateOutStarted()
        public fun onAnimateInFinished()
        public fun onAnimateOutFinished()
    }

    private class FanButton(val label: FanMenuLabel, val color: Int, val icon: Drawable?)

    private val buttons: List<FanButton>
    private val animationDuration: Long
    private val angleBetweenButtons: Int
    private val iconPadding: Float
    private val buttonHeight: Float
    private val isTouchMovementEnabled: Boolean
    private val remembersMovedPosition: Boolean
    private val minBounceBackAngle: Int
    private val maxBounceBackAngle: Int

    private var clickListener: OnFanClickListener? = null
    private var animationListener: OnFanAnimationListener? = null
    private var selectedIndex = -1

    private var isOpen = visibility == VISIBLE

    /** How much of their length the buttons have, from 0 to 1. */
    private var grow = if (isOpen) 1f else 0f

    /** How far the fan is open, from 0 (all buttons on top of each other) to 1. */
    private var spread = grow

    private var backgroundAlpha = grow

    /** How far the fan was moved by touch, in degrees. */
    private var movedAngle = 0f

    /** Opens or closes the menu, null when that is done. */
    private var toggling: Animator? = null

    /** Returns the fan from where it was moved to, null when that is done. */
    private var bounce: Animator? = null

    private val dp = resources.displayMetrics.density
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val picturePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val accessibility = ButtonAccessibility()

    init {
        val ta = context.obtainStyledAttributes(attrs, R.styleable.FanMenuButtons, defStyleAttr, 0)
        try {
            buttons = readButtons(ta)
            animationDuration = ta.getInt(R.styleable.FanMenuButtons_fanAnimationDuration, 200).toLong()
            angleBetweenButtons = ta.getInt(R.styleable.FanMenuButtons_fanAngleBetweenButtons, 10)
            iconPadding = ta.getDimension(R.styleable.FanMenuButtons_fanLeftDrawablePadding, 8 * dp)
            buttonHeight = ta.getDimension(R.styleable.FanMenuButtons_fanButtonHeight, 32 * dp)
            isTouchMovementEnabled =
                ta.getBoolean(R.styleable.FanMenuButtons_fanEnableTouchMovement, true)
            remembersMovedPosition =
                ta.getBoolean(R.styleable.FanMenuButtons_fanRememberMovedPosition, false)
            minBounceBackAngle = ta.getInt(R.styleable.FanMenuButtons_fanMinBounceBackAngle, -1000)
            maxBounceBackAngle = ta.getInt(R.styleable.FanMenuButtons_fanMaxBounceBackAngle, 1000)
        } finally {
            ta.recycle()
        }
        ViewCompat.setAccessibilityDelegate(this, accessibility)
    }

    private fun readButtons(ta: TypedArray): List<FanButton> {
        val labelsId = ta.getResourceId(R.styleable.FanMenuButtons_fanMenuLabels, 0)
        val colorsId = ta.getResourceId(R.styleable.FanMenuButtons_fanButtonColors, 0)
        val iconsId = ta.getResourceId(R.styleable.FanMenuButtons_fanLeftDrawable, 0)
        val labels = when {
            labelsId != 0 -> resources.getStringArray(labelsId)
            isInEditMode -> Array(4) { "Submenu ${it + 1}" }
            else -> emptyArray()
        }
        val colors = if (colorsId != 0) resources.obtainTypedArray(colorsId) else null
        val icons = if (iconsId != 0) resources.obtainTypedArray(iconsId) else null
        try {
            return labels.mapIndexed { i, label ->
                FanButton(
                    label = FanMenuLabel(label),
                    color = colors?.takeIf { it.length() > 0 }
                        ?.let { it.getColor(i % it.length(), Color.TRANSPARENT) }
                        ?: if (isInEditMode) Color.GRAY else Color.TRANSPARENT,
                    icon = icons?.takeIf { i < it.length() }?.getDrawable(i),
                )
            }
        } finally {
            colors?.recycle()
            icons?.recycle()
        }
    }

    public fun setOnFanButtonClickListener(listener: OnFanClickListener?) {
        clickListener = listener
        accessibility.invalidateRoot()
    }

    public fun setOnFanAnimationListener(listener: OnFanAnimationListener?) {
        animationListener = listener
    }

    // region Opening and closing

    /** Opens the menu if it is closed or closing, and closes it otherwise. */
    public fun toggleShow() {
        if (isOpen) animateOut() else animateIn()
    }

    public fun animateIn() {
        if (isOpen) return
        isOpen = true
        super.setVisibility(VISIBLE)
        animationListener?.onAnimateInStarted()
        animateToggle()
    }

    public fun animateOut() {
        if (!isOpen) return
        isOpen = false
        animationListener?.onAnimateOutStarted()
        animateToggle()
    }

    /** Opens or closes the menu without an animation. */
    override fun setVisibility(visibility: Int) {
        isOpen = visibility == VISIBLE
        cancelAnimations()
        showEnd()
        super.setVisibility(visibility)
    }

    private fun showEnd() {
        val amount = if (isOpen) 1f else 0f
        grow = amount
        spread = amount
        setBackgroundAlpha(amount)
        if (!isOpen) {
            movedAngle = 0f
            releasePictures() // Hidden views are not drawn, which is what does this otherwise.
        }
        accessibility.invalidateRoot()
        invalidate()
    }

    private fun setBackgroundAlpha(alpha: Float) {
        backgroundAlpha = alpha
        // Not mutating it would fade every view that uses the same background.
        background?.mutate()?.alpha = (alpha * 255).roundToInt()
    }

    private fun cancelAnimations() {
        val running = listOfNotNull(toggling, bounce)
        toggling = null
        bounce = null
        isDragging = false
        running.forEach { it.cancel() }
    }

    /** Starts from wherever the previous animation got to, if there still is one. */
    private fun animateToggle() {
        cancelAnimations()
        accessibility.invalidateRoot()
        setBackgroundAlpha(backgroundAlpha)

        val opening = isOpen
        val target = if (opening) 1f else 0f
        val growing = animator(
            grow, target, if (opening) DecelerateInterpolator() else AccelerateInterpolator(),
        ) { grow = it }
        val spreading = animator(
            spread, target, if (opening) OvershootInterpolator() else DecelerateInterpolator(),
        ) { spread = it }
        val fading = animator(backgroundAlpha, target, LinearInterpolator(), ::setBackgroundAlpha)
        val first = if (opening) growing else spreading
        val second = if (opening) spreading else growing

        val set = AnimatorSet()
        set.play(first).with(fading)
        set.play(second).after(first)
        set.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (toggling !== animation) return // Interrupted.
                toggling = null
                showEnd()
                if (opening) {
                    animationListener?.onAnimateInFinished()
                } else {
                    super@FanMenuButtons.setVisibility(GONE)
                    animationListener?.onAnimateOutFinished()
                }
            }
        })
        toggling = set
        set.start()
    }

    private fun animator(
        from: Float,
        to: Float,
        interpolator: TimeInterpolator,
        update: (Float) -> Unit,
    ): ValueAnimator = ValueAnimator.ofFloat(from, to).apply {
        duration = if (from == to) 0 else animationDuration
        this.interpolator = interpolator
        addUpdateListener {
            update(it.animatedValue as Float)
            invalidate()
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        toggling?.end()
        bounce?.end()
    }

    // endregion

    // region Drawing

    private val isRtl get() = layoutDirection == LAYOUT_DIRECTION_RTL
    private val hingeX
        get() = if (isRtl) paddingLeft + buttonHeight / 2 else width - paddingRight - buttonHeight / 2
    private val hingeY get() = height - paddingBottom - buttonHeight / 2

    /** From the horizontal, upwards. */
    private fun angleOf(index: Int) = index * angleBetweenButtons * spread + movedAngle

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            resolveSizeAndState(
                paddingLeft + paddingRight + suggestedMinimumWidth, widthMeasureSpec, 0,
            ),
            resolveSizeAndState(
                paddingTop + paddingBottom + suggestedMinimumHeight, heightMeasureSpec, 0,
            ),
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas) // Also gives the paint its current color.
        val isMoving = toggling != null || bounce != null || isDragging
        if (!isMoving) releasePictures()

        // As long as the fan is folded, the last button hides all others.
        val first = if (spread == 0f) buttons.lastIndex.coerceAtLeast(0) else 0
        for (i in first until buttons.size) {
            canvas.save()
            canvas.rotate(if (isRtl) -angleOf(i) else angleOf(i), hingeX, hingeY)
            drawButton(canvas, i, isMoving)
            canvas.restore()
        }
    }

    /** Draws the button horizontally, the icon being furthest away from the pivot. */
    private fun drawButton(canvas: Canvas, index: Int, isMoving: Boolean) {
        val button = buttons[index]
        val fullLength = (width - paddingLeft - paddingRight).toFloat()
        val length = fullLength * grow
        val left = if (isRtl) paddingLeft.toFloat() else width - paddingRight - length
        val right = left + length
        val top = hingeY - buttonHeight / 2
        val bottom = top + buttonHeight
        val radius = buttonHeight / 2

        fillPaint.color = button.color
        fillPaint.style = Paint.Style.FILL
        canvas.drawRoundRect(left, top, right, bottom, radius, radius, fillPaint)
        if (accessibility.keyboardFocusedVirtualViewId == index) {
            fillPaint.color = currentTextColor
            fillPaint.style = Paint.Style.STROKE
            fillPaint.strokeWidth = 2 * dp
            canvas.drawRoundRect(
                left + dp, top + dp, right - dp, bottom - dp, radius - dp, radius - dp, fillPaint,
            )
        }

        if (grow < 1f) canvas.clipRect(left, top, right, bottom)
        button.icon?.let {
            val iconLeft = if (isRtl) right - buttonHeight else left
            it.setBounds(
                (iconLeft + dp).roundToInt(), (top + dp).roundToInt(),
                (iconLeft + buttonHeight - dp).roundToInt(), (bottom - dp).roundToInt(),
            )
            it.draw(canvas)
        }
        val indent = iconPadding + if (button.icon != null) buttonHeight else 0f
        button.label.draw(
            canvas = canvas,
            start = if (isRtl) right - indent else left + indent,
            centerY = hingeY,
            room = fullLength - indent - iconPadding,
            isRtl = isRtl,
            margin = if (shadowRadius > 0) shadowRadius + max(abs(shadowDx), abs(shadowDy)) else 0f,
            isMoving = isMoving,
            textPaint = paint,
            picturePaint = picturePaint,
        )
    }

    private fun releasePictures() = buttons.forEach { it.label.releasePicture() }

    // endregion

    // region Touch

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    /** Buttons are easier to hit when they react to touches slightly outside of them. */
    private val touchMargin = max(1f, (48 * dp - buttonHeight) / 2)

    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var isTap = false
    private var isDragging = false

    /** The touched button, the one on top if there are several, or else a very close one. */
    private fun buttonAt(x: Float, y: Float): Int {
        val dx = if (isRtl) hingeX - x else x - hingeX
        val dy = y - hingeY
        val far = -(width - paddingLeft - paddingRight - buttonHeight / 2)
        var closest = -1
        var closestDistance = touchMargin
        for (i in buttons.indices.reversed()) {
            // The position as it would be if the button was horizontal.
            val angle = Math.toRadians(angleOf(i).toDouble()).toFloat()
            val alongX = dx * cos(angle) + dy * sin(angle)
            val alongY = dy * cos(angle) - dx * sin(angle)
            val distance = max(
                max(far - alongX, alongX - buttonHeight / 2), max(abs(alongY) - buttonHeight / 2, 0f),
            )
            if (distance < closestDistance) {
                closest = i
                closestDistance = distance
            }
        }
        return closest
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (clickListener == null || !isOpen || toggling != null) return false
        val x = event.x
        val y = event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                bounce?.let {
                    bounce = null
                    it.cancel()
                }
                downX = x
                downY = y
                isTap = true
            }
            MotionEvent.ACTION_MOVE -> {
                if (isTap && hypot(x - downX, y - downY) > touchSlop) {
                    isTap = false
                    isDragging = isTouchMovementEnabled
                    if (isDragging) parent?.requestDisallowInterceptTouchEvent(true)
                } else if (isDragging) {
                    moveFan(x, y)
                }
                lastX = x
                lastY = y
            }
            MotionEvent.ACTION_UP -> {
                isDragging = false
                if (isTap) {
                    val index = buttonAt(downX, downY)
                    if (index >= 0) {
                        playSoundEffect(SoundEffectConstants.CLICK)
                        click(index)
                    } else {
                        animateOut()
                    }
                }
                bounceBack()
            }
            MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                bounceBack()
            }
        }
        return true
    }

    /** Turns the fan so that it follows the finger. */
    private fun moveFan(x: Float, y: Float) {
        val fromHingeX = if (isRtl) hingeX - x else x - hingeX
        val fromHingeY = y - hingeY
        val dx = if (isRtl) lastX - x else x - lastX
        val dy = y - lastY
        val radius = hypot(fromHingeX, fromHingeY).coerceAtLeast(1f)
        val sideways = (fromHingeX * dy - fromHingeY * dx) / radius
        // Right next to the pivot, the smallest movement would spin the fan around.
        val angle = sideways / max(radius, 2 * buttonHeight)
        movedAngle += Math.toDegrees(angle.toDouble()).toFloat()
        invalidate()
    }

    /** Where the fan stays when it is let go of. */
    private fun restingAngle(): Float {
        val stays = remembersMovedPosition && movedAngle >= minBounceBackAngle &&
            movedAngle <= maxBounceBackAngle
        return if (stays) movedAngle else 0f
    }

    private fun bounceBack() {
        invalidate()
        if (!isOpen || toggling != null || movedAngle == restingAngle()) return
        val animator = ValueAnimator.ofFloat(movedAngle, 0f)
        animator.startDelay = animationDuration / 2
        animator.interpolator = OvershootInterpolator()
        animator.addUpdateListener {
            movedAngle = it.animatedValue as Float
            invalidate()
        }
        animator.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (bounce === animation) {
                    bounce = null
                    accessibility.invalidateRoot()
                    invalidate()
                }
            }
        })
        bounce = animator
        animator.start()
    }

    private fun click(index: Int) {
        select(index)
        accessibility.sendEventForVirtualView(index, AccessibilityEvent.TYPE_VIEW_CLICKED)
        clickListener?.onFanButtonClicked(index)
    }

    private fun select(index: Int) {
        selectedIndex = index
        buttons.forEachIndexed { i, button ->
            button.icon?.state =
                if (i == index) intArrayOf(AndroidR.attr.state_selected) else intArrayOf()
        }
        invalidate()
    }

    // endregion

    // region Accessibility and keyboard

    override fun dispatchHoverEvent(event: MotionEvent): Boolean =
        accessibility.dispatchHoverEvent(event) || super.dispatchHoverEvent(event)

    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        accessibility.dispatchKeyEvent(event) || super.dispatchKeyEvent(event)

    override fun onFocusChanged(focused: Boolean, direction: Int, previouslyFocusedRect: Rect?) {
        super.onFocusChanged(focused, direction, previouslyFocusedRect)
        accessibility.onFocusChanged(focused, direction, previouslyFocusedRect)
    }

    /** Presents each button as if it was a view of its own. */
    private inner class ButtonAccessibility : ExploreByTouchHelper(this@FanMenuButtons) {
        override fun getVirtualViewAt(x: Float, y: Float): Int {
            val index = if (isOpen) buttonAt(x, y) else -1
            return if (index >= 0) index else INVALID_ID
        }

        override fun getVisibleVirtualViews(virtualViewIds: MutableList<Int>) {
            if (isOpen) virtualViewIds.addAll(buttons.indices)
        }

        override fun onPopulateNodeForVirtualView(id: Int, node: AccessibilityNodeInfoCompat) {
            val button = buttons.getOrNull(id)
            node.className = Button::class.java.name
            node.text = button?.label?.text ?: ""
            node.isSelected = id == selectedIndex
            node.setBoundsInParent(boundsOf(id))
            if (isOpen && clickListener != null) {
                node.isClickable = true
                node.addAction(AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK)
            }
        }

        override fun onPerformActionForVirtualView(id: Int, action: Int, arguments: Bundle?): Boolean {
            val canClick = isOpen && clickListener != null && id in buttons.indices
            if (action != AccessibilityNodeInfoCompat.ACTION_CLICK || !canClick) return false
            click(id)
            return true
        }

        override fun onVirtualViewKeyboardFocusChanged(virtualViewId: Int, hasFocus: Boolean) {
            invalidate()
        }
    }

    /** The upright rectangle around the button. */
    private fun boundsOf(index: Int): Rect {
        val top = hingeY - buttonHeight / 2
        val bounds = RectF(
            paddingLeft.toFloat(), top, (width - paddingRight).toFloat(), top + buttonHeight,
        )
        Matrix().apply {
            setRotate(if (isRtl) -angleOf(index) else angleOf(index), hingeX, hingeY)
            mapRect(bounds)
        }
        return Rect().also(bounds::roundOut)
    }

    // endregion

    // region Saved state

    override fun onSaveInstanceState(): Parcelable = Bundle().apply {
        putParcelable(STATE_SUPER, super.onSaveInstanceState())
        putBoolean(STATE_OPEN, isOpen)
        putFloat(STATE_ANGLE, restingAngle())
        putInt(STATE_SELECTED, selectedIndex)
    }

    override fun onRestoreInstanceState(state: Parcelable?) {
        if (state !is Bundle) {
            super.onRestoreInstanceState(state)
            return
        }
        super.onRestoreInstanceState(
            BundleCompat.getParcelable(state, STATE_SUPER, Parcelable::class.java),
        )
        val wasOpen = state.getBoolean(STATE_OPEN)
        if (wasOpen != isOpen) visibility = if (wasOpen) VISIBLE else GONE
        movedAngle = if (wasOpen) state.getFloat(STATE_ANGLE) else 0f
        val selected = state.getInt(STATE_SELECTED, -1)
        if (selected >= 0) select(selected)
    }

    private companion object {
        const val STATE_SUPER = "super"
        const val STATE_OPEN = "open"
        const val STATE_ANGLE = "angle"
        const val STATE_SELECTED = "selected"
    }

    // endregion
}
