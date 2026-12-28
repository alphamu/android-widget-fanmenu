package com.alimuzaffar.sample.fanmenu

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.os.Build
import android.os.Looper
import android.widget.ImageButton
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.alimuzaffar.lib.widgets.FanMenuButtons
import java.io.File
import java.time.Duration
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28, 35], qualifiers = "w360dp-h640dp-xhdpi")
class SampleActivityTest {
    @get:Rule
    val rule = createAndroidComposeRule<SampleActivity>()

    private fun save(name: String) {
        rule.waitForIdle()
        val picture = rule.runOnUiThread {
            val root = rule.activity.window.decorView
            Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
                .also { root.draw(Canvas(it)) }
        }
        File("build/frames").apply { mkdirs() }
            .resolve("$name-${Build.VERSION.SDK_INT}.png")
            .outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun `opens both menus`() {
        rule.onNodeWithContentDescription("Menu").performClick()
        save("compose")
        rule.onNodeWithText("Local News").assertExists()

        rule.onNodeWithText("VIEW").performClick()
        rule.waitForIdle()
        val menu = rule.activity.findViewById<FanMenuButtons>(R.id.fan_menu)
        rule.runOnUiThread { rule.activity.findViewById<ImageButton>(R.id.toggle).performClick() }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        save("view")
        assertNotEquals(Typeface.DEFAULT, menu.typeface)
    }
}
