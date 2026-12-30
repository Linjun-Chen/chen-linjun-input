/*
 * SPDX-FileCopyrightText: 2015 - 2025 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.ime.candidates.unrolled.window

import com.osfans.trime.unified.ImeDiagnostics

import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.RectShape
import android.view.View
import androidx.lifecycle.LifecycleCoroutineScope
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import com.osfans.trime.daemon.RimeSession
import com.osfans.trime.data.theme.Theme
import com.osfans.trime.data.theme.ThemeScope
import com.osfans.trime.ime.bar.InputBarDelegate
import com.osfans.trime.ime.bar.UnrollButtonStateMachine
import com.osfans.trime.ime.broadcast.InputBroadcastReceiver
import com.osfans.trime.ime.candidates.CandidateViewHolder
import com.osfans.trime.ime.candidates.compact.CompactCandidateDelegate
import com.osfans.trime.core.Candidates
import com.osfans.trime.ime.candidates.unrolled.PagingCandidateViewAdapter
import com.osfans.trime.ime.candidates.unrolled.UnrolledCandidateLayout
import com.osfans.trime.ime.core.InputView
import com.osfans.trime.ime.core.TrimeInputMethodService
import com.osfans.trime.ime.keyboard.KeyboardWindow
import com.osfans.trime.ime.window.BoardWindow
import com.osfans.trime.ime.window.BoardWindowManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import org.kodein.di.DI
import org.kodein.di.instance
import splitties.dimensions.dp
import kotlin.math.max

abstract class BaseUnrolledCandidateWindow(di: DI) :
    BoardWindow.NoBarBoardWindow(di),
    InputBroadcastReceiver {
    protected val service: TrimeInputMethodService by instance()
    protected val rime: RimeSession by instance()
    protected val scope: ThemeScope by instance()
    private val inputView: InputView by instance()
    private val bar: InputBarDelegate by instance()
    private val windowManager: BoardWindowManager by instance()
    private val compactCandidate: CompactCandidateDelegate by instance()

    protected val theme: Theme
        get() = scope.theme

    private lateinit var lifecycleCoroutineScope: LifecycleCoroutineScope
    private lateinit var candidateLayout: UnrolledCandidateLayout

    protected val separatorDrawable by lazy {
        ShapeDrawable(RectShape()).apply {
            val spacing = theme.style.candidateSpacing
            val intrinsicSize = max(spacing, context.dp(spacing)).toInt()
            intrinsicWidth = intrinsicSize
            intrinsicHeight = intrinsicSize
            paint.color = scope.colors.candidateSeparatorColor
        }
    }

    override fun refreshColors() {
        if (!::candidateLayout.isInitialized) return
        // the decorations share this drawable, so re-coloring its paint repaints the dividers
        separatorDrawable.paint.color = scope.colors.candidateSeparatorColor
        candidateLayout.refreshColors()
        // visible rows re-apply their colors on rebind
        adapter.notifyDataSetChanged()
    }

    abstract fun onCreateCandidateLayout(): UnrolledCandidateLayout

    final override fun onCreateView(): View {
        candidateLayout =
            onCreateCandidateLayout().apply {
                recyclerView.apply {
                    // disable item cross-fade animation
                    itemAnimator = null
                }
            }
        return candidateLayout
    }

    abstract val adapter: PagingCandidateViewAdapter
    abstract val layoutManager: RecyclerView.LayoutManager

    private val pageSize = if (context.resources.configuration.screenHeightDp < 480) 12 else 24
    private var offsetJob: Job? = null
    private var pageJob: Job? = null
    private var stripOffset = -1
    private var page = 0
    private var generation = 0

    private fun showPage(index: Int, navigated: Boolean = false) {
        if (stripOffset < 0 || index < 0) return
        pageJob?.cancel()
        val request = ++generation
        val start = stripOffset + index * pageSize
        val highlighted = compactCandidate.adapter.highlightedIdx
        candidateLayout.pages.update(index + 1, false, false)
        adapter.replacePage(emptyList())
        pageJob = lifecycleCoroutineScope.launch {
            val items = rime.runOnReady { getCandidates(start, pageSize + 1) }
            if (request != generation || !windowManager.isAttached(this@BaseUnrolledCandidateWindow)) return@launch
            if (items.isEmpty()) {
                windowManager.attachWindow(KeyboardWindow)
                return@launch
            }
            page = index
            adapter.replacePage(items.take(pageSize), start, highlighted)
            candidateLayout.resetPosition()
            candidateLayout.pages.update(page + 1, page > 0, items.size > pageSize)
            if (navigated) ImeDiagnostics.candidatePage()
        }
    }

    override fun onCandidateListUpdate(data: Candidates.Bulk) {
        stripOffset = -1
        generation++
        pageJob?.cancel()
        adapter.replacePage(emptyList())
        candidateLayout.pages.update(1, false, false)
    }

    override fun onAttached() {
        lifecycleCoroutineScope = candidateLayout.findViewTreeLifecycleOwner()!!.lifecycleScope
        bar.unrollButtonStateMachine.push(UnrollButtonStateMachine.TransitionEvent.UnrolledCandidatesAttached)
        candidateLayout.pages.previous.setOnClickListener { showPage(page - 1, navigated = true) }
        candidateLayout.pages.next.setOnClickListener { showPage(page + 1, navigated = true) }
        offsetJob = lifecycleCoroutineScope.launch {
            // The manager finishes attaching this window after onAttached returns.
            yield()
            compactCandidate.unrolledCandidateOffset.collect { reported ->
                if (!windowManager.isAttached(this@BaseUnrolledCandidateWindow)) return@collect
                val total = compactCandidate.adapter.total
                if (total == 0) {
                    windowManager.attachWindow(KeyboardWindow)
                    return@collect
                }
                // Rime returns -1 when it has more candidates but no exact count.
                val offset = if (total > 0 && reported >= total) 0 else reported
                if (stripOffset != offset) {
                    stripOffset = offset
                    showPage(0)
                }
            }
        }
    }

    fun bindCandidateUiViewHolder(holder: CandidateViewHolder) {
        holder.itemView.run {
            setOnClickListener { _ ->
                if (holder.bindingAdapterPosition == RecyclerView.NO_POSITION) return@setOnClickListener
                val trace = ImeDiagnostics.action()
                val index = holder.idx
                val displayed = generation
                lifecycleCoroutineScope.launch {
                    rime.runOnReady {
                        if (displayed == generation) selectCandidate(index, global = true, trace = trace)
                    }
                }
            }
            setOnLongClickListener { view ->
                val available = holder.bindingAdapterPosition != RecyclerView.NO_POSITION
                if (available) inputView.showCandidateActionMenu(holder.idx, holder.text, view, global = true)
                available
            }
        }
    }

    override fun onDetached() {
        bar.unrollButtonStateMachine.push(
            UnrollButtonStateMachine.TransitionEvent.UnrolledCandidatesDetached,
            UnrollButtonStateMachine.BooleanKey.UnrolledCandidatesEmpty to
                (compactCandidate.adapter.total in 0..compactCandidate.layoutManager.childCount),
        )
        offsetJob?.cancel()
        stripOffset = -1
        generation++
        pageJob?.cancel()
    }
}
