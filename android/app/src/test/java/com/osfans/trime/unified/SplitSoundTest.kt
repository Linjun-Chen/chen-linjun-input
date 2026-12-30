// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class SplitSoundTest : StringSpec({
    fun scores(voice: Float, laugh: Float = .0f, other: Float = .0f) =
        FloatArray(46).apply { this[0] = voice; this[13] = laugh; this[42] = other }
    val whole = scores(.81f, .004f)
    val left = scores(.12f, .012f)
    val right = scores(.84f, .005f)
    "one weak laughter label cannot block ordinary short speech" {
        ShortVoiceCheck.confirmedEvent(whole, right, right) shouldBe false
        ShortVoiceCheck.confirmedEvent(scores(.81f), left, right) shouldBe false
        ShortVoiceCheck.needsHead(scores(.83f, .002f), right) shouldBe false
    }
    "laughter must persist across different windows" {
        ShortVoiceCheck.confirmedEvent(whole, left, right) shouldBe true
        ShortVoiceCheck.confirmedEvent(whole, right, left) shouldBe true
        ShortVoiceCheck.confirmedEvent(scores(.70f, .011f), right, right) shouldBe true
        ShortVoiceCheck.confirmedEvent(scores(.70f, .011f), right, scores(.80f)) shouldBe false
    }
    "two weak speech halves still require a separate event signal" {
        val head = scores(.14f, other = .08f)
        val tail = scores(.39f)
        ShortVoiceCheck.confirmedEvent(whole, head, tail) shouldBe true
        ShortVoiceCheck.confirmedEvent(whole, scores(.13f), tail) shouldBe false
        ShortVoiceCheck.confirmedEvent(whole, head, scores(.45f)) shouldBe false
        ShortVoiceCheck.confirmedEvent(whole, scores(.45f, other = .7f), tail) shouldBe false
        ShortVoiceCheck.confirmedEvent(scores(.72f), head, tail) shouldBe false
        ShortVoiceCheck.confirmedEvent(scores(.72f), head, scores(.22f, other = .02f)) shouldBe true
    }
    "mixed content, invalid results and missing data stay on the old decision path" {
        val head = scores(.17f, other = .2f)
        val tail = scores(.25f)
        for (bad in listOf(null, FloatArray(4), scores(.3f, Float.NaN), scores(-.1f))) {
            ShortVoiceCheck.confirmedEvent(bad, head, tail) shouldBe false
            ShortVoiceCheck.confirmedEvent(whole, bad, tail) shouldBe false
            ShortVoiceCheck.confirmedEvent(whole, head, bad) shouldBe false
        }
        head[12] = .90f
        ShortVoiceCheck.confirmedEvent(whole, head, tail) shouldBe false
    }
})
