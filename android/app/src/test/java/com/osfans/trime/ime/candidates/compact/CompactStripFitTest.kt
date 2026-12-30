// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.ime.candidates.compact

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class CompactStripFitTest : StringSpec({
    val auto = CompactCandidateMode.AUTO_FILL
    fun fit(w: Int, span: Int, count: Int) = CompactStripFit.measure(auto, w, span, 3, count)

    "first candidate update before width and split window resizing" {
        val state = CompactStripPass()
        state.reset(fit(0, 6, 3))
        fit(0, 6, 3).minWidth shouldBe 0
        state.resized(fit(953, 6, 3)) shouldBe true
        fit(953, 6, 3).minWidth shouldBe 155
        state.resized(fit(953, 6, 3)) shouldBe false
        state.resized(fit(721, 6, 3)) shouldBe true
        state.resized(fit(721, 8, 3)) shouldBe true
        fit(721, 8, 3).minWidth shouldBe 87
        state.resized(fit(953, 6, 3)) shouldBe true
    }

    "a clipped row receives exactly one growth pass for each width or candidate update" {
        val state = CompactStripPass()
        state.reset(fit(953, 6, 4))
        state.stretch(0, 4) shouldBe false
        state.stretch(2, 4) shouldBe true
        state.stretch(3, 4) shouldBe false
        state.resized(fit(953, 6, 4)) shouldBe false
        state.stretch(2, 4) shouldBe false
        state.resized(fit(780, 6, 4)) shouldBe true
        state.stretch(2, 4) shouldBe true
        state.reset(fit(780, 6, 4))
        state.stretch(2, 4) shouldBe true
        state.reset(fit(780, 6, 4))
        state.stretch(4, 4) shouldBe false
        state.reset(fit(780, 6, 0))
        state.stretch(0, 0) shouldBe false
    }

    "all user column counts and fill modes keep a bounded width" {
        var cases = 0
        for (w in listOf(-1, 0, 1, 64, 360, 720, 953, 1080, 2400, 3840)) {
            for (spans in 0..12) for (gap in listOf(-1, 0, 1, 3, 12, 480)) for (n in 0..14) {
                for (mode in CompactCandidateMode.entries) {
                    val got = CompactStripFit.measure(mode, w, spans, gap, n)
                    val size = spans.coerceAtLeast(1)
                    val expected = if (mode == auto) (w.coerceAtLeast(0) / size - gap.coerceAtLeast(0)).coerceAtLeast(0) else 0
                    check(got.minWidth == expected)
                    check((got.grow == 1f) == (mode == CompactCandidateMode.ALWAYS_FILL || mode == auto && n >= size))
                    check(got.shouldStretch(n - 1, n) == (mode == auto && n >= 2 && n < size))
                    check(!got.shouldStretch(n, n))
                    cases++
                }
            }
        }
        cases shouldBe 35100
    }

    "the displayed recycler owns the listener and the final layout always updates the expansion offset" {
        val file = "main/java/com/osfans/trime/ime/candidates/compact/CompactCandidateDelegate.kt"
        val text = sequenceOf("src", "app/src").map { File(it, file) }.first { it.isFile }.readText()
        text.contains("object : RecyclerView(context)") shouldBe false
        text.substringAfter("context.recyclerView(R.id.candidate_view)").substringBefore("private fun resizeStrip").contains("addOnLayoutChangeListener") shouldBe true
        val callback = text.substringAfter("override fun onLayoutCompleted").substringBefore("private val separatorDrawable")
        callback.contains("return") shouldBe false
        callback.contains("refreshUnrolled(cnt)") shouldBe true
        text.contains("selectCandidate(position, global = true") shouldBe true
    }
})
