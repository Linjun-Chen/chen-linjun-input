// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class CandidateScaleTest : StringSpec({
    "slider retains all twelve sizes supported by the keyboard" {
        (0..CandidateScale.STEPS).map(CandidateScale::percent) shouldBe (85..140 step 5).toList()
        for (x in 85..140 step 5) CandidateScale.percent(CandidateScale.position(x)) shouldBe x
    }
    "out of range and non step values stay on the supported grid" {
        listOf(Int.MIN_VALUE, 87, 88, 97, 98, 141, Int.MAX_VALUE).map(CandidateScale::position) shouldBe listOf(0, 0, 1, 2, 3, 11, 11)
        CandidateScale.percent(-1) shouldBe 85
        CandidateScale.percent(12) shouldBe 140
    }
    "compact standard and large presets are distinct and reversible" {
        CandidateScale.presets shouldBe listOf(85, 100, 120)
        CandidateScale.presets.map(CandidateScale::position) shouldBe listOf(0, 3, 7)
    }
    "preview honors the active theme and preserves the base at standard size" {
        CandidateScale.sp(18f, 100) shouldBe 18f
        CandidateScale.sp(20f, 85) shouldBe 17f
        CandidateScale.sp(20f, 120) shouldBe 24f
        CandidateScale.sp(20f, 140) shouldBe 28f
    }
})
