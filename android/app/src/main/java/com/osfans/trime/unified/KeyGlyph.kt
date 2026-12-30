// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect

/** Share the same optical center on a custom-drawn key and a number-pad button. */
internal class KeyGlyph {
    private val ink = Rect()
    private val icon = Path()
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    // Use the same bounded icon box on the letter and number keyboards.
    // A font glyph can otherwise grow wider than a narrow key at 200% text scale.
    private fun drawBackspace(canvas: Canvas, paint: Paint, size: Float) {
        val u = size / 24f
        stroke.color = paint.color
        stroke.strokeWidth = 1.85f * u
        icon.rewind()
        icon.moveTo(-10*u, 0f)
        icon.lineTo(-5*u, -6.5f*u)
        icon.quadTo(-4.5f*u, -7*u, -3.5f*u, -7*u)
        icon.lineTo(8*u, -7*u)
        icon.quadTo(10*u, -7*u, 10*u, -5*u)
        icon.lineTo(10*u, 5*u)
        icon.quadTo(10*u, 7*u, 8*u, 7*u)
        icon.lineTo(-3.5f*u, 7*u)
        icon.quadTo(-4.5f*u, 7*u, -5*u, 6.5f*u)
        icon.close()
        icon.moveTo(-0.5f*u, -2.5f*u)
        icon.lineTo(4.5f*u, 2.5f*u)
        icon.moveTo(-0.5f*u, 2.5f*u)
        icon.lineTo(4.5f*u, -2.5f*u)
        canvas.drawPath(icon, stroke)
    }

    private fun drawReturn(canvas: Canvas, paint: Paint, size: Float) {
        val u = size / 24f
        stroke.color = paint.color
        stroke.strokeWidth = 2.1f * u
        icon.rewind()
        icon.moveTo(9*u, -7*u)
        icon.lineTo(9*u, 0f)
        icon.quadTo(9*u, 2*u, 7*u, 2*u)
        icon.lineTo(-9*u, 2*u)
        icon.moveTo(-4*u, -3*u)
        icon.lineTo(-9*u, 2*u)
        icon.lineTo(-4*u, 7*u)
        canvas.drawPath(icon, stroke)
    }

    /** Fit only the displayed action. The accessibility label keeps the full name. */
    fun fitAction(label: String, paint: android.text.TextPaint, width: Float, minimum: Float): String {
        if (width <= 0f) return ""
        val extent = paint.measureText(label)
        if (extent <= width) return label
        val floor = minOf(minimum, paint.textSize, width * .45f)
        paint.textSize = maxOf(floor, paint.textSize * width / extent)
        if (paint.measureText(label) <= width) return label
        return android.text.TextUtils.ellipsize(label, paint, width, android.text.TextUtils.TruncateAt.END).toString()
    }

    fun draw(canvas: Canvas, label: String, paint: Paint, x: Float, y: Float, size: Float): Boolean {
        if (label == "⌫" || label == "↵") {
            // Keep the path local to the key. Adding offsets to control points first
            // makes subpixel rounding depend on where the key sits in its parent.
            val saved = canvas.save()
            try {
                canvas.translate(x, y)
                if (label == "⌫") drawBackspace(canvas, paint, size)
                else drawReturn(canvas, paint, size)
            } finally {
                canvas.restoreToCount(saved)
            }
            return true
        }
        if (!KeyboardSurface.optical(label)) return false
        val previous = paint.textAlign
        paint.textAlign = Paint.Align.LEFT
        try {
            // Full-width punctuation has significant asymmetric bearings in CJK fonts.
            paint.getTextBounds(label, 0, label.length, ink)
            if (ink.isEmpty) return false
            canvas.drawText(label, x - ink.exactCenterX(), y - ink.exactCenterY(), paint)
            return true
        } finally {
            paint.textAlign = previous
        }
    }
}
