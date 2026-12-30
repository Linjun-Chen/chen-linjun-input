// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class VocalEventTest : StringSpec({
    fun scores(voice: Float, laugh: Float = 0f, sob: Float = 0f) =
        FloatArray(46).also { it[0] = voice; it[13] = laugh; it[19] = sob }

    val patch = scores(.84f, .005f)
    val beginning = scores(.82f, .006f)
    val ending = scores(.24f, .002f)
    "a weak label alone never changes clear speech or a short tap" {
        for (frames in listOf(-1, 0, 7_999, 48_001)) {
            ShortVoiceCheck.needsVocalCheck(frames, patch) shouldBe false
        }
        for (frames in listOf(8_000, 15_600, 48_000)) {
            ShortVoiceCheck.needsVocalCheck(frames, patch) shouldBe true
            ShortVoiceCheck.needsVocalCheck(frames, scores(.95f, .002f)) shouldBe false
            ShortVoiceCheck.needsVocalCheck(frames, scores(.94f, .0002f)) shouldBe true
            ShortVoiceCheck.needsVocalCheck(frames, scores(.91f, .0001f)) shouldBe false
            ShortVoiceCheck.needsVocalCheck(frames, scores(.59f, .004f)) shouldBe false
            ShortVoiceCheck.needsVocalCheck(frames, scores(.84f, .02f)) shouldBe false
        }
    }
    "a repeated laughter cue needs agreement across time and an uncertain reading" {
        ShortVoiceCheck.repeatedVocalEvent(patch, beginning, ending) shouldBe true
        ShortVoiceCheck.repeatedVocalEvent(patch, ending, beginning) shouldBe true
        ShortVoiceCheck.repeatedVocalEvent(patch, beginning, beginning) shouldBe false
        ShortVoiceCheck.repeatedVocalEvent(patch, beginning, scores(.1f)) shouldBe false
        ShortVoiceCheck.repeatedVocalEvent(scores(.93f, .011f), beginning, beginning) shouldBe true
        ShortVoiceCheck.repeatedVocalEvent(scores(.93f), beginning, ending) shouldBe false
    }
    "a different isolated event cannot confirm laughter over a spoken word" {
        for (event in listOf(23, 33, 36, 42, 43, 44, 45)) {
            val mixed = ending.copyOf().also { it[event] = .7f }
            ShortVoiceCheck.repeatedVocalEvent(patch, mixed, beginning) shouldBe false
            ShortVoiceCheck.repeatedVocalEvent(patch, beginning, mixed) shouldBe false
        }
    }
    "a short voiced burst needs strong local evidence or two weak speech halves" {
        val combined = scores(.92f, .0004f)
        val weak = scores(.25f, sob = .015f)
        val loud = scores(.80f, sob = .2f)
        ShortVoiceCheck.repeatedVocalEvent(combined, beginning, loud) shouldBe true
        ShortVoiceCheck.repeatedVocalEvent(combined, beginning, weak) shouldBe false
        ShortVoiceCheck.repeatedVocalEvent(combined, scores(.55f), weak) shouldBe true
        ShortVoiceCheck.repeatedVocalEvent(scores(.97f, .0004f), beginning, loud) shouldBe false
        ShortVoiceCheck.repeatedVocalEvent(combined, scores(.55f), scores(.2f, sob = .009f)) shouldBe false
    }
    "no missing or invalid patch can add a confirmation" {
        val before = patch.copyOf()
        for (bad in listOf(null, FloatArray(45), scores(.95f, Float.NaN), scores(.7f, sob = -1f))) {
            ShortVoiceCheck.needsVocalCheck(9_600, bad) shouldBe false
            ShortVoiceCheck.repeatedVocalEvent(bad, beginning, ending) shouldBe false
            ShortVoiceCheck.repeatedVocalEvent(patch, bad, ending) shouldBe false
            ShortVoiceCheck.repeatedVocalEvent(patch, beginning, bad) shouldBe false
        }
        patch.contentEquals(before) shouldBe true
    }
})
