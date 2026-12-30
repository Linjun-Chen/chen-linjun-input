// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.annotation.DrawableRes
import com.osfans.trime.R
import local.rime.ui.UiStyle

/** Keep the chooser, miniature and actual IME on the same vector assets. */
internal object ToolbarIcons {
    @DrawableRes
    fun shortcut(id: String): Int? = when (id) {
        ToolbarChoices.PHRASES -> R.drawable.su_message_square_text
        ToolbarChoices.CLIP -> R.drawable.su_clipboard
        ToolbarChoices.EDIT -> R.drawable.su_text_cursor_input
        ToolbarChoices.EMOJI -> R.drawable.su_smile
        else -> null
    }
}

/** Illustration only. The entire surrounding row is a single settings action.
 * Never create a real IME view or access the microphone, clipboard or preferences. */
internal class ToolbarPreview(
    context: Context,
    private val ui: UiStyle,
    private val english: Boolean,
) : LinearLayout(context) {
    private val center = LinearLayout(context)
    private var lastShown: List<String>? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = ui.fill(ui.control, 13)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        setPaddingRelative(ui.dp(4), 0, ui.dp(4), 0)
        minimumHeight = ui.dp(42)
        fixed(R.drawable.su_layout_grid, 37)
        divider()
        addView(center, LayoutParams(0, ui.dp(40), 1f))
        divider()
        fixed(R.drawable.su_mic, 35)
        fixed(R.drawable.su_chevron_down, 29)
    }

    private fun glyph(@DrawableRes image: Int, custom: Boolean) = ImageView(context).apply {
        setImageResource(image)
        setColorFilter(if (custom) ui.accent else ui.muted)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        scaleType = ImageView.ScaleType.FIT_CENTER
        val pad = ui.dp(if (custom) 9 else 10)
        setPadding(ui.dp(2), pad, ui.dp(2), pad)
    }

    private fun fixed(@DrawableRes image: Int, widthDp: Int) {
        addView(glyph(image, false), LayoutParams(ui.dp(widthDp), ui.dp(40)))
    }

    private fun divider() {
        addView(View(context).apply {
            setBackgroundColor(ui.muted)
            alpha = 0.24f
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LayoutParams(ui.dp(1), ui.dp(17)))
    }

    fun show(fit: ToolbarChoices.Placement) {
        contentDescription = fit.description(english)
        if (lastShown == fit.shown) return
        lastShown = fit.shown.toList()
        center.removeAllViews()
        fit.shown.forEach { id ->
            ToolbarIcons.shortcut(id)?.let { image ->
                center.addView(glyph(image, true), LayoutParams(0, MATCH_PARENT, 1f))
            }
        }
    }
}
