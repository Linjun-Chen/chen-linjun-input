// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified.choice

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class SentenceSignalTest : StringSpec({
    "only long complete readings have up to 8 ms extra, never shorthand" {
        for (n in -1..32) {
            LocalChoice.inferenceBudget(n) shouldBe (if (n in 9..12) 36 else 28)
        }
    }
    "only the six known non-first slots can request a move" {
        val signals = (2..7).map { LocalChoice.sentenceEvent(it) }
        signals shouldBe (10..15).map { (1 shl 30) + 16 * it }
        signals.toSet().intersect((1..4).map { InitialsChoice.event(it) }.toSet()).isEmpty() shouldBe true
        for (slot in listOf(Int.MIN_VALUE, -1, 0, 1, 8, 9, Int.MAX_VALUE)) {
            runCatching { LocalChoice.sentenceEvent(slot) }.isFailure shouldBe true
        }
    }
})
