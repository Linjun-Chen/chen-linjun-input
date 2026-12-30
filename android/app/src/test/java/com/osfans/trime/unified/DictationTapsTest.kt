// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class DictationTapsTest : StringSpec({
    fun guarded() = DictationTaps.RepeatWindow().apply { arm(1000L, 800f, 2200f, 70f, 300) }

    "never block normal typing or a rapid sequence without a voice tap" {
        val g = DictationTaps.RepeatWindow()
        repeat(1000) { g.repeatAt(it.toLong(), 800f, 2200f) shouldBe false }
    }
    "fast repeat over the returned keyboard cannot hit punctuation, send or mic" {
        val g = guarded()
        g.repeatAt(1000L, 800f, 2200f) shouldBe true
        g.repeatAt(1120L, 827f, 2164f) shouldBe true
        g.repeatAt(1300L, 800f, 2270f) shouldBe true
        g.repeatAt(1301L, 800f, 2200f) shouldBe false
    }
    "typing another key immediately releases the spot" {
        val g = guarded()
        g.repeatAt(1010L, 748f, 2250f) shouldBe false
        g.repeatAt(1040L, 800f, 2200f) shouldBe false
    }
    "a fresh confirmation replaces the old location" {
        val g = guarded()
        g.arm(1140L, 650f, 1550f, 60f, 250)
        g.repeatAt(1200L, 650f, 1550f) shouldBe true
        g.repeatAt(1205L, 800f, 2200f) shouldBe false
    }
    "out-of-order events cannot start suppression" {
        guarded().repeatAt(950L, 800f, 2200f) shouldBe false
    }
})
