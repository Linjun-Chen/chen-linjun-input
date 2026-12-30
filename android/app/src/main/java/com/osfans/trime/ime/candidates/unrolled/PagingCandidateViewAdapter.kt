/*
 * SPDX-FileCopyrightText: 2015 - 2024 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.ime.candidates.unrolled

import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.osfans.trime.core.CandidateProto
import com.osfans.trime.data.theme.ThemeScope
import com.osfans.trime.ime.candidates.CandidateItemUi
import com.osfans.trime.ime.candidates.CandidateViewHolder

open class PagingCandidateViewAdapter(
    val scope: ThemeScope,
) : RecyclerView.Adapter<CandidateViewHolder>() {
    private var items: List<CandidateProto> = emptyList()

    override fun getItemCount() = items.size

    var offset: Int = 0
        private set

    var highlightedIndex: Int = -1
        private set

    @android.annotation.SuppressLint("NotifyDataSetChanged")
    fun replacePage(items: List<CandidateProto>, offset: Int = 0, highlightedIndex: Int = -1) {
        if (this.items.isEmpty() && items.isEmpty()) return
        this.items = items
        this.offset = offset
        this.highlightedIndex = highlightedIndex
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int,
    ): CandidateViewHolder = CandidateViewHolder(CandidateItemUi(parent.context, scope))

    override fun onBindViewHolder(
        holder: CandidateViewHolder,
        position: Int,
    ) {
        val item = items[position]
        val idx = position + offset
        val highlighted = idx == highlightedIndex
        holder.ui.update(item, highlighted)
        holder.text = item.text
        holder.comment = item.displayComment
        holder.idx = idx
    }
}
