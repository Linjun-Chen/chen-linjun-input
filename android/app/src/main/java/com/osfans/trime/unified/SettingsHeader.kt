// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import androidx.core.view.ViewCompat
import com.osfans.trime.R
import local.rime.ui.UiStyle

/** Use the same target size, reading order and spoken name in every process. */
internal fun Button.headerAction(style: UiStyle, drawable: Int, iconOnly: Boolean) {
    val icon = context.getDrawable(drawable)?.mutate()
    icon?.setTint(style.accent)
    background = style.ripple(style.surface, 18)
    setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null)
    setTextColor(style.accent)
    minimumHeight = style.dp(48)
    compoundDrawablePadding = if (iconOnly) 0 else style.dp(5)
    if (iconOnly) {
        contentDescription = text
        text = ""
        setPaddingRelative(style.dp(12), 0, style.dp(12), 0)
        minimumWidth = style.dp(48)
        minWidth = style.dp(48)
    }
}

/** Secondary pages run in either the main or an isolated process. Keep the
 * back button bound to the dispatcher so running work can be canceled. */
internal fun UiStyle.detailPage(activity: LocalizedActivity, title: String): LinearLayout {
    val config = activity.resources.configuration
    val english = !UiLanguage.usesChinese(activity)
    val compact = SettingsMeasure.compactHeader(config.screenWidthDp, config.fontScale, english)
    val header = LinearLayout(activity).apply { gravity = Gravity.CENTER_VERTICAL }
    val back = button(UiLanguage.text(activity, "返回", "Back"), false) {
        activity.onBackPressedDispatcher.onBackPressed()
    }.apply { headerAction(this@detailPage, R.drawable.su_arrow_left, compact) }
    header.addView(back, LinearLayout.LayoutParams(-2, -2))
    val heading = label(title, SettingsMeasure.titleSize(config.screenWidthDp, config.fontScale, english), ink, true)
    ViewCompat.setAccessibilityHeading(heading, true)
    header.addView(heading, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(12) })
    return activityPage(activity, header).also {
        it.isFocusableInTouchMode = true
        it.requestFocus()
    }
}
