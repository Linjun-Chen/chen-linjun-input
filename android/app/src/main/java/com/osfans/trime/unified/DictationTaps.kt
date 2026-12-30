// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration

/**
 * A second tap can arrive after a voice button has disappeared. The keyboard
 * behind it may have a Send, punctuation or mic key in exactly that spot.
 * Keep only the release of a voice action, never ordinary keystrokes.
 */
class DictationTaps {
    private val window = RepeatWindow()
    private var swallowing = false

    @SuppressLint("ClickableViewAccessibility") // Passive observer. Button still handles performClick.
    fun watch(button: View) {
        button.setOnTouchListener { view, event ->
            if (event.actionMasked == MotionEvent.ACTION_UP &&
                event.x >= 0 && event.x < view.width && event.y >= 0 && event.y < view.height
            ) {
                val radius = minOf(28f * view.resources.displayMetrics.density,
                    ViewConfiguration.get(view.context).scaledDoubleTapSlop.toFloat())
                window.arm(event.eventTime, event.rawX, event.rawY, radius, ViewConfiguration.getDoubleTapTimeout())
            }
            false
        }
    }

    fun consumes(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            swallowing = window.repeatAt(event.eventTime, event.rawX, event.rawY)
        }
        val consumed = swallowing
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
            swallowing = false
        }
        return consumed
    }

    internal class RepeatWindow {
        private var until = -1L
        private var from = 0L
        private var x = 0f
        private var y = 0f
        private var radiusSquared = 0f

        fun arm(at: Long, rawX: Float, rawY: Float, radius: Float, timeout: Int) {
            x = rawX
            y = rawY
            radiusSquared = radius * radius
            from = at
            until = at + timeout
        }

        fun repeatAt(at: Long, rawX: Float, rawY: Float): Boolean {
            if (until < 0L) return false
            val dx = rawX - x
            val dy = rawY - y
            if (at >= from && at <= until && dx * dx + dy * dy <= radiusSquared) return true
            // Deliberate typing elsewhere cancels the guard immediately.
            until = -1L
            return false
        }
    }
}
