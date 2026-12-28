package com.alimuzaffar.lib.widgets.compose

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val SIZE = 640

private class DotPainter(private val color: Color) : Painter() {
    override val intrinsicSize get() = Size.Unspecified
    override fun DrawScope.onDraw() = drawCircle(color)
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28, 35], qualifiers = "w360dp-h640dp-xhdpi")
class FanMenuTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var expanded by mutableStateOf(false)
    private var selected by mutableStateOf(-1)
    private var direction = LayoutDirection.Ltr
    private val clicks = mutableListOf<Int>()
    private val finished = mutableListOf<Boolean>()
    private var clicksBelow = 0

    private val colors = listOf(
        Color(0xFFC2185B), Color(0xFF1E63E9), Color(0xFF2E7D32), Color(0xFFFF5722), Color(0xFF6A1B9A),
    )
    private val blue = colors[1].toArgb()
    private val items = listOf(
        "Top Stories", "Local News", "Sports \u2605",
        "A label that is much too long to ever fit on one of these buttons",
        "\u0645\u0631\u062D\u0628\u0627",
    ).mapIndexed { i, label ->
        FanMenuItem(
            label, colors[i], DotPainter(Color.LightGray).takeIf { i < 4 }, DotPainter(Color.Yellow),
        )
    }

    private val hingeX get() = if (direction == LayoutDirection.Rtl) 40 + 32f else SIZE - 40 - 32f
    private val hingeY = SIZE - 40 - 32f

    private fun setContent(restoration: StateRestorationTester? = null) {
        val content: @androidx.compose.runtime.Composable () -> Unit = {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                Box(Modifier.size((SIZE / 2).dp).background(Color.White).testTag("root")) {
                    Box(Modifier.fillMaxSize().clickable(null, null) { clicksBelow++ })
                    FanMenu(
                        items = items,
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        onItemClick = { clicks += it; selected = it },
                        modifier = Modifier.fillMaxSize(),
                        selectedIndex = selected,
                        background = Color(0xCCDDDDDD),
                        contentPadding = PaddingValues(start = 10.dp, end = 20.dp, bottom = 20.dp),
                        angleBetweenButtons = 15f,
                        rememberMovedPosition = true,
                        stayingAngles = -30f..50f,
                        onAnimationFinished = { finished += it },
                    )
                }
            }
        }
        if (restoration == null) rule.setContent(content) else restoration.setContent(content)
        rule.waitForIdle()
        frame()
    }

    private fun frame(): Bitmap {
        val bounds = rule.onNodeWithTag("root").fetchSemanticsNode().boundsInWindow
        return rule.runOnUiThread {
            Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888).also {
                val canvas = Canvas(it)
                canvas.translate(-bounds.left, -bounds.top)
                rule.activity.window.decorView.draw(canvas)
            }
        }
    }

    private fun save(name: String, frames: List<Bitmap>) {
        val columns = 4
        val rows = (frames.size + columns - 1) / columns
        val sheet = Bitmap.createBitmap(
            columns * (SIZE + 8), rows * (SIZE + 8), Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(sheet)
        frames.forEachIndexed { i, it ->
            canvas.drawBitmap(it, (i % columns) * (SIZE + 8f), (i / columns) * (SIZE + 8f), null)
        }
        File("build/frames").apply { mkdirs() }
            .resolve("$name-${Build.VERSION.SDK_INT}.png")
            .outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Frames 64 ms apart, to look at after the test. */
    private fun film(name: String, count: Int = 12, change: () -> Unit): List<Bitmap> {
        rule.mainClock.autoAdvance = false
        change()
        rule.waitForIdle()
        val frames = List(count) { rule.mainClock.advanceTimeBy(64); frame() }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        save(name, frames)
        return frames
    }

    private fun toggle() {
        rule.runOnUiThread { expanded = !expanded }
        rule.waitForIdle()
    }

    private fun pointAt(degrees: Float, distance: Float = 420f): Offset {
        val angle = Math.toRadians(degrees.toDouble())
        val dx = (cos(angle) * distance).toFloat()
        val x = if (direction == LayoutDirection.Rtl) hingeX + dx else hingeX - dx
        return Offset(x, hingeY - (sin(angle) * distance).toFloat())
    }

    private fun tap(position: Offset) {
        rule.onNodeWithTag("root").performTouchInput { click(position) }
        rule.waitForIdle()
    }

    private fun drag(from: Float, to: Float, release: Boolean = true) {
        rule.onNodeWithTag("root").performTouchInput {
            val start = from - 2.5f // The touch slop does not move the fan.
            down(pointAt(start))
            for (i in 1..40) moveTo(pointAt(start + (to - start) * i / 40))
            if (release) up()
        }
    }

    private fun colorAt(frame: Bitmap, degrees: Float) =
        pointAt(degrees, 300f).let { frame.getPixel(it.x.toInt(), it.y.toInt()) }

    private fun buttonCount() = rule.onAllNodes(hasClickAction() and hasAnyLabel()).fetchSemanticsNodes().size

    private fun hasAnyLabel() = items.map { hasText(it.label) }.reduce { a, b -> a or b }

    @Test
    fun `opens and closes`() {
        setContent()
        val closed = frame()
        val opening = film("open") { rule.runOnUiThread { expanded = true } }
        assertEquals(blue, colorAt(opening.last(), 15f))
        assertTrue(opening.last().sameAs(frame()))
        val closing = film("close") { rule.runOnUiThread { expanded = false } }
        assertTrue(closing.last().sameAs(closed))
        assertEquals(listOf(true, false), finished)
    }

    @Test
    fun `mirrored for right to left`() {
        direction = LayoutDirection.Rtl
        setContent()
        val frames = film("open-rtl") { rule.runOnUiThread { expanded = true } }
        assertEquals(blue, colorAt(frames.last(), 15f))
        for (i in 0..4) tap(pointAt(i * 15f))
        assertEquals(listOf(0, 1, 2, 3, 4), clicks)
        drag(0f, 30f)
        rule.waitForIdle()
        save("dragged-rtl", listOf(frame()))
        assertEquals(blue, colorAt(frame(), 45f))
    }

    @Test
    fun `reverses when toggled halfway`() {
        setContent()
        rule.mainClock.autoAdvance = false
        toggle()
        rule.mainClock.advanceTimeBy(300)
        toggle()
        rule.mainClock.advanceTimeBy(1000)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(listOf(false), finished)
        assertEquals(0, buttonCount())
        toggle()
        assertEquals(blue, colorAt(frame(), 15f))
    }

    @Test
    fun `every button can be clicked`() {
        setContent()
        toggle()
        for (i in 0..4) tap(pointAt(i * 15f))
        assertEquals(listOf(0, 1, 2, 3, 4), clicks)
        assertTrue(expanded)
        assertEquals(0, clicksBelow)
        rule.onNode(hasText(items[4].label)).assertIsSelected()
        save("selected", listOf(frame()))
    }

    @Test
    fun `touches next to the buttons close it, and pass through while it is closed`() {
        setContent()
        tap(Offset(20f, 20f))
        assertEquals(1, clicksBelow)
        toggle()
        tap(Offset(20f, 20f))
        assertEquals(1, clicksBelow)
        assertFalse(expanded)
        tap(Offset(20f, 20f))
        assertEquals(2, clicksBelow)
        assertTrue(clicks.isEmpty())
    }

    @Test
    fun `follows the finger and stays within the limits`() {
        setContent()
        toggle()
        drag(0f, 30f)
        rule.waitForIdle()
        assertEquals(blue, colorAt(frame(), 45f))
        assertTrue(clicks.isEmpty())
        tap(pointAt(45f))
        assertEquals(listOf(1), clicks)

        drag(30f, 75f, release = false)
        rule.waitForIdle()
        assertEquals(blue, colorAt(frame(), 90f))
        film("bounce-back") { rule.onNodeWithTag("root").performTouchInput { up() } }
        assertEquals(blue, colorAt(frame(), 15f))
    }

    @Test
    fun `restores the moved position`() {
        val restoration = StateRestorationTester(rule)
        expanded = true
        setContent(restoration)
        drag(0f, 30f)
        rule.waitForIdle()
        val before = frame()
        restoration.emulateSavedInstanceStateRestore()
        rule.waitForIdle()
        assertTrue(before.sameAs(frame()))
        // Closing the menu forgets the position.
        toggle()
        toggle()
        assertEquals(blue, colorAt(frame(), 15f))
    }

    @Test
    fun `screen readers find the buttons only while it is open`() {
        setContent()
        assertEquals(0, buttonCount())
        toggle()
        assertEquals(5, buttonCount())
        rule.onNode(hasText("Local News")).performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(1), clicks)
        rule.mainClock.autoAdvance = false
        toggle()
        rule.mainClock.advanceTimeBy(48)
        assertEquals(0, buttonCount())
        rule.mainClock.autoAdvance = true
    }
}
