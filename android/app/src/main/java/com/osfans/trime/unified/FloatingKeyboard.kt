// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.graphics.Rect
import android.graphics.Region
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import com.osfans.trime.ime.core.InputView
import local.rime.ui.UiStyle
import kotlin.math.abs
import kotlin.math.roundToInt

internal class FloatingKeyboard(private val root: InputView, private val preedit: View) {
    private val context = root.context
    private val keyboard = root.keyboardView
    private var style = UiStyle(context)
    private val handleHeight = style.dp(34)
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var enabled = false
    private var dragging = false
    private var startX = 0f
    private var startY = 0f
    private var initialLeft = 0f
    private var initialTop = 0f
    private var saved = InputOptions.placement(context)
    private val handle: TextView = TextView(context).apply {
        id = View.generateViewId()
        text = UiLanguage.text(context, "拖动 · 点按停靠", "Drag · Tap to dock")
        gravity = Gravity.CENTER
        textSize = 13f
        setTextColor(style.ink)
        background = style.fill(style.surface, 14)
        visibility = View.GONE
        setOnClickListener {
            InputOptions.setFloating(context, false)
            refresh()
        }
        setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragging = false
                    startX = event.rawX
                    startY = event.rawY
                    initialLeft = keyboard.x
                    initialTop = handleTop()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - startX
                    val dy = event.rawY - startY
                    dragging = dragging || abs(dx) > slop || abs(dy) > slop
                    if (dragging) move(initialLeft + dx, initialTop + dy)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (dragging) {
                        saved = (keyboard.x / allowedX().coerceAtLeast(1)).coerceIn(0f, 1f) to
                            ((handleTop() - safeTop()) / allowedY().coerceAtLeast(1)).coerceIn(0f, 1f)
                        InputOptions.setPlacement(context, saved.first, saved.second)
                    } else view.performClick()
                    dragging = false
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    dragging = false
                    position()
                    true
                }
                else -> false
            }
        }
    }

    init {
        if (keyboard.id == View.NO_ID) keyboard.id = View.generateViewId()
        root.addView(handle, ConstraintLayout.LayoutParams(style.dp(126), handleHeight).apply {
            startToStart = keyboard.id
            endToEnd = keyboard.id
            bottomToTop = keyboard.id
        })
        root.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateSize() }
        keyboard.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> position() }
        refresh()
    }

    private fun safeTop() = ViewCompat.getRootWindowInsets(root)
        ?.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())?.top ?: 0

    private fun allowedX() = (root.width - keyboard.width).coerceAtLeast(0)

    private fun allowedY() = (root.height - safeTop() - keyboard.height - handleHeight).coerceAtLeast(0)

    private fun handleTop() = keyboard.y - handleHeight

    private fun move(left: Float, top: Float) {
        val x = left.coerceIn(0f, allowedX().toFloat())
        val edge = safeTop()
        val y = top.coerceIn(edge.toFloat(), (edge + allowedY()).toFloat()) + handleHeight
        if (keyboard.x == x && keyboard.y == y && preedit.translationX == x - preedit.left) return
        keyboard.x = x
        keyboard.y = y
        handle.translationX = keyboard.translationX
        handle.translationY = keyboard.translationY
        preedit.translationX = keyboard.x - preedit.left
        preedit.translationY = keyboard.translationY - handleHeight
        root.rootView.requestLayout()
    }

    private fun position() {
        if (enabled && !dragging && keyboard.width > 0 && root.height > 0) {
            move(saved.first * allowedX(), safeTop() + saved.second * allowedY())
        }
    }

    private fun updateSize() {
        val target = if (enabled && root.width > 0) (root.width * .76f).roundToInt().coerceAtMost(style.dp(460))
            else ConstraintLayout.LayoutParams.MATCH_PARENT
        if (target != keyboard.layoutParams.width) keyboard.updateLayoutParams { width = target }
        position()
    }

    fun refresh() {
        val requested = InputOptions.floating(context)
        if (requested == enabled) return
        enabled = requested
        handle.visibility = if (enabled) View.VISIBLE else View.GONE
        if (!enabled) {
            keyboard.translationX = 0f
            keyboard.translationY = 0f
            preedit.translationX = 0f
            preedit.translationY = 0f
        }
        updateSize()
        root.rootView.requestLayout()
    }

    fun refreshColors() {
        style = UiStyle(context)
        handle.setTextColor(style.ink)
        handle.background = style.fill(style.surface, 14)
    }

    fun touches(): Region? {
        if (!enabled || keyboard.width == 0 || keyboard.height == 0) return null
        val region = Region()
        val location = IntArray(2)
        for (view in listOf(handle, keyboard, preedit)) {
            if (!view.isShown || view.width == 0 || view.height == 0) continue
            view.getLocationInWindow(location)
            region.op(Rect(location[0], location[1], location[0] + view.width, location[1] + view.height), Region.Op.UNION)
        }
        return region
    }
}
