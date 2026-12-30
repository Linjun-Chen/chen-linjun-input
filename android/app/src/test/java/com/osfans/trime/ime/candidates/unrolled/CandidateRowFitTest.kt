// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.ime.candidates.unrolled

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class CandidateRowFitTest : StringSpec({
    "four whole rows instead of a fifth orphaned pronunciation" {
        val fit = CandidateRowFit.measure(561, 126, 1)
        fit.rows shouldBe 4
        fit.item shouldBe 139
        fit.top + fit.bottom shouldBe 1
    }

    "integer remainder is shared above and below" {
        val fit = CandidateRowFit.measure(567, 126, 1)
        fit.rows shouldBe 4
        fit.top shouldBe 1
        fit.bottom shouldBe 2
    }

    "exact multiples do not change spacing" {
        CandidateRowFit.measure(508, 126, 1) shouldBe CandidateRowFit(4, 126, 1, 0, 0)
    }

    "a tiny viewport still has one usable row" {
        CandidateRowFit.measure(36, 48, 2) shouldBe CandidateRowFit(1, 34, 2, 0, 0)
        CandidateRowFit.measure(0, 0, 2) shouldBe CandidateRowFit(1, 1, 0, 0, 0)
    }

    "settling picks the nearest full row in either direction and includes padding" {
        val fit = CandidateRowFit.measure(562, 126, 1)
        fit.settle(1) shouldBe 0
        fit.settle(-16) shouldBe -17
        fit.settle(-138) shouldBe 1
        fit.settle(-69) shouldBe 70
        fit.settle(126) shouldBe -15
    }

    "settling is idempotent for negative offsets and distant rows" {
        for (height in listOf(174, 241, 360, 561, 568, 840, 901)) {
            val f = CandidateRowFit.measure(height, 101, 2)
            for (y in -1001..1001) {
                val delta = f.settle(y)
                check(kotlin.math.abs(delta) * 2 <= f.stride)
                check(f.settle(y - delta) == 0)
            }
        }
    }

    "one to twelve dp gaps and changing heights preserve every decorated row" {
        for (h in 1..2400) for (m in listOf(40, 48, 74, 126, 143, 181)) for (gap in 0..12) {
            val f = CandidateRowFit.measure(h, m, gap)
            check(f.item > 0 && f.top in 0..f.bottom && f.bottom - f.top <= 1)
            check(f.stride * f.rows + f.top + f.bottom == h)
            check(h < m + gap || f.item >= m)
        }
    }
})
