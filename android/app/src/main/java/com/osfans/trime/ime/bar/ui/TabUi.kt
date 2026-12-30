/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.ime.bar.ui

import android.content.Context
import android.graphics.Typeface
import android.view.View
import androidx.core.view.isVisible
import com.osfans.trime.R
import com.osfans.trime.unified.ToolbarFace
import com.osfans.trime.unified.UiLanguage
import com.osfans.trime.data.theme.Theme
import com.osfans.trime.data.theme.ThemeScope
import splitties.dimensions.dp
import splitties.views.dsl.constraintlayout.after
import splitties.views.dsl.constraintlayout.centerHorizontally
import splitties.views.dsl.constraintlayout.centerVertically
import splitties.views.dsl.constraintlayout.constraintLayout
import splitties.views.dsl.constraintlayout.endOfParent
import splitties.views.dsl.constraintlayout.lParams
import splitties.views.dsl.constraintlayout.matchConstraints
import splitties.views.dsl.constraintlayout.startOfParent
import splitties.views.dsl.core.Ui
import splitties.views.dsl.core.add
import splitties.views.dsl.core.textView
import splitties.views.dsl.core.wrapContent
import splitties.views.gravityVerticalCenter

class TabUi(
    override val ctx: Context,
    private val scope: ThemeScope,
) : Ui {
    private val theme: Theme get() = scope.theme

    private val unified = theme.toolBar.primaryButton?.action == "unified_tools"
    private val backButton: ToolButton

    init {
        val firstButtonConfig = theme.toolBar.buttons.firstOrNull()
        val backButtonConfig = firstButtonConfig?.copy(
            foreground = firstButtonConfig.foreground.copy(
                style = theme.toolBar.backStyle,
            ),
        )
        backButton = if (unified) {
            ToolButton(ctx, R.drawable.su_arrow_left, scope).apply {
                isFocusable = true
                isSoundEffectsEnabled = false
                contentDescription = UiLanguage.text(ctx, "返回键盘", "Back to keyboard")
            }
        } else if (backButtonConfig != null) {
            ToolButton(ctx, backButtonConfig, scope)
        } else {
            ToolButton(ctx, R.drawable.ic_baseline_arrow_back_24, scope)
        }
    }

    private val titleText = textView {
        typeface = Typeface.defaultFromStyle(Typeface.BOLD)
        gravity = gravityVerticalCenter
        textSize = if (unified) 16f else theme.style.candidateTextSize
        if (unified) {
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.END
            maxWidth = dp((ctx.resources.configuration.screenWidthDp - 76).coerceAtLeast(96))
        }
        setTextColor(scope.colors.keyTextColor)
    }

    private var external: View? = null

    private val size = ctx.dp(ToolbarFace.height(
        theme.style.run { candidateViewHeight + commentHeight },
        theme.toolBar.primaryButton?.action,
    ))

    override val root =
        constraintLayout {
            add(
                backButton,
                lParams(size, size) {
                    startOfParent()
                    centerVertically()
                },
            )
            add(
                titleText,
                lParams(wrapContent, size) {
                    after(backButton, dp(8))
                    centerVertically()
                },
            )
        }

    fun setBackButtonOnClickListener(block: () -> Unit) {
        backButton.setOnClickListener {
            block()
        }
    }

    fun setTitle(title: String) {
        backButton.isVisible = true
        backButton.contentDescription = UiLanguage.text(ctx, "返回键盘", "Back to keyboard")
        titleText.isVisible = true
        titleText.text = title
    }

    fun addExternal(
        view: View,
        showTitle: Boolean,
    ) {
        if (external != null) {
            throw IllegalStateException("TabBar external view is already present")
        }
        backButton.isVisible = showTitle
        titleText.isVisible = showTitle
        external = view
        root.run {
            add(
                view,
                lParams(matchConstraints, size) {
                    centerVertically()
                    if (showTitle) {
                        after(titleText, dp(8))
                        endOfParent()
                    } else {
                        centerHorizontally()
                    }
                },
            )
        }
    }

    fun removeExternal() {
        external?.let {
            root.removeView(it)
            external = null
        }
    }

    /** Restyles the tab bar after a scheme switch. */
    fun refreshColors() {
        backButton.refreshColors()
        titleText.setTextColor(scope.colors.keyTextColor)
    }
}
