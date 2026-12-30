// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class HybridKeysTest : StringSpec({
    fun partial(layout: String) = PackedMixedFixture.legacy(layout)
    val p = partial("rime_ice")
    val x = partial("double_pinyin_flypy")
    val full = p.toMap()
    val fly = x.toMap()
    val source = PersonalPhrases.Entry("我五分钟后到。", "wfw", 81)
    "Both ends work in full Pinyin" { listOf("usbjiek", "usbjkou").all { full[it] == "USB接口" } shouldBe true }
    "Both ends work in Xiaohe" { listOf("usbjpk", "usbjkz").all { fly[it] == "USB接口" } shouldBe true }
    "Each partial spelling has one answer" { listOf(p,x).all { it.size > 1000 && it.size == it.toMap().size } shouldBe true }
    "Overlapping keys agree" { full.keys.intersect(fly.keys).all { full[it] == fly[it] } shouldBe true }
    "Keep original abbreviations and English words" {
        (full.keys + fly.keys).intersect(setOf("usbjk","aizs","sdk","hip","wind","problem","probe","webb","prob")).isEmpty() shouldBe true
    }
    "Ordinary and Xiaohe initials" { listOf("aivus","aivuu","aizuz").all { fly[it] == "AI助手" } shouldBe true }
    "Copied drafts only carry text" { ReplyCopy.draft(source, false) shouldBe source.text }
    "Do not reveal private phrases" { ReplyCopy.draft(source, true) shouldBe null }
    "An unchanged copy cannot be saved again" { ReplyCopy.changed(source.text, "  我五分钟后到。  ") shouldBe false }
    "Edited copies may use new letters and preserve both replies" {
        val newer = PersonalPhrases.Entry("我十分钟后到。", "wsf", 10)
        ReplyCopy.changed(source.text, newer.text) shouldBe true
        val both = listOf(source, newer)
        PersonalPhrases.parse(PersonalPhrases.formatted(both)) shouldBe both
    }
    "Reject unusable templates without truncation" {
        listOf("", " ", "x".repeat(129)).all { ReplyCopy.draft(source.copy(text = it), false) == null } shouldBe true
    }
    "A new tap only reply never takes over an earlier shortcut" {
        val newer = source.copy(text = "我十分钟后到。", code = "", weight = 10)
        PersonalPhrases.shortcutTable(listOf(source, newer)) shouldBe PersonalPhrases.shortcutTable(listOf(source))
    }
})
