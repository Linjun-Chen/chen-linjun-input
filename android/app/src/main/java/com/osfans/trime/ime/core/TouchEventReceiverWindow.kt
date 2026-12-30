/*
 * SPDX-FileCopyrightText: 2015 - 2025 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.ime.core

import android.annotation.SuppressLint
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.PopupWindow

class TouchEventReceiverWindow(
    private val contentView: View,
) {
    private val ctx = contentView.context

    private val window =
        PopupWindow(
            object : View(ctx) {
                @SuppressLint("ClickableViewAccessibility")
                override fun onTouchEvent(event: MotionEvent): Boolean = contentView.dispatchTouchEvent(event)
            },
        ).apply {
            // disable animation
            animationStyle = 0
        }

    private var followContentBounds = false

    init {
        // Rime can replay a composition before the input view has a window.
        contentView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            if (followContentBounds) show()
        }
        contentView.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) {
                view.post { if (followContentBounds) show() }
            }

            override fun onViewDetachedFromWindow(view: View) = dismiss()
        })
    }

    private val cachedLocation = intArrayOf(0, 0)

    fun showAt(
        x: Int,
        y: Int,
        w: Int,
        h: Int,
    ) {
        if (!contentView.isAttachedToWindow || contentView.windowToken == null) return
        if (window.isShowing) {
            window.update(x, y, w, h)
        } else {
            window.width = w
            window.height = h
            window.showAtLocation(contentView, Gravity.TOP or Gravity.START, x, y)
        }
    }

    fun show() {
        followContentBounds = true
        if (contentView.width == 0 || contentView.height == 0) return
        val (x, y) = cachedLocation.also { contentView.getLocationInWindow(it) }
        val width = contentView.width
        val height = contentView.height
        showAt(x, y, width, height)
    }

    fun dismiss() {
        followContentBounds = false
        if (window.isShowing) window.dismiss()
    }
}
