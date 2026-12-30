// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class VoiceWindowTest : StringSpec({
    val size = ShortVoiceCheck.FRAME
    fun patch(voice: Float, laugh: Float = 0f, breath: Float = 0f) =
        FloatArray(46).also { it[0] = voice; it[13] = laugh; it[36] = breath }

    "two offsets align the same quiet recording without leaking adjacent PCM" {
        val frame = FloatArray(size)
        val raw = FloatArray(32_000) { if (it < 8_000) 0f else Float.NaN }
        raw[22] = .1f
        raw[23] = -.1f
        val before = raw.copyOf()
        for (left in listOf(true, false)) {
            val start = if (left) 0 else size - 8_000
            ShortVoiceCheck.edgeWindow(raw, 8_000, 0, left, frame) shouldBe true
            frame.count { it != 0f } shouldBe 2
            frame[22 + start] shouldBe .3f
            frame[23 + start] shouldBe -.3f
        }
        raw.contentEquals(before) shouldBe true
    }

    "a longer recording shifts the window around its peak in both directions" {
        val frame = FloatArray(size)
        val raw = FloatArray(48_000)
        for (start in listOf(0, 9_001, raw.size - size)) {
            raw.fill(0f)
            raw[start + size / 2] = -.5f
            raw[start + size / 2 + 1] = .5f
            for (left in listOf(true, false)) {
                ShortVoiceCheck.edgeWindow(raw, raw.size, start, left, frame) shouldBe true
                val peak = size / 2 + if (left) size / 3 else -size / 3
                frame[peak] shouldBe -.3f
                frame[peak + 1] shouldBe .3f
            }
        }
    }

    "do not inspect invalid lengths, missing input, silence or an aliased buffer" {
        val frame = FloatArray(size)
        val raw = FloatArray(48_000)
        for (n in listOf(-1, 7_999, 48_001)) ShortVoiceCheck.edgeWindow(raw, n, 0, false, frame) shouldBe false
        for (pos in listOf(-1, 0, Int.MAX_VALUE)) ShortVoiceCheck.edgeWindow(raw, size, pos, true, frame) shouldBe false
        raw[9_500] = Float.POSITIVE_INFINITY
        ShortVoiceCheck.edgeWindow(raw, 18_400, 0, false, frame) shouldBe false
        ShortVoiceCheck.edgeWindow(raw, 18_400, 0, false, null) shouldBe false
        ShortVoiceCheck.edgeWindow(null, 18_400, 0, false, frame) shouldBe false
        ShortVoiceCheck.edgeWindow(frame, size, 0, false, frame) shouldBe false
        ShortVoiceCheck.edgeWindow(frame, 18_400, 0, false, raw) shouldBe false
    }

    "an isolated event or a strong reading of both offsets never adds review" {
        val strong = patch(.96f)
        val event = patch(.25f, breath = .064f)
        val mixed = patch(.80f, breath = .04f)
        ShortVoiceCheck.acrossWindows(event, strong, strong, strong) shouldBe false
        ShortVoiceCheck.acrossWindows(event, event, mixed, mixed) shouldBe false
        ShortVoiceCheck.acrossWindows(event, strong, event, strong) shouldBe true
        ShortVoiceCheck.acrossWindows(strong, event, strong, event) shouldBe true
        ShortVoiceCheck.acrossWindows(strong, strong, patch(.1f, .011f), patch(.1f, .012f)) shouldBe false
        ShortVoiceCheck.acrossWindows(event, event, null, strong) shouldBe false
        ShortVoiceCheck.acrossWindows(event, patch(.2f, Float.NaN), event, strong) shouldBe false
    }

    "the whole patch and both parts have to agree before a laugh goes to preview" {
        val whole = patch(.96f, .0008f)
        val start = patch(.32f, .04f)
        val end = patch(.75f, .006f)
        ShortVoiceCheck.corroboratedHalves(whole, start, end) shouldBe true
        ShortVoiceCheck.corroboratedHalves(whole, end, start) shouldBe true
        ShortVoiceCheck.corroboratedHalves(whole, start, patch(.86f)) shouldBe false
        ShortVoiceCheck.corroboratedHalves(whole, end, patch(.2f, .03f, .85f)) shouldBe false
        ShortVoiceCheck.corroboratedHalves(whole, end, null) shouldBe false
        ShortVoiceCheck.corroboratedHalves(null, start, end) shouldBe false
        ShortVoiceCheck.corroboratedHalves(whole, FloatArray(45), end) shouldBe false
    }

    "two indistinct halves can still form a clear word" {
        val weak = patch(.12f, breath = .06f)
        ShortVoiceCheck.corroboratedHalves(patch(.93f), weak, weak) shouldBe false
        ShortVoiceCheck.corroboratedHalves(patch(.93f, breath = .002f), weak, weak) shouldBe true
    }
})
