package com.alimuzaffar.lib.widgets

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import com.alimuzaffar.lib.widgets.fanmenu.R
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Robolectric can not render on these versions, this checks that no newer API is called. It does not
 * support API 23, which is left to lint.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24, 25])
class FanMenuButtonsOldestAndroidTest {
    private lateinit var menu: FanMenuButtons

    private fun run(frames: Int) = repeat(frames) {
        menu.measure(
            View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
        )
        menu.layout(0, 0, 400, 400)
        menu.draw(Canvas(Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(40))
    }

    private fun touch(action: Int, x: Float, y: Float) =
        menu.dispatchTouchEvent(MotionEvent.obtain(0, 0, action, x, y, 0))

    @Test
    fun `opens, clicks, drags and closes`() {
        val activity = Robolectric.buildActivity(Activity::class.java).get()
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        menu = LayoutInflater.from(activity).inflate(R.layout.fan_menu_test, null) as FanMenuButtons
        activity.setContentView(menu)
        var clicked = -1
        menu.setOnFanButtonClickListener { clicked = it }
        menu.toggleShow()
        run(15)
        touch(MotionEvent.ACTION_DOWN, 100f, 364f)
        touch(MotionEvent.ACTION_UP, 100f, 364f)
        assertEquals(0, clicked)
        touch(MotionEvent.ACTION_DOWN, 100f, 364f)
        for (i in 1..20) touch(MotionEvent.ACTION_MOVE, 100f, 364f - i * 15)
        run(1)
        touch(MotionEvent.ACTION_UP, 100f, 64f)
        run(15)
        menu.toggleShow()
        run(15)
        assertEquals(View.GONE, menu.visibility)
    }
}
