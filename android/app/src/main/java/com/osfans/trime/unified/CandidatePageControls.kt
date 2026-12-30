// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.osfans.trime.R
import com.osfans.trime.data.theme.ThemeScope
import com.osfans.trime.util.roundedRippleDrawable
import splitties.dimensions.dp

internal class CandidatePageControls(context: Context, private val scope: ThemeScope) : LinearLayout(context) {
    val previous = button()
    val next = button()
    private val label = TextView(context).apply {
        gravity = Gravity.CENTER
        textSize = 13f
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(8), 0, dp(8), 0)
        addView(previous, LayoutParams(0, dp(48), 1f))
        addView(label, LayoutParams(0, dp(48), 1f))
        addView(next, LayoutParams(0, dp(48), 1f))
        refreshColors()
    }

    fun update(page: Int, hasPrevious: Boolean, hasNext: Boolean) {
        val localized = UiLanguage.contextFor(context)
        label.text = localized.getString(R.string.unified_candidate_page_number, page)
        previous.text = localized.getText(R.string.unified_candidate_previous_page)
        next.text = localized.getText(R.string.unified_candidate_next_page)
        previous.isEnabled = hasPrevious
        next.isEnabled = hasNext
        previous.alpha = if (hasPrevious) 1f else .4f
        next.alpha = if (hasNext) 1f else .4f
    }

    fun refreshColors() {
        val color = scope.colors.candidateTextColor
        label.setTextColor(color)
        for (button in listOf(previous, next)) {
            button.setTextColor(color)
            button.background = roundedRippleDrawable(scope.colors.hilitedCandidateBackColor, dp(12f), Color.TRANSPARENT)
        }
    }

    private fun button() = Button(context).apply {
        isAllCaps = false
        isSingleLine = true
        textSize = 13f
        minimumWidth = 0
        minWidth = 0
        setPadding(dp(4), 0, dp(4), 0)
    }
}
