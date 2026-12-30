// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.Context
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.widget.Button
import com.osfans.trime.R
import local.rime.ui.UiStyle

/** Icons are decorations on the existing buttons. No split targets, extra focus stops or pixel fonts. */
internal object ToolArtwork {
    fun icon(label: String): Int = when (label) {
        "←" -> R.drawable.su_move_left
        "↑" -> R.drawable.su_move_up
        "↓" -> R.drawable.su_move_down
        "→" -> R.drawable.su_move_right
        "⌫" -> R.drawable.su_delete
        "↵" -> R.drawable.su_corner_down_left
        else -> 0
    }

    fun draw(button: Button, canvas: Canvas, icon: Drawable) {
        val dp = button.resources.displayMetrics.density
        val size = minOf(23f * dp, button.width * .68f, button.height * .62f).toInt()
        val x = button.scrollX + (button.width - size) / 2
        val y = button.scrollY + (button.height - size) / 2
        icon.setTint(button.currentTextColor)
        icon.setBounds(x, y, x + size, y + size)
        icon.draw(canvas)
    }

    fun tile(button: Button, style: UiStyle, resource: Int, tight: Boolean = false) {
        button.isSoundEffectsEnabled = false
        button.minWidth = 0
        button.minimumWidth = 0
        button.includeFontPadding = false
        button.textSize = if (tight) 13f else 14f
        button.minimumHeight = style.dp(if (tight) 56 else 70)
        val vertical = style.dp(if (tight) 6 else 8)
        button.setPadding(button.paddingLeft, vertical, button.paddingRight, vertical)
        val size = style.dp(if (tight) 18 else 22)
        val image = button.context.getDrawable(resource)?.mutate() ?: return
        image.setBounds(0, 0, size, size)
        image.setTint(if (button.isEnabled) style.accent else style.muted)
        button.compoundDrawablePadding = style.dp(if (tight) 3 else 6)
        button.setCompoundDrawablesRelative(null, image, null, null)
    }
}

/** Android still exposes the original localized name and long press to accessibility services. */
internal class MotionKey(ctx: Context, private val symbol: String, description: String) : Button(ctx) {
    private val mark = ToolArtwork.icon(symbol).takeIf { it != 0 }?.let { ctx.getDrawable(it)?.mutate() }
    init {
        text = symbol
        contentDescription = description
        isAllCaps = false
        isSoundEffectsEnabled = false
        stateListAnimator = null
        minWidth = 0
        minimumWidth = 0
        minimumHeight = UiStyle(context).dp(48)
    }
    override fun onDraw(canvas: Canvas) {
        if (mark == null) super.onDraw(canvas) else ToolArtwork.draw(this, canvas, mark)
    }
}
