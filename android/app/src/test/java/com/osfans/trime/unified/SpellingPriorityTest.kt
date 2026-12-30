// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class SpellingPriorityTest : StringSpec({
    val defaults = InputOptions.Fuzzy.entries.filter { it.initial }.toSet()
    "defaults use the same order and sounds in either layout" {
        val draft = SpellingPriority(defaults, true)
        draft.change() shouldBe SpellingPriority.Change.NONE
        for (group in InputOptions.Fuzzy.entries) draft.enabled(group) shouldBe group.initial
        draft.preferExact shouldBe true
    }
    "changing order only never requests a dictionary rebuild" {
        val draft = SpellingPriority(defaults, false)
        draft.preferExact = true
        draft.change() shouldBe SpellingPriority.Change.ORDER
        draft.preferExact = false
        draft.change() shouldBe SpellingPriority.Change.NONE
        draft.tip(false, true, false).first.contains("原顺序") shouldBe true
    }
    "all combinations can be edited and reverted without touching the original" {
        val groups = InputOptions.Fuzzy.entries
        repeat(1 shl groups.size) { mask ->
            val original = groups.filterIndexed { i, _ -> (mask shr i) and 1 != 0 }.toSet()
            val draft = SpellingPriority(original, false)
            for (group in groups) {
                val before = group in original
                draft.select(group, !before)
                draft.change() shouldBe SpellingPriority.Change.SOUNDS
                (group in original) shouldBe before
                draft.select(group, before)
                draft.change() shouldBe SpellingPriority.Change.NONE
            }
        }
    }
    "changing both then undoing a pair leaves just the order change" {
        val draft = SpellingPriority(defaults, true)
        draft.preferExact = false
        draft.select(InputOptions.Fuzzy.NL, true)
        draft.change() shouldBe SpellingPriority.Change.SOUNDS
        draft.select(InputOptions.Fuzzy.NL, false)
        draft.change() shouldBe SpellingPriority.Change.ORDER
    }
    "compact copy leaves examples out and explains how to tap" {
        val tip = SpellingPriority(defaults, true).tip(false, true, false)
        tip.first.contains("点选") shouldBe true
        tip.second.contains("tap") shouldBe true
        tip.first.contains("→") shouldBe false
        tip.second.contains("→") shouldBe false
    }
    "examples use enabled pairs in either language" {
        val groups = InputOptions.Fuzzy.entries
        repeat(1 shl groups.size) { mask ->
            val active = groups.filterIndexed { i, _ -> (mask shr i) and 1 != 0 }.toSet()
            val tip = SpellingPriority(active, true).tip(true, true, false)
            val available = active.any { it != InputOptions.Fuzzy.NL }
            tip.first.contains("空格") shouldBe available
            tip.second.contains("Space") shouldBe available
            tip.first.contains("jinmidu") shouldBe (InputOptions.Fuzzy.IN in active)
            tip.second.contains("jinmidu") shouldBe (InputOptions.Fuzzy.IN in active)
        }
    }
    "indicate priority conflicts in both layouts without changing them" {
        val draft = SpellingPriority(defaults, true)
        for (detail in listOf(false, true)) {
            val fly = draft.tip(detail, false, false)
            fly.first.contains("双拼") shouldBe true
            fly.second.contains("Double Pinyin") shouldBe true
            val streets = draft.tip(detail, true, true)
            streets.first.contains("地址优先") shouldBe true
            streets.second.contains("Street priority") shouldBe true
        }
        draft.change() shouldBe SpellingPriority.Change.NONE
    }
})
