package com.alimuzaffar.lib.widgets

import android.animation.ValueAnimator
import android.app.Activity
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Build
import android.os.Looper
import android.os.Parcelable
import android.os.SystemClock
import android.util.SparseArray
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import android.widget.FrameLayout
import com.alimuzaffar.lib.widgets.fanmenu.R
import java.io.File
import java.time.Duration
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.util.ReflectionHelpers

private const val WIDTH = 640
private const val HEIGHT = 640

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28, 35], qualifiers = "xhdpi")
class FanMenuButtonsTest {
    private lateinit var activity: Activity
    private lateinit var parent: FrameLayout
    private lateinit var below: View
    private lateinit var menu: FanMenuButtons
    private val clicks = mutableListOf<Int>()
    private val events = mutableListOf<String>()
    private var clicksBelow = 0

    // The padding is in the layout, the test runs at two pixels per dp.
    private val hingeY = HEIGHT - 40 - 32f
    private val hingeX get() = if (menu.layoutDirection == View.LAYOUT_DIRECTION_RTL) 40 + 32f else WIDTH - 40 - 32f

    @Before
    fun setUp() {
        // Makes animations take their real time, and not finish as soon as the looper is idle.
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(10))
        val controller = Robolectric.buildActivity(Activity::class.java)
        activity = controller.get()
        activity.applicationInfo.flags = activity.applicationInfo.flags or ApplicationInfo.FLAG_SUPPORTS_RTL
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        controller.setup()
        parent = FrameLayout(activity)
        below = View(activity).apply { setOnClickListener { clicksBelow++ } }
        parent.addView(below)
        menu = inflate()
        parent.addView(menu)
        activity.setContentView(parent, FrameLayout.LayoutParams(WIDTH, HEIGHT))
        frame()
    }

    private fun inflate(): FanMenuButtons {
        val view = LayoutInflater.from(activity).inflate(R.layout.fan_menu_test, parent, false)
        return (view as FanMenuButtons).apply {
            setOnFanButtonClickListener { clicks += it }
            setOnFanAnimationListener(object : FanMenuButtons.OnFanAnimationListener {
                override fun onAnimateInStarted() { events += "in" }
                override fun onAnimateOutStarted() { events += "out" }
                override fun onAnimateInFinished() { events += "opened" }
                override fun onAnimateOutFinished() { events += "closed" }
            })
        }
    }

    private fun frame(): Bitmap {
        shadowOf(Looper.getMainLooper()).idle()
        parent.measure(
            View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY),
        )
        parent.layout(0, 0, WIDTH, HEIGHT)
        return Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888).also {
            it.eraseColor(Color.WHITE)
            parent.draw(Canvas(it))
        }
    }

    private fun advance(millis: Long) = repeat((millis / 10).toInt()) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(10))
    }

    private fun save(name: String, frames: List<Bitmap>) {
        val columns = 4
        val rows = (frames.size + columns - 1) / columns
        val sheet = Bitmap.createBitmap(
            columns * (WIDTH + 8), rows * (HEIGHT + 8), Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(sheet)
        frames.forEachIndexed { i, it ->
            canvas.drawBitmap(
                it, (i % columns) * (WIDTH + 8f), (i / columns) * (HEIGHT + 8f), null,
            )
        }
        File("build/frames").apply { mkdirs() }
            .resolve("$name-${Build.VERSION.SDK_INT}.png")
            .outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Frames 60 ms apart, to look at after the test. */
    private fun film(name: String, count: Int = 9): List<Bitmap> {
        val frames = List(count) { i -> if (i > 0) advance(60); frame() }
        save(name, frames)
        return frames
    }

    private fun open() {
        menu.visibility = View.VISIBLE
        frame()
    }

    /** A point on the button at this many degrees upwards from the horizontal. */
    private fun pointAt(degrees: Float, distance: Float = 420f): Pair<Float, Float> {
        val angle = Math.toRadians(degrees.toDouble())
        val dx = (cos(angle) * distance).toFloat()
        val x = if (menu.layoutDirection == View.LAYOUT_DIRECTION_RTL) hingeX + dx else hingeX - dx
        return x to hingeY - (sin(angle) * distance).toFloat()
    }

    private var downTime = 0L

    private fun touch(action: Int, point: Pair<Float, Float>) {
        if (action == MotionEvent.ACTION_DOWN) downTime = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(
            downTime, SystemClock.uptimeMillis(), action, point.first, point.second, 0,
        )
        parent.dispatchTouchEvent(event)
        event.recycle()
    }

    private fun tap(point: Pair<Float, Float>) {
        touch(MotionEvent.ACTION_DOWN, point)
        touch(MotionEvent.ACTION_UP, point)
        advance(20)
    }

    private fun drag(from: Float, to: Float, release: Boolean = true) {
        val start = from - 2.5f // The touch slop does not move the fan.
        touch(MotionEvent.ACTION_DOWN, pointAt(start))
        for (i in 1..40) touch(MotionEvent.ACTION_MOVE, pointAt(start + (to - start) * i / 40))
        if (release) touch(MotionEvent.ACTION_UP, pointAt(to))
    }

    private fun colorAt(frame: Bitmap, degrees: Float) =
        pointAt(degrees, 270f).let { (x, y) -> frame.getPixel(x.toInt(), y.toInt()) }

    private val blue = Color.parseColor("#1E63E9")

    @Test
    fun `opens like it looks without animation`() {
        val closed = frame()
        menu.toggleShow()
        val frames = film("open")
        assertEquals(listOf("in", "opened"), events)
        open()
        assertTrue(frames.last().sameAs(frame()))
        assertFalse(frames[1].sameAs(closed))
        assertEquals(blue, colorAt(frames.last(), 15f))
    }

    @Test
    fun `closes`() {
        val closed = frame()
        open()
        menu.toggleShow()
        val frames = film("close")
        assertEquals(View.GONE, menu.visibility)
        assertEquals(listOf("out", "closed"), events)
        assertTrue(frames.last().sameAs(closed))
        // Can be opened again.
        menu.toggleShow()
        advance(500)
        assertEquals(blue, colorAt(frame(), 15f))
    }

    @Test
    fun `mirrored for right to left`() {
        parent.layoutDirection = View.LAYOUT_DIRECTION_RTL
        frame()
        assertEquals(View.LAYOUT_DIRECTION_RTL, menu.layoutDirection)
        menu.toggleShow()
        val frames = film("open-rtl")
        assertEquals(blue, colorAt(frames.last(), 15f))
        for (i in 0..4) tap(pointAt(i * 15f))
        assertEquals(listOf(0, 1, 2, 3, 4), clicks)
        drag(0f, 20f)
        save("dragged-rtl", listOf(frame()))
        assertEquals(blue, colorAt(frame(), 35f))
    }

    @Test
    fun `reverses when toggled halfway`() {
        menu.toggleShow()
        frame()
        advance(300)
        val before = frame()
        menu.toggleShow()
        val after = frame()
        save("reversed", listOf(before, after))
        var different = 0
        for (x in 0 until WIDTH step 4) for (y in 0 until HEIGHT step 4) {
            if (abs(Color.red(before.getPixel(x, y)) - Color.red(after.getPixel(x, y))) > 40) different++
        }
        assertTrue("$different", different < 100)
        advance(500)
        assertEquals(listOf("in", "out", "closed"), events)
        assertEquals(View.GONE, menu.visibility)
    }

    @Test
    fun `text does not jump when the animation ends`() {
        open()
        touch(MotionEvent.ACTION_DOWN, pointAt(0f))
        touch(MotionEvent.ACTION_MOVE, pointAt(10f))
        val moving = frame() // Dragging, but not moved from its place yet.
        touch(MotionEvent.ACTION_UP, pointAt(10f))
        val still = frame()
        save("moving-and-still", listOf(moving, still))
        var different = 0
        for (x in 0 until WIDTH) for (y in 0 until HEIGHT) {
            if (abs(Color.green(moving.getPixel(x, y)) - Color.green(still.getPixel(x, y))) > 140) different++
        }
        assertFalse(moving.sameAs(still))
        assertTrue("$different", different < 100)
    }

    @Test
    fun `every button can be clicked`() {
        open()
        for (i in 0..4) tap(pointAt(i * 15f))
        assertEquals(listOf(0, 1, 2, 3, 4), clicks)
        // A slow tap is a click as well.
        touch(MotionEvent.ACTION_DOWN, pointAt(15f))
        advance(600)
        touch(MotionEvent.ACTION_UP, pointAt(15f))
        assertEquals(1, clicks.last())
        assertEquals(View.VISIBLE, menu.visibility)
        assertEquals(0, clicksBelow)
        save("selected", listOf(frame()))
    }

    @Test
    fun `touches next to the buttons close it, and pass through while it is closed`() {
        tap(20f to 20f)
        assertEquals(1, clicksBelow)
        open()
        tap(20f to 20f)
        assertEquals(1, clicksBelow)
        advance(500)
        assertEquals(View.GONE, menu.visibility)
        tap(20f to 20f)
        assertEquals(2, clicksBelow)
        assertTrue(clicks.isEmpty())
    }

    @Test
    fun `follows the finger and stays within the limits`() {
        open()
        drag(0f, 30f)
        val moved = frame()
        assertEquals(blue, colorAt(moved, 45f))
        advance(1000)
        assertTrue(frame().sameAs(moved))
        assertTrue(clicks.isEmpty())
        tap(pointAt(45f))
        assertEquals(listOf(1), clicks)

        drag(30f, 75f, release = false)
        assertEquals(blue, colorAt(frame(), 90f))
        touch(MotionEvent.ACTION_UP, pointAt(75f))
        film("bounce-back")
        advance(500)
        assertEquals(blue, colorAt(frame(), 15f))
    }

    @Test
    fun `can be caught while it bounces back`() {
        open()
        val start = frame()
        drag(0f, 60f)
        advance(150)
        val caught = pointAt(20f)
        touch(MotionEvent.ACTION_DOWN, caught)
        val held = frame()
        advance(500)
        assertTrue(held.sameAs(frame()))
        // It was caught within the limits, so it stays there.
        touch(MotionEvent.ACTION_CANCEL, caught)
        advance(500)
        assertTrue(held.sameAs(frame()))
        assertFalse(held.sameAs(start))
    }

    @Test
    fun `restores its state`() {
        open()
        tap(pointAt(15f))
        drag(0f, 20f)
        val before = frame()
        val state = SparseArray<Parcelable>()
        parent.saveHierarchyState(state)
        parent.removeView(menu)
        menu = inflate()
        parent.addView(menu)
        parent.restoreHierarchyState(state)
        assertTrue(before.sameAs(frame()))
    }

    @Test
    fun `resizes`() {
        open()
        val before = frame()
        parent.measure(
            View.MeasureSpec.makeMeasureSpec(HEIGHT * 2, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
        )
        parent.layout(0, 0, HEIGHT * 2, 400)
        parent.draw(Canvas(Bitmap.createBitmap(HEIGHT * 2, 400, Bitmap.Config.ARGB_8888)))
        assertTrue(before.sameAs(frame()))
    }

    @Test
    fun `does not animate when animations are turned off`() {
        ReflectionHelpers.callStaticMethod<Unit>(
            ValueAnimator::class.java, "setDurationScale",
            ReflectionHelpers.ClassParameter.from(Float::class.java, 0f),
        )
        menu.toggleShow()
        advance(50)
        assertEquals(blue, colorAt(frame(), 15f))
        menu.toggleShow()
        advance(50)
        assertEquals(View.GONE, menu.visibility)
    }

    @Test
    fun `takes the text attributes from the layout`() {
        assertEquals(32f, menu.textSize)
        assertEquals(Color.WHITE, menu.currentTextColor)
        assertEquals(Typeface.SERIF, menu.typeface)
    }

    @Test
    fun `without any attributes`() {
        val empty = FanMenuButtons(activity)
        parent.addView(empty)
        empty.animateIn()
        advance(500)
        frame()
        empty.animateOut()
        advance(500)
        frame()
    }

    @Test
    @Suppress("DEPRECATION")
    fun `screen readers find and click the buttons only while it is open`() {
        val provider = menu.accessibilityNodeProvider
        val host = AccessibilityNodeProvider.HOST_VIEW_ID
        assertEquals(0, provider.createAccessibilityNodeInfo(host)!!.childCount)
        open()
        assertEquals(5, provider.createAccessibilityNodeInfo(host)!!.childCount)

        val node = provider.createAccessibilityNodeInfo(1)!!
        assertEquals("Local News", node.text.toString())
        assertEquals("android.widget.Button", node.className)
        assertTrue(node.isClickable)
        val bounds = Rect().also(node::getBoundsInParent)
        val (x, y) = pointAt(15f)
        assertTrue(bounds.contains(x.toInt(), y.toInt()))

        assertTrue(provider.performAction(1, AccessibilityNodeInfo.ACTION_CLICK, null))
        assertEquals(listOf(1), clicks)
        assertTrue(provider.createAccessibilityNodeInfo(1)!!.isSelected)

        menu.toggleShow()
        assertFalse(provider.performAction(1, AccessibilityNodeInfo.ACTION_CLICK, null))
        assertEquals(0, provider.createAccessibilityNodeInfo(host)!!.childCount)
    }

    @Test
    fun `can be used with a keyboard`() {
        open()
        menu.isFocusableInTouchMode = true // The test runs in touch mode.
        assertTrue(menu.requestFocus(View.FOCUS_DOWN))
        for (key in listOf(KeyEvent.KEYCODE_TAB, KeyEvent.KEYCODE_ENTER)) {
            menu.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
            menu.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
        }
        save("keyboard", listOf(frame()))
        assertEquals(1, clicks.size)
    }
}
