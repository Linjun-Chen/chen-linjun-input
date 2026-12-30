// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.StateListDrawable
import androidx.appcompat.widget.SwitchCompat
import androidx.core.view.ViewCompat
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import com.osfans.trime.R
import local.rime.ui.UiStyle

/** One touch target and accessibility node per destination, including the icon. */
internal class SettingsControls(private val context: Context, private val style: UiStyle) {
    private fun icon(image: Int, color: Int) = ImageView(context).apply {
        setImageResource(image)
        setColorFilter(color)
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        scaleType = ImageView.ScaleType.FIT_CENTER
    }

    private fun target(title: String, column: Boolean, action: () -> Unit) = object : LinearLayout(context) {
        override fun getAccessibilityClassName(): CharSequence = Button::class.java.name
    }.apply {
        orientation = if (column) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        isFocusable = true
        contentDescription = title
        minimumHeight = style.dp(48)
        setOnClickListener { action() }
    }

    fun tab(row: LinearLayout, title: String, image: Int, selected: Boolean, action: () -> Unit) {
        val button = target(title, true, action).apply {
            gravity = Gravity.CENTER
            background = style.ripple(style.surface, 18)
            isSelected = selected
            setPadding(0, style.dp(5), 0, style.dp(5))
        }
        val glyph = icon(image, if (selected) style.onAccent else style.muted).apply {
            if (selected) background = style.fill(style.accent, 16)
            setPadding(0, style.dp(4), 0, style.dp(4))
        }
        button.addView(glyph, LinearLayout.LayoutParams(style.dp(54), style.dp(30)))
        button.addView(style.label(title, 12, if (selected) style.accent else style.muted, selected).apply {
            gravity = Gravity.CENTER
            maxLines = 2
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(-1, WRAP_CONTENT).apply { topMargin = style.dp(3) })
        row.addView(button, LinearLayout.LayoutParams(0, -1, 1f))
    }

    fun menu(parent: LinearLayout, title: String, image: Int, detail: String = "", action: () -> Unit) {
        val item = target(listOf(title, detail).filter { it.isNotBlank() }.joinToString(" · "), false, action).apply {
            setPaddingRelative(style.dp(3), style.dp(8), style.dp(3), style.dp(8))
            background = style.ripple(style.surface, 12)
            minimumHeight = style.dp(54)
        }
        item.addView(icon(image, style.accent), LinearLayout.LayoutParams(style.dp(22), style.dp(22)))
        val labels = style.column()
        labels.addView(style.label(title, 16, style.ink, true))
        if (detail.isNotBlank()) labels.addView(style.label(detail, 13, style.muted, false))
        item.addView(labels, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
            marginStart = style.dp(12)
            marginEnd = style.dp(6)
        })
        item.addView(icon(R.drawable.su_chevron_right, style.muted),
            LinearLayout.LayoutParams(style.dp(19), style.dp(19)))
        style.add(parent, item, 1)
    }

    /** A single native radio target for the choice and its explanation, with no line limit. */
    fun radio(parent: android.widget.RadioGroup, name: String, hint: String, active: Boolean, choose: () -> Unit) {
        val textBlock = android.text.SpannableStringBuilder(name).apply {
            setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, length,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            append('\n')
            val start = length
            append(hint)
            setSpan(android.text.style.RelativeSizeSpan(0.87f), start, length,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(android.text.style.ForegroundColorSpan(style.muted), start, length,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val item = android.widget.RadioButton(context).apply {
            id = View.generateViewId()
            text = textBlock
            textSize = 16f
            setTextColor(style.ink)
            buttonTintList = android.content.res.ColorStateList.valueOf(if (active) style.accent else style.muted)
            background = style.ripple(if (active) style.control else style.surface, 14)
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setPaddingRelative(style.dp(8), style.dp(11), style.dp(8), style.dp(11))
            minimumHeight = style.dp(60)
            setOnClickListener { choose() }
        }
        parent.addView(item, android.widget.RadioGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, WRAP_CONTENT).apply {
            topMargin = style.dp(4)
        })
        if (active) parent.check(item.id)
    }

    /** Keep standard swipe, focus and TalkBack behavior without vendor thumb offsets. */
    fun toggle(parent: LinearLayout, title: String, value: Boolean, update: (Boolean) -> Unit): SwitchCompat {
        val checked = intArrayOf(android.R.attr.state_checked)
        // Fixed-size slot. Drawable padding affects both thumb travel and track edges.
        fun knob(tone: Int, inset: Int) = object : Drawable() {
            private val brush = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tone }
            override fun getIntrinsicHeight() = style.dp(28)
            override fun getIntrinsicWidth() = intrinsicHeight
            override fun draw(canvas: Canvas) {
                val b = bounds
                val radius = minOf(b.width(), b.height()) / 2f - style.dp(inset)
                if (radius > 0) canvas.drawCircle(b.exactCenterX(), b.exactCenterY(), radius, brush)
            }
            override fun setAlpha(alpha: Int) {
                brush.alpha = alpha
                invalidateSelf()
            }
            override fun setColorFilter(filter: ColorFilter?) {
                brush.colorFilter = filter
                invalidateSelf()
            }
            @Deprecated("Required on older Android versions")
            override fun getOpacity() = PixelFormat.TRANSLUCENT
        }
        fun track(tone: Int, outline: Int) = style.fill(tone, 16).apply {
            setSize(style.dp(56), style.dp(28))
            setStroke(style.dp(2), outline)
        }
        val control = SwitchCompat(context).apply {
            text = title
            setTextColor(style.ink)
            textSize = 15f
            minHeight = style.dp(52)
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            isChecked = value
            showText = false
            switchPadding = style.dp(12)
            switchMinWidth = style.dp(56)
            thumbTextPadding = 0
            splitTrack = false
            thumbTintList = null
            trackTintList = null
            thumbDrawable = StateListDrawable().apply {
                addState(checked, knob(style.onAccent, 4))
                addState(intArrayOf(), knob(style.muted, 6))
            }
            trackDrawable = StateListDrawable().apply {
                addState(checked, track(style.accent, style.accent))
                addState(intArrayOf(), track(style.control, style.muted))
            }
            setOnCheckedChangeListener { _, on -> update(on) }
        }
        style.add(parent, control, 0)
        return control
    }

    fun modes() = LinearLayout(context).apply {
        background = style.fill(style.control, 18)
        val pad = style.dp(4)
        setPadding(pad, pad, pad, pad)
    }

    fun mode(row: LinearLayout, title: String, selected: Boolean, state: String, action: () -> Unit) {
        val tone = if (selected) style.accent else style.muted
        val item = target(title, false, action).apply {
            background = style.ripple(if (selected) style.surface else style.control, 14)
            gravity = Gravity.CENTER
            isSelected = selected
            ViewCompat.setStateDescription(this, state)
            setPadding(style.dp(6), style.dp(8), style.dp(6), style.dp(8))
        }
        if (selected) {
            item.addView(icon(R.drawable.su_check, tone), LinearLayout.LayoutParams(style.dp(18), style.dp(18)).apply {
                marginEnd = style.dp(6)
            })
        }
        item.addView(style.label(title, 15, tone, selected))
        row.addView(item, LinearLayout.LayoutParams(0, -1, 1f))
    }

    fun toolbar(
        parent: LinearLayout, title: String, order: List<String>, english: Boolean, action: () -> Unit,
    ) {
        val fit = ToolbarChoices.placement(order, context.resources.configuration.screenWidthDp, english)
        val target = target(title + " · " + fit.description(english), true, action).apply {
            background = style.ripple(style.surface, 14)
            setPaddingRelative(0, style.dp(8), 0, style.dp(4))
        }
        val row = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
        row.addView(style.label(title, 15, style.ink, true), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        row.addView(icon(R.drawable.su_chevron_right, style.muted),
            LinearLayout.LayoutParams(style.dp(19), style.dp(19)))
        style.add(target, row, 0)
        style.add(target, ToolbarPreview(context, style, english).apply {
            show(fit)
            // The parent announces the entire preview as one button.
            contentDescription = null
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }, 6)
        if (fit.rest.isNotEmpty()) {
            style.add(target, style.label(fit.note(english), 13, style.muted, false).apply {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, 6)
        }
        style.add(parent, target, 4)
    }

    fun pinChoice(
        parent: LinearLayout, id: String, selected: Boolean, english: Boolean, suffix: String,
        action: () -> Unit,
    ) {
        val title = ToolbarChoices.simpleTitle(id, english)
        val detail = ToolbarChoices.useHint(id, english) + suffix
        val tone = if (selected) style.accent else style.ink
        val item = target("$title · $detail", false, action).apply {
            isSelected = selected
            background = style.ripple(if (selected) style.control else style.surface, 14)
            setPaddingRelative(style.dp(12), style.dp(10), style.dp(10), style.dp(10))
            minimumHeight = style.dp(60)
            ViewCompat.setStateDescription(this, if (selected) {
                if (english) "In use" else "使用中"
            } else if (english) "Not selected" else "未选中")
        }
        item.addView(icon(ToolbarIcons.shortcut(id) ?: R.drawable.su_keyboard, tone),
            LinearLayout.LayoutParams(style.dp(21), style.dp(21)))
        val labels = style.column().apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
        labels.addView(style.label(title, 16, tone, true))
        labels.addView(style.label(detail, 13, style.muted, false))
        item.addView(labels, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
            marginStart = style.dp(12)
            marginEnd = style.dp(6)
        })
        if (selected) item.addView(icon(R.drawable.su_check, style.accent),
            LinearLayout.LayoutParams(style.dp(21), style.dp(21)))
        style.add(parent, item, 4)
    }

    fun shortcut(row: LinearLayout, title: String, image: Int, action: () -> Unit) {
        val item = target(title, false, action).apply {
            background = style.ripple(style.surface, 16)
            setPaddingRelative(style.dp(12), style.dp(12), style.dp(8), style.dp(12))
            minimumHeight = style.dp(56)
        }
        item.addView(icon(image, style.accent), LinearLayout.LayoutParams(style.dp(21), style.dp(21)))
        item.addView(style.label(title, 15, style.ink, true), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
            marginStart = style.dp(8)
        })
        val stacked = row.orientation == LinearLayout.VERTICAL
        val layout = if (stacked) LinearLayout.LayoutParams(-1, WRAP_CONTENT)
            else LinearLayout.LayoutParams(0, -1, 1f)
        row.addView(item, layout.apply {
            if (row.childCount > 0) {
                if (stacked) topMargin = style.dp(10) else marginStart = style.dp(10)
            }
        })
    }

    fun link(parent: LinearLayout, title: String, detail: String, image: Int, action: () -> Unit) {
        val item = target(listOf(title, detail).filter { it.isNotBlank() }.joinToString(" · "), false, action).apply {
            setPaddingRelative(style.dp(12), style.dp(10), style.dp(12), style.dp(10))
            background = style.ripple(style.surface, 16)
        }
        item.addView(icon(image, style.accent).apply {
            val pad = style.dp(8)
            setPadding(pad, pad, pad, pad)
            background = style.fill(style.control, 13)
        }, LinearLayout.LayoutParams(style.dp(40), style.dp(40)))
        val labels = style.column()
        labels.addView(style.label(title, 16, style.ink, true))
        if (detail.isNotBlank()) labels.addView(style.label(detail, 13, style.muted, false))
        item.addView(labels, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
            marginStart = style.dp(12)
            marginEnd = style.dp(8)
        })
        item.addView(icon(R.drawable.su_chevron_right, style.muted),
            LinearLayout.LayoutParams(style.dp(19), style.dp(19)))
        style.add(parent, item, 10)
    }
}
