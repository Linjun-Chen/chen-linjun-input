// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class PrefixGuideTest : StringSpec({
    val root = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
    val settings = root.resolve("java/com/osfans/trime/unified/UnifiedSettingsActivity.kt").readText()
    val engine = root.resolve("assets/rime/lua/suishen_refine_initials.lua").readText()
    val ready = TypingTips.WordStep.READY
    "Simple uses one short example and Full explains a second spelling" {
        for (full in listOf(false, true)) {
            val hint = TypingTips.twoLetters(ready, full, true, false)!!
            for (s in listOf(hint.first, hint.second)) {
                s.contains("tiwe") shouldBe true
                s.contains("体温") shouldBe true
                s.contains("wche") shouldBe full
                s.contains("完成") shouldBe full
                s.contains('\n') shouldBe false
                if (!full) (s.length < 62) shouldBe true
            }
        }
    }
    "Examples respect privacy, keyboard and lesson switches" {
        for (step in TypingTips.WordStep.entries) for (bits in 0..7) {
            val help = TypingTips.twoLetters(step, bits and 1 != 0, bits and 2 != 0, bits and 4 != 0)
            (help != null) shouldBe (step == ready && bits and 6 == 2)
        }
    }
    "The old order is reversible in both modes without changing the dictionary" {
        for (full in listOf(false, true)) {
            val hint = TypingTips.orderHint(ready, true, full, false)!!
            hint.first.contains("原来") shouldBe true
            hint.second.contains("original") shouldBe true
            for (line in listOf(hint.first, hint.second)) line.contains("14") shouldBe full
        }
    }
    "An unknown word can be saved from the same panel without the lesson" {
        val panel = settings.substringAfter("val orderHint = TypingTips.orderHint(").substringBefore("topic(TypingArea.MIXED)")
        val actions = panel.substringAfter("查中文词的首字母")
        actions.contains("if (!PrivacyControls.enabled)") shouldBe true
        actions.contains("phrases().wordShortcut()") shouldBe true
        actions.contains("examples &&") shouldBe false
        actions.contains("fullToolbar") shouldBe false
    }
    "The two-letter guide is searchable in both languages" {
        val line = settings.lineSequence().single { it.contains("typingLink(TypingArea.STREETS, \"用首字母找词\"") }
        for (term in listOf("每个字打两个字母", "多出一个字", "tiwe", "wche", "two letters", "extra character")) {
            line.contains(term) shouldBe true
        }
    }
    "Prefix buckets use two-letter keys and a bounded number of distinct words" {
        val rows = engine.substringAfter("local pairsByFirst = {").substringBefore("\n}")
        val terms = mutableSetOf<String>()
        val keys = mutableSetOf<String>()
        for (row in rows.lines().filter { it.isNotBlank() }) {
            val first = row.substringAfter("[\"").substringBefore("\"]")
            first.matches(Regex("[bcdfghjklmnpqrstwxyz][aeiouv]")) shouldBe true
            for (entry in row.substringAfter(" = \"").substringBefore("\"").split('|').filter { it.isNotEmpty() }) {
                val last = entry.substringBefore('=')
                val words = entry.substringAfter('=').split(',')
                check(keys.add(first + last) && last.length == 2)
                check(words.size in 1..4 && words.distinct().size == words.size && words.all { it.length == 2 })
                terms.addAll(words)
            }
        }
        keys.size shouldBe 6758
        terms.size shouldBe 21768
    }
})
