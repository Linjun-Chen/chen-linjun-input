// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.ime.core

import android.graphics.Rect
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import com.osfans.trime.R
import com.osfans.trime.core.CandidateActions
import local.rime.ui.UiStyle

/** One anchored surface. It owns no editor and cannot write an arbitrary string. */
internal class CandidatePanel(
    private val anchor: View,
    private val model: CandidateActions.Panel,
    private val onDismiss: () -> Unit,
    private val onAction: (Int, Boolean) -> Unit,
) {
    private val ui = UiStyle(anchor.context)
    private val window = PopupWindow(anchor.context)
    private val content = ui.column()
    private val scroll = ScrollView(anchor.context)
    private var chosen = false

    private fun size(dp: Int) = ui.dp(dp)

    private fun action(index: Int, forget: Boolean = false) {
        if (chosen || !window.isShowing) return
        chosen = true
        try {
            onAction(index, forget)
        } finally {
            dismiss()
        }
    }

    private fun optionRow(width: Int) {
        if (model.choices.isEmpty()) return
        val row = ui.column()
        val buttons = model.choices.map { option ->
            ui.button(option.title(model.chinese), false) { action(option.index) }.apply {
                setTextColor(ui.accent)
                minWidth = 0
                minimumWidth = 0
                setPadding(size(8), size(8), size(8), size(8))
                contentDescription = option.description(model.text, model.chinese)
            }
        }
        val minWidths = buttons.map { button ->
            kotlin.math.ceil(button.paint.measureText(button.text.toString())).toInt() + size(24)
        }
        val pair = CandidateActions.sideBySide(width, minWidths, size(8))
        if (pair) row.orientation = LinearLayout.HORIZONTAL
        buttons.forEachIndexed { i, button ->
            val params = if (pair) LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                else LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
            if (i > 0) {
                if (pair) params.marginStart = size(8) else params.topMargin = size(6)
            }
            row.addView(button, params)
        }
        content.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = size(6) })
    }

    private fun selectionRow() {
        val row = LinearLayout(anchor.context).apply {
            gravity = Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
        }
        val choose = ui.button(model.text, false) { action(model.index) }.apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            textSize = 17f
            minWidth = 0
            minimumWidth = 0
            contentDescription = model.choose
            setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.su_check, 0)
            compoundDrawableTintList = android.content.res.ColorStateList.valueOf(ui.accent)
            compoundDrawablePadding = size(6)
        }
        row.addView(choose, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        val close = ui.icon(R.drawable.ic_outline_cancel_24, model.close, ui.surface, ui.muted, 24) {
            dismiss()
        }
        row.addView(close, LinearLayout.LayoutParams(size(48), size(48)).apply { marginStart = size(2) })
        content.addView(row, MATCH_PARENT, WRAP_CONTENT)
    }

    private fun details() {
        if (model.note.isNotEmpty()) {
            val label = ui.label(model.note, 13, ui.muted, false)
            label.setPadding(size(10), size(8), size(8), size(4))
            content.addView(label, MATCH_PARENT, WRAP_CONTENT)
        }
        if (model.canForget) {
            val forget = ui.button(model.forget, false) {}.apply {
                var armed = false
                background = ui.ripple(ui.surface, 14)
                setTextColor(ui.muted)
                setOnClickListener {
                    if (armed) {
                        action(model.index, true)
                    } else {
                        armed = true
                        setTextColor(ui.record)
                        background = ui.ripple(ui.control, 14)
                        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
                        text = model.confirm
                    }
                }
            }
            content.addView(forget, MATCH_PARENT, WRAP_CONTENT)
        }
    }

    fun show(): Boolean {
        if (!anchor.isAttachedToWindow || !anchor.isShown || anchor.windowToken == null) return false
        val frame = Rect().also(anchor::getWindowVisibleDisplayFrame)
        val position = IntArray(2).also(anchor::getLocationOnScreen)
        val metrics = anchor.resources.displayMetrics
        if (frame.isEmpty) frame.set(0, 0, metrics.widthPixels, metrics.heightPixels)
        val width = minOf(size(276), frame.width() - 2 * size(8))
        if (width < size(160)) return false
        val margin = size(10)
        content.setPadding(margin, margin, margin, margin)
        selectionRow()
        optionRow(width - 2 * margin)
        details()
        scroll.addView(content, MATCH_PARENT, WRAP_CONTENT)
        val up = position[1] - frame.top
        val down = frame.bottom - position[1] - anchor.height
        val maxHeight = maxOf(up, down) - size(12)
        if (maxHeight < size(56)) return false
        scroll.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(maxHeight, View.MeasureSpec.AT_MOST),
        )
        val height = scroll.measuredHeight
        val left = (position[0] + (anchor.width - width) / 2)
            .coerceIn(frame.left + size(8), frame.right - width - size(8))
        val dy = if (down >= height + size(6) || down >= up) size(4) else -anchor.height - height - size(4)
        window.apply {
            contentView = scroll
            this.width = width
            this.height = height
            setBackgroundDrawable(ui.fill(ui.surface, 20).apply {
                setStroke(size(1).coerceAtLeast(1), if (ui.dark) 0xff475671.toInt() else 0xffd9e1ee.toInt())
            })
            elevation = size(8).toFloat()
            isFocusable = true
            isOutsideTouchable = true
            inputMethodMode = PopupWindow.INPUT_METHOD_NOT_NEEDED
            animationStyle = 0
            setOnDismissListener { onDismiss() }
        }
        return try {
            window.showAsDropDown(anchor, left - position[0], dy, Gravity.LEFT)
            window.isShowing
        } catch (_: WindowManager.BadTokenException) {
            false
        } catch (_: WindowManager.InvalidDisplayException) {
            false
        }
    }

    fun dismiss() {
        if (window.isShowing) window.dismiss()
    }
}
