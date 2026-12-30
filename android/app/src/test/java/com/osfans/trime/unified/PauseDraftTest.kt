// SPDX-License-Identifier: MIT
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class PauseDraftTest : StringSpec({
    val rate = 16000
    fun sound(n: Int = 48 * rate) = FloatArray(n) { .1f }
    "all accepted lengths cover the tail including incomplete frames" {
        for (n in listOf(640001, 640321, 672000, 699999, 840320, 900719, 959999, 960000)) {
            val ends = PausePlan.ends(sound(n), rate, 12) { false }!!
            ends.last() shouldBe n
            var from = 0
            for (end in ends) {
                (end > from && end <= n) shouldBe true
                if (end != n) end % 640 shouldBe 0
                from = end
            }
        }
    }
    "the quieter gap near the nominal boundary is favored" {
        val pcm = sound()
        pcm.fill(0f, 13 * rate, 14 * rate)
        val ends = PausePlan.ends(pcm, rate, 12) { false }!!
        (ends.first() in (13 * rate)..(14 * rate)) shouldBe true
    }
    "sample order and spacing survive a single pass" {
        val pcm = FloatArray(48 * rate) { .1f + it / 10000000f }
        val parts = listOf("你好", "Google", "Drive", "同步")
        var pos = 0
        var calls = 0
        val draft = PauseDraft.read(pcm, rate, { part ->
            part.contentEquals(pcm.copyOfRange(pos, pos + part.size)) shouldBe true
            pos += part.size
            parts[calls++]
        }) { false }
        pos shouldBe pcm.size
        calls shouldBe 4
        draft shouldBe "你好Google Drive同步"
    }
    "length silence and format outside the contract never call ASR" {
        var calls = 0
        for (pcm in listOf(sound(640000), sound(960001), FloatArray(800000), sound().apply { this[987] = Float.NaN })) {
            PauseDraft.read(pcm, rate, { calls++; "你好 Google Drive" }) { false } shouldBe null
        }
        PauseDraft.read(sound(), 8000, { calls++; "你好 Google Drive" }) { false } shouldBe null
        calls shouldBe 0
    }
    "cancellation during planning or decoding discards partial text immediately" {
        var calls = 0
        var checks = 0
        PauseDraft.read(sound(), rate, { calls++; "你好 Google Drive" }) { ++checks > 4 } shouldBe null
        calls shouldBe 0
        PauseDraft.read(sound(), rate, { calls++; "你好 Google Drive" }) { calls >= 2 } shouldBe null
        calls shouldBe 2
    }
    "missing parts and decoder errors route to the original draft" {
        for (failure in 0..4) {
            var calls = 0
            PauseDraft.read(sound(), rate, {
                if (++calls == 2) when (failure) {
                    0 -> null
                    1 -> "  "
                    2 -> throw IllegalStateException()
                    3 -> throw UnsatisfiedLinkError()
                    else -> "a".repeat(4097)
                } else "你好 Google Drive"
            }) { false } shouldBe null
            calls shouldBe 2
        }
    }
    "monolingual results and numbers alone cannot enable the mixed branch" {
        for (word in listOf("中文", "hello world", "1234")) {
            PauseDraft.read(sound(), rate, { word }) { false } shouldBe null
        }
        BilingualCheck.mixed("今 123 Hello world") shouldBe false
        BilingualCheck.mixed("今天 123 Hello") shouldBe false
        BilingualCheck.mixed("今天 Google Drive") shouldBe true
    }
    "quick detector absence falls back without losing audio" {
        QuickCoverage.supported(null, sound(), rate, true) { false } shouldBe false
        QuickCoverage.supported(null, sound(), rate, false) { error("blocked") } shouldBe false
    }
})
