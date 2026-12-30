/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.ime.bar.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.StateListDrawable
import android.graphics.drawable.shapes.OvalShape
import android.widget.ImageView
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import com.osfans.trime.unified.ToolbarFace
import androidx.annotation.DrawableRes
import androidx.core.view.isVisible
import com.mikepenz.iconics.IconicsDrawable
import com.mikepenz.iconics.utils.sizeDp
import com.osfans.trime.data.theme.ThemeScope
import com.osfans.trime.data.theme.model.ToolBar
import com.osfans.trime.ime.core.AutoScaleTextView
import com.osfans.trime.ime.keyboard.GestureFrame
import com.osfans.trime.ime.keyboard.KeyboardWindow
import com.osfans.trime.unified.UiLanguage
import splitties.dimensions.dp
import splitties.views.dsl.core.add
import splitties.views.dsl.core.imageView
import splitties.views.dsl.core.lParams
import splitties.views.dsl.core.view
import splitties.views.gravityCenter
import splitties.views.imageDrawable
import splitties.views.imageResource
import splitties.views.padding

class ToolButton(context: Context, private val scope: ThemeScope) : GestureFrame(context) {

    private val image = imageView {
        isClickable = false
        isFocusable = false
        adjustViewBounds = true
        scaleType = ImageView.ScaleType.CENTER_INSIDE
    }

    private val label = view(::AutoScaleTextView) {
        isClickable = false
        isFocusable = false
        isSingleLine = true
        includeFontPadding = false
        gravity = gravityCenter
        scaleMode = AutoScaleTextView.Mode.Horizontal
    }

    var option: String? = null
        private set
    private var optionEnabled = false
        set(value) {
            if (field == value) return
            field = value
            updateContent()
        }

    private var optionStyles: List<String> = listOf()
    private var singleStyle = ""

    private var actionLabel = ""
    private var config: ToolBar.Button? = null

    private var fontSize = 0f
    private var colorStateList: ColorStateList? = null

    constructor(
        context: Context,
        @DrawableRes icon: Int,
        scope: ThemeScope,
    ) : this(context, scope) {
        applyIconTint()
        image.padding = dp(4)
        setIcon(icon)
    }

    constructor(
        context: Context,
        config: ToolBar.Button,
        scope: ThemeScope,
    ) : this(context, scope) {
        this.config = config
        val keyAction = scope.theme.resolveAction(config.action)
        isRepeatable = keyAction.isRepeatable

        val fg = config.foreground
        val toggle = keyAction.toggle
        if (toggle.isNotEmpty() && config.foreground.optionStyles.size == 2) {
            option = toggle
            optionStyles = fg.optionStyles
        } else {
            singleStyle = fg.style
        }
        actionLabel = keyAction.getLabel(KeyboardWindow.currentKeyboard)

        val padding = dp(fg.padding)
        image.padding = padding
        label.padding = padding

        fontSize = fg.fontSize
        label.textSize = fontSize

        label.typeface = scope.theme.fonts.toolbar

        applyConfigColors(config)
    }

    /** Applies the tint of icon-only buttons; re-run on scheme switches. */
    private fun applyIconTint() {
        image.imageTintList =
            ColorStateList.valueOf(scope.colors.candidateTextColor)
    }

    /** Applies scheme-dependent colors; re-run on scheme switches. */
    private fun applyConfigColors(config: ToolBar.Button) {
        val fg = config.foreground
        colorStateList = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_pressed), intArrayOf()),
            intArrayOf(
                scope.color(fg.highlight.ifEmpty { "hilited_candidate_text_color" }),
                scope.color(fg.normal.ifEmpty { "candidate_text_color" }),
            ),
        )
        label.setTextColor(colorStateList)
        updateContent()

        val bg = config.background
        background = StateListDrawable().apply {
            addState(
                intArrayOf(android.R.attr.state_pressed),
                backgroundStateDrawable(bg, highlight = true),
            )
            addState(
                intArrayOf(),
                backgroundStateDrawable(bg, highlight = false),
            )
        }
    }

    /** Restyles this button after a scheme switch. */
    fun refreshColors() {
        val cfg = config
        if (cfg == null) {
            applyIconTint()
            label.setTextColor(scope.colors.candidateTextColor)
        } else {
            applyConfigColors(cfg)
        }
    }

    init {
        add(
            label,
            lParams {
                gravity = gravityCenter
            },
        )
        add(
            image,
            lParams {
                gravity = gravityCenter
            },
        )
    }

    fun setText(text: String) {
        label.text = text
        label.textSize = 14f
        label.setTextColor(scope.colors.candidateTextColor)
        label.isVisible = true
        image.isVisible = false
        isFocusable = true
    }

    fun setIcon(@DrawableRes src: Int) {
        image.imageResource = src
        label.isVisible = false
        image.isVisible = true
    }

    fun updateStyle(option: String, enabled: Boolean) {
        if (option == this.option) {
            optionEnabled = enabled
        }
    }

    private fun backgroundStateDrawable(bg: ToolBar.Button.Background, highlight: Boolean): Drawable {
        val color = if (highlight) {
            scope.color(bg.highlight.ifEmpty { "hilited_candidate_button_color" })
        } else {
            bg.normal.takeIf { it.isNotEmpty() }?.let(scope::color) ?: 0
        }
        return when (bg.type) {
            ToolBar.Button.Background.Type.RECTANGLE -> GradientDrawable().apply {
                setColor(color)
                cornerRadius = dp(bg.cornerRadius)
            }

            ToolBar.Button.Background.Type.CIRCLE -> ShapeDrawable(OvalShape()).apply { paint.color = color }
        }.let {
            val vInset = dp(bg.verticalInset)
            val hInset = dp(bg.horizontalInset)
            LayerDrawable(arrayOf(it)).apply {
                setLayerInset(0, hInset, vInset, hInset, vInset)
            }
        }
    }

    // Only our bundled actions opt in. Custom theme labels and toggles retain their own drawing.
    private var customImage = 0
    private var customText: String? = null
    private var lastFace: ToolbarFace? = null

    fun setShortcut(@DrawableRes res: Int, caption: String?, spoken: String) {
        contentDescription = spoken
        image.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        label.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        if (res == customImage && caption == customText) return
        customImage = res
        customText = caption
        image.imageResource = res
        image.imageTintList = colorStateList ?: ColorStateList.valueOf(scope.colors.candidateTextColor)
        image.padding = 0
        image.adjustViewBounds = false
        image.scaleType = ImageView.ScaleType.FIT_CENTER
        label.setPadding(dp(2), 0, dp(2), 0)
        label.text = caption
        lastFace = null
        requestLayout()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (customImage != 0) {
            val metrics = resources.displayMetrics
            val heightDp = MeasureSpec.getSize(heightMeasureSpec) / metrics.density
            val next = ToolbarFace.choose(heightDp, resources.configuration.fontScale, customText != null)
            if (next != lastFace) {
                lastFace = next
                val paired = next == ToolbarFace.PAIRED
                image.isVisible = next != ToolbarFace.TEXT
                label.isVisible = next != ToolbarFace.ICON
                val size = dp(if (paired) 19 else 24)
                image.layoutParams = FrameLayout.LayoutParams(size, size, Gravity.CENTER)
                image.translationY = if (paired) -dp(8).toFloat() else 0f
                label.layoutParams = FrameLayout.LayoutParams(-1, if (paired) dp(18) else -1, Gravity.CENTER)
                label.translationY = if (paired) dp(11).toFloat() else 0f
                label.textSize = if (paired) 11.5f else 14f
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private fun updateContent() {
        if (customImage != 0) {
            image.imageTintList = colorStateList
            return
        }
        val style = if (option != null && optionStyles.size == 2) {
            optionStyles[if (optionEnabled) 1 else 0]
        } else {
            singleStyle
        }

        // drawable: local image or iconics
        var useLocalImage = false
        val drawable = if (IMAGE_PATTERN.matches(style)) {
            useLocalImage = true
            scope.drawable(style)
        } else if (style.startsWith("ic@")) {
            val icon = "cmd_${style.substring(3)}"
            IconicsDrawable(context, icon).apply {
                sizeDp = fontSize.toInt()
            }
        } else {
            null
        }

        if (drawable != null) { // image icon
            image.imageDrawable = drawable
            image.imageTintList = if (!useLocalImage) colorStateList else null
            label.isVisible = false
            image.isVisible = true
        } else { // text icon
            val caption = if (useLocalImage || style.isEmpty()) actionLabel else style
            label.text = when (caption) {
                "工具" -> UiLanguage.text(context, caption, "Tools")
                "编辑" -> UiLanguage.text(context, caption, "Edit")
                "剪贴板" -> UiLanguage.text(context, caption, "Clipboard")
                "表情" -> UiLanguage.text(context, caption, "Emoji")
                "返回" -> UiLanguage.text(context, caption, "Back")
                else -> caption
            }
            image.isVisible = false
            label.isVisible = true
        }
    }

    companion object {
        private val IMAGE_PATTERN = ".*\\.(png|jpg|gif|webp)$".toRegex()
    }
}
