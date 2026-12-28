package com.alimuzaffar.lib.widgets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.text.TextPaint
import android.text.TextUtils
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * The text of one button.
 *
 * Drawing text at a new angle makes Android render every glyph again, so while the fan moves the
 * text is drawn from a picture of it that was taken once.
 */
internal class FanMenuLabel(val text: String) {
    private var picture: Bitmap? = null
    private val pictureBounds = Rect()

    /**
     * @param start where the text starts: its left edge, or its right edge if [isRtl]
     * @param room the width after which the text is cut off with an ellipsis
     * @param margin space needed around the characters, for a shadow
     * @param isMoving whether the text is about to be drawn at many different angles
     */
    fun draw(
        canvas: Canvas,
        start: Float,
        centerY: Float,
        room: Float,
        isRtl: Boolean,
        margin: Float,
        isMoving: Boolean,
        textPaint: TextPaint,
        picturePaint: Paint,
    ) {
        val fullWidth = textPaint.measureText(text)
        val shown: String
        val width: Float
        if (fullWidth <= room) {
            shown = text
            width = fullWidth
        } else {
            shown = TextUtils.ellipsize(text, textPaint, room, TextUtils.TruncateAt.END).toString()
            width = textPaint.measureText(shown)
        }
        if (shown.isEmpty()) return
        val x = (if (isRtl) start - width else start).roundToInt().toFloat()
        val baseline = (centerY - (textPaint.ascent() + textPaint.descent()) / 2).roundToInt().toFloat()
        if (!isMoving) {
            canvas.drawText(shown, x, baseline, textPaint)
            return
        }

        val picture = picture ?: takePicture(shown, margin, textPaint).also { picture = it }
        // Tints pictures that only have an alpha channel, the others already have their colors.
        picturePaint.color =
            if (picture.config == Bitmap.Config.ALPHA_8) textPaint.color else Color.BLACK
        canvas.drawBitmap(picture, x + pictureBounds.left, baseline + pictureBounds.top, picturePaint)
    }

    fun releasePicture() {
        picture = null
    }

    private fun takePicture(shown: String, margin: Float, textPaint: TextPaint): Bitmap {
        textPaint.getTextBounds(shown, 0, shown.length, pictureBounds)
        // The extra pixel keeps the edges smooth when the picture is rotated.
        val outset = 1 + ceil(margin).toInt()
        pictureBounds.inset(-outset, -outset)
        // One byte per pixel is enough for text in a single color, but not for emoji.
        val isSingleColor = margin == 0f && !mayHaveColorGlyphs(shown)
        val config = if (isSingleColor) Bitmap.Config.ALPHA_8 else Bitmap.Config.ARGB_8888
        val bitmap = Bitmap.createBitmap(pictureBounds.width(), pictureBounds.height(), config)
        Canvas(bitmap).drawText(
            shown, -pictureBounds.left.toFloat(), -pictureBounds.top.toFloat(), textPaint,
        )
        return bitmap
    }

    /** Surrogates cover most emoji, the ranges those in the basic plane, like stars and hearts. */
    private fun mayHaveColorGlyphs(text: String) =
        text.any { it.isSurrogate() || it in '\u2000'..'\u3300' && it !in '\u2010'..'\u2027' }
}
