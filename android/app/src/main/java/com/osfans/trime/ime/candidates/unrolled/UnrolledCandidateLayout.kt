// SPDX-FileCopyrightText: 2015 - 2024 Rime community
//
// SPDX-License-Identifier: GPL-3.0-or-later

package com.osfans.trime.ime.candidates.unrolled

import android.annotation.SuppressLint
import android.content.Context
import android.widget.LinearLayout
import com.osfans.trime.R
import com.osfans.trime.data.theme.Theme
import com.osfans.trime.data.theme.ThemeScope
import splitties.dimensions.dp
import com.osfans.trime.unified.CandidatePageControls
import splitties.views.dsl.recyclerview.recyclerView

@SuppressLint("ViewConstructor")
class UnrolledCandidateLayout(
    context: Context,
    private val scope: ThemeScope,
) : LinearLayout(context) {
    internal val pages = CandidatePageControls(context, scope)

    private val theme: Theme
        get() = scope.theme

    val recyclerView =
        recyclerView {
            isVerticalScrollBarEnabled = false
        }

    init {
        orientation = VERTICAL
        id = R.id.unrolled_candidate_view
        background =
            scope.decorDrawable(
                "candidate_background",
                "candidate_border_color",
                dp(theme.style.candidateBorder),
                dp(theme.style.candidateBorderRound),
            )

        addView(pages, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(recyclerView, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
    }

    fun resetPosition() {
        recyclerView.scrollToPosition(0)
    }

    /** Restyles the container background after a scheme switch. */
    fun refreshColors() {
        pages.refreshColors()
        background =
            scope.decorDrawable(
                "candidate_background",
                "candidate_border_color",
                dp(theme.style.candidateBorder),
                dp(theme.style.candidateBorderRound),
            )
    }
}
