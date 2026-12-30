// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.ime.candidates.unrolled

import android.annotation.SuppressLint
import android.view.View
import androidx.recyclerview.widget.RecyclerView

/** Only for the scrollable expanded panel. The compact strip keeps its own dimensions. */
internal class WholeCandidateRows(
    private val minimum: Int,
    private val spacing: Int,
) : RecyclerView.OnScrollListener(), View.OnLayoutChangeListener {
    private var fit: CandidateRowFit? = null

    val itemHeight: Int get() = fit?.item ?: minimum

    fun attach(list: RecyclerView) {
        list.addOnLayoutChangeListener(this)
        list.addOnScrollListener(this)
        list.isVerticalScrollBarEnabled = true
        list.scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
        list.clipToPadding = true
    }

    @SuppressLint("NotifyDataSetChanged")
    override fun onLayoutChange(
        view: View, left: Int, top: Int, right: Int, bottom: Int,
        oldLeft: Int, oldTop: Int, oldRight: Int, oldBottom: Int,
    ) {
        val list = view as RecyclerView
        val height = bottom - top
        if (height <= 0) return
        val measured = CandidateRowFit.measure(height, minimum, spacing)
        if (measured == fit) return
        fit = measured
        list.setPadding(list.paddingLeft, measured.top, list.paddingRight, measured.bottom)
        // Flexbox caches line dimensions. Rebind all cells only when the viewport changes.
        if ((list.adapter?.itemCount ?: 0) > 0) {
            list.adapter?.notifyDataSetChanged()
            list.scrollToPosition(0)
        }
    }

    override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
        if (newState != RecyclerView.SCROLL_STATE_IDLE) return
        val plan = fit ?: return
        val manager = recyclerView.layoutManager ?: return
        if (recyclerView.isComputingLayout || recyclerView.hasPendingAdapterUpdates()) return
        val first = manager.getChildAt(0) ?: return
        val correction = plan.settle(manager.getDecoratedTop(first))
        if (correction != 0 && recyclerView.canScrollVertically(correction)) {
            recyclerView.scrollBy(0, correction)
        }
    }
}
