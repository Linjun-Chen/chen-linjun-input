// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.CheckedTextView
import android.widget.ListView
import androidx.core.view.doOnPreDraw
import local.rime.ui.UiStyle

/**
 * Some Android pickers put the checked lesson flush with the top edge,
 * leaving earlier lessons and Free typing out of sight. Reveal the rows
 * above it once, at the final font scale, without changing the checked row.
 */
internal fun ListView.showPracticeContext() {
    doOnPreDraw {
        val position = checkedItemPosition
        if (position <= 0 || firstVisiblePosition != position) return@doOnPreDraw
        val current = getChildAt(0) ?: return@doOnPreDraw
        val space = height - paddingTop - paddingBottom
        val delta = practiceScroll(space, current.height, current.top - paddingTop)
        if (delta < 0) scrollListBy(delta)
    }
}

internal fun practiceScroll(space: Int, row: Int, top: Int): Int {
    if (row <= 0 || row >= space || top < 0) return 0
    return minOf(0, top - (space - row) / 2)
}

/** A native single-choice list. Let the secondary line wrap instead of clipping the lesson. */
internal class PracticeRows(style: UiStyle, choices: List<Pair<String, String>>) : BaseAdapter() {
    private val labels = choices.map { (_, label) ->
        SpannableString(label).apply {
            val hint = label.indexOf('\n')
            if (hint >= 0) {
                setSpan(RelativeSizeSpan(.86f), hint + 1, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(ForegroundColorSpan(style.muted), hint + 1, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
    }
    private val ink = style.ink
    private val inset = style.dp(18)
    private val edge = style.dp(8)
    private val minimum = style.dp(60)
    private val gap = style.dp(2).toFloat()
    override fun getCount() = labels.size
    override fun getItem(position: Int) = labels[position]
    override fun getItemId(position: Int) = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val row = convertView as? CheckedTextView
            ?: (LayoutInflater.from(parent.context).inflate(
                android.R.layout.simple_list_item_single_choice, parent, false,
            ) as CheckedTextView).apply {
                layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
                minimumHeight = minimum
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                setPaddingRelative(inset, edge, inset, edge)
                setSingleLine(false)
                ellipsize = null
                textSize = 16f
                setLineSpacing(gap, 1f)
                setTextColor(ink)
            }
        row.text = getItem(position)
        return row
    }
}
