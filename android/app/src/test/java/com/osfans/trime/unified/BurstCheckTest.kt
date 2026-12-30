// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import kotlin.math.sin
import kotlin.random.Random

class BurstCheckTest : StringSpec({
    fun scores(speech: Float, event: Float = 0f) =
        FloatArray(46).apply { this[0] = speech; this[23] = event }

    "periodic vowels and silence never use the burst path" {
        val length = ShortVoiceCheck.FRAME
        for (f in listOf(0, 90, 145, 185, 240, 300, 375)) {
            val samples = FloatArray(length) { sin(it * f * 2 * Math.PI / 16000).toFloat() }
            ShortVoiceCheck.irregular(samples) shouldBe false
        }
    }
    "irregular energy can request more evidence but cannot decide an event" {
        val source = Random(687213)
        val burst = FloatArray(ShortVoiceCheck.FRAME) { if (it in 3201..7000) source.nextFloat() - .5f else 0f }
        val copy = burst.copyOf()
        ShortVoiceCheck.irregular(burst) shouldBe true
        burst.contentEquals(copy) shouldBe true
        ShortVoiceCheck.splitBurst(scores(.96f), scores(.1f), scores(.10f)) shouldBe false
    }
    "silence, missing rows, invalid audio and truncated frames are ignored" {
        val n = ShortVoiceCheck.FRAME
        for (a in arrayOf(null, FloatArray(n - 1), FloatArray(n + 1), FloatArray(n) { Float.NaN },
                FloatArray(n) { Float.POSITIVE_INFINITY }, FloatArray(n) { if (it == 777) 1f else 0f })) {
            ShortVoiceCheck.irregular(a) shouldBe false
        }
        for (bad in arrayOf(null, FloatArray(7), scores(.1f, Float.NaN), scores(.2f, 1.2f), scores(-1f))) {
            ShortVoiceCheck.splitBurst(scores(.95f), bad, scores(.18f, .55f)) shouldBe false
            ShortVoiceCheck.splitBurst(scores(.95f), scores(.18f, .55f), bad) shouldBe false
            ShortVoiceCheck.splitBurst(bad, scores(.18f, .55f), scores(.12f, .67f)) shouldBe false
        }
    }
    "both halves must be weak in speech and separately support an event" {
        val whole = scores(.95f)
        val weak = scores(.2f, .02f)
        ShortVoiceCheck.splitBurst(whole, weak, weak) shouldBe true
        ShortVoiceCheck.splitBurst(whole, weak, scores(.1f, .0099f)) shouldBe false
        ShortVoiceCheck.splitBurst(whole, scores(.09f), scores(.11f, .34f)) shouldBe true
        ShortVoiceCheck.splitBurst(whole, scores(.3f), scores(.12f, .93f)) shouldBe false
        ShortVoiceCheck.splitBurst(whole, scores(.13f, .7f), scores(.3f, .7f)) shouldBe false
        ShortVoiceCheck.splitBurst(whole, scores(.09f).apply { this[12] = .67f }, weak) shouldBe false
        ShortVoiceCheck.splitBurst(whole, scores(.09f, .26f), scores(.11f).apply { this[1] = .81f }) shouldBe false
        ShortVoiceCheck.splitBurst(scores(.89f, .014f), weak, scores(.19f)) shouldBe true
    }
})
