/*
 * SPDX-FileCopyrightText: 2015 - 2025 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.ime.bar.ui

import android.content.Context
import com.osfans.trime.R
import androidx.annotation.DrawableRes
import androidx.core.view.children
import androidx.core.view.isVisible
import com.osfans.trime.unified.ToolbarChoices
import com.osfans.trime.unified.UiLanguage
import com.google.android.flexbox.AlignItems
import com.google.android.flexbox.FlexDirection
import com.google.android.flexbox.FlexboxLayout
import com.google.android.flexbox.JustifyContent
import com.osfans.trime.data.theme.Theme
import com.osfans.trime.data.theme.ThemeScope
import com.osfans.trime.data.theme.model.ToolBar
import splitties.dimensions.dp
import splitties.views.dsl.core.Ui
import splitties.views.dsl.core.view

class ButtonsBarUi(
    override val ctx: Context,
    private val scope: ThemeScope,
    private val onButtonClick: ((String) -> Unit)? = null,
) : Ui {
    private val theme: Theme get() = scope.theme

    override val root = view(::FlexboxLayout) {
        alignItems = AlignItems.CENTER
        justifyContent = JustifyContent.FLEX_START
        flexDirection = FlexDirection.ROW_REVERSE
    }

    val firstButton: ToolButton?

    private val defaultButtonSize = theme.style.run { candidateViewHeight + commentHeight }

    private fun toolButton(
        buttonConfig: ToolBar.Button?,
        @DrawableRes icon: Int = 0,
    ): ToolButton = if (buttonConfig != null) {
        ToolButton(ctx, buttonConfig, scope).apply {
            setOnClickListener { onButtonClick?.invoke(buttonConfig.action) }
            val longPressAction = buttonConfig.longPressAction
            if (longPressAction.isNotEmpty()) {
                setOnLongClickListener {
                    onButtonClick?.invoke(longPressAction)
                    true
                }
            }
        }
    } else {
        ToolButton(ctx, icon, scope).apply {
            setOnClickListener { onButtonClick?.invoke("") }
        }
    }

    private val adaptive = theme.toolBar.primaryButton?.action == "unified_tools" &&
        theme.toolBar.buttons.drop(1).map { it.action } == ToolbarChoices.standard
    private var order = emptyList<String>()
    private var english = false
    private var arranged: List<String>? = null

    // Creating the buttons inside the layout callback can leave them at 0 x 0
    // until another layout. Coalesce width changes and read the latest mode.
    private val fitAfterLayout = Runnable {
        if (root.width > 0) fit(root.width)
    }

    private fun requestFit() {
        root.removeCallbacks(fitAfterLayout)
        if (root.width > 0) root.post(fitAfterLayout)
    }

    internal fun chooseMode(full: Boolean, actions: List<String>) {
        if (!adaptive) {
            root.children.forEach { it.isVisible = full }
            return
        }
        order = actions.toList()
        val useEnglish = !UiLanguage.usesChinese(ctx)
        if (useEnglish != english) arranged = null
        english = useEnglish
        if (root.isInLayout) requestFit() else if (root.width > 0) fit(root.width)
    }

    private fun fit(widthPx: Int) {
        val density = ctx.resources.displayMetrics.density
        val space = ((widthPx - root.paddingLeft - root.paddingRight) / density).toInt()
        val actions = ToolbarChoices.visible(order, space, english)
        if (arranged == actions) return
        arranged = actions
        root.removeAllViews()
        actions.forEach { id ->
            val config = theme.toolBar.buttons.firstOrNull { it.action == id } ?: theme.toolBar.buttons[1]
            val label = ToolbarChoices.title(id, english)
            val button = ToolButton(ctx, config.copy(
                action = if (id == ToolbarChoices.PHRASES) "unified_tools" else id,
                foreground = config.foreground.copy(style = label),
            ), scope).apply {
                val icon = when (id) {
                    ToolbarChoices.PHRASES -> R.drawable.su_message_square_text
                    ToolbarChoices.CLIP -> R.drawable.su_clipboard
                    ToolbarChoices.EDIT -> R.drawable.su_text_cursor_input
                    ToolbarChoices.EMOJI -> R.drawable.su_smile
                    else -> null
                }
                if (icon != null) setShortcut(icon, label, label) else contentDescription = label
                setOnClickListener { if (isShown) onButtonClick?.invoke(id) }
            }
            // Floor each size independently, so their sum never exceeds the parent.
            root.addView(button, FlexboxLayout.LayoutParams(
                (ToolbarChoices.width(id, english) * density).toInt(),
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            ).apply { flexShrink = 0f })
        }
    }

    init {
        val buttons = theme.toolBar.buttons
        firstButton = buttons.firstOrNull()?.let { toolButton(it) }

        if (adaptive) {
            root.flexDirection = FlexDirection.ROW
            root.justifyContent = JustifyContent.SPACE_EVENLY
            root.addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
                if (right - left != oldRight - oldLeft) requestFit()
            }
        } else buttons.drop(1).forEach { config ->
            val button = toolButton(config)
            val size = getButtonSize(config)
            val lParams = FlexboxLayout.LayoutParams(size.first, size.second).apply {
                marginEnd = ctx.dp(theme.toolBar.buttonSpacing)
            }
            root.addView(button, lParams)
        }
    }

    internal fun getButtonSize(config: ToolBar.Button?, customDefaultSize: Int = defaultButtonSize): Pair<Int, Int> {
        val sizeList = config?.size?.takeIf { it.size == 2 } ?: List(2) { customDefaultSize }
        val (width, height) = sizeList

        val finalWidth = if (width >= 0) ctx.dp(width) else width
        val finalHeight = if (height >= 0) ctx.dp(height) else height

        return finalWidth to finalHeight
    }

    fun updateStyle(option: String, enabled: Boolean) {
        root.children.forEach { (it as ToolButton).updateStyle(option, enabled) }
    }

    /** Restyles the toolbar buttons after a scheme switch. */
    fun refreshColors() {
        firstButton?.refreshColors()
        root.children.forEach { (it as ToolButton).refreshColors() }
    }
}
