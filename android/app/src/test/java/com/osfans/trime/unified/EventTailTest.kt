// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class EventTailTest : StringSpec({
    fun scores(voice: Float, event: Float = .0f) = FloatArray(46).apply {
        this[0] = voice
        this[44] = event
    }
    "use the extra half-window only for borderline complete short sounds" {
        val unsure = scores(.85f)
        ShortVoiceCheck.needsTail(7999, unsure) shouldBe false
        for (size in listOf(8000, 15600, 48000)) {
            ShortVoiceCheck.needsTail(size, unsure) shouldBe true
            ShortVoiceCheck.needsTail(size, scores(.9f)) shouldBe false
            ShortVoiceCheck.needsTail(size, scores(.98f, .003f)) shouldBe true
            ShortVoiceCheck.needsTail(size, scores(.98f, .00299f)) shouldBe false
        }
        ShortVoiceCheck.needsTail(48001, unsure) shouldBe false
    }
    "never bypass a review that is already required or add time for confident speech" {
        for (voice in listOf(.2f, .599f, .94f, 1f)) {
            ShortVoiceCheck.needsTail(24000, scores(voice)) shouldBe false
            ShortVoiceCheck.needsTail(24000, scores(voice, .02f)) shouldBe false
        }
    }
    "only a clear event with low competing speech can ask for a preview" {
        ShortVoiceCheck.tailEvent(scores(.49f, .25f)) shouldBe true
        ShortVoiceCheck.tailEvent(scores(.5f, .85f)) shouldBe false
        ShortVoiceCheck.tailEvent(scores(.1f, .249f)) shouldBe false
        ShortVoiceCheck.tailEvent(scores(.1f, .45f).apply { this[12] = .93f }) shouldBe false
        ShortVoiceCheck.tailEvent(scores(.1f, .45f).apply { this[2] = .91f }) shouldBe false
    }
    "invalid optional evidence is ignored in either pass" {
        val cases = listOf(null, FloatArray(0), FloatArray(45), scores(.85f, Float.NaN),
            scores(Float.NaN, .97f), scores(.89f, -1f), scores(.89f, 1.1f))
        for (entry in cases) {
            ShortVoiceCheck.needsTail(23000, entry) shouldBe false
            ShortVoiceCheck.tailEvent(entry) shouldBe false
        }
    }
    "the strongest patch may lie at either end of a take without changing samples" {
        val n = ShortVoiceCheck.FRAME
        val event = FloatArray(n) { if (it % 2 == 0) .2f else -.1f }
        val empty = FloatArray(48000 - n)
        for (audio in listOf(event + empty, empty + event)) {
            val spare = FloatArray(n)
            val frozen = audio.copyOf()
            ShortVoiceCheck.window(audio, audio.size, spare) shouldBe true
            spare.first().let { it > .29f } shouldBe true
            spare.last().let { it < -.29f } shouldBe true
            audio.contentEquals(frozen) shouldBe true
        }
    }
})
