// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class NearbyWordsTest : StringSpec({
    val assets = sequenceOf("src/main/assets", "app/src/main/assets").map(::File).first { it.isDirectory }
    val rime = assets.resolve("rime")
    val code = rime.resolve("lua/suishen_bilingual_keys.lua").readText()
    val rows = PackedMixedFixture.legacy("rime_ice", common = true)
    val words = rows.toMap()
    val starter = mapOf('助' to 'z', '手' to 's', '接' to 'j', '口' to 'k', '仓' to 'c', '库' to 'k')
    val mixed = MixedShortcut(emptySet())

    "Keep the complete reviewed vocabulary" { rows.size shouldBe 831 }
    "Only one word per key" { words.size shouldBe rows.size }
    "Skip ambiguous short acronyms" { words.keys.all { it.length in 4..16 } shouldBe true }
    "Preserve common English" { words.keys.intersect(setOf("wind", "webb", "hip", "sdk")).isEmpty() shouldBe true }
    "Editor and keyboard use the same spelling for every public word" {
        rows.forEach { (key, word) -> BilingualWords.reading(word, "") shouldBe key }
    }
    "Only Latin and Han terms" {
        words.values.all { it.any { c -> c in '一'..'鿿' } && it.contains(Regex("[A-Za-z]{2,}")) } shouldBe true
    }
    "Preserve variable case in suggestions" { words["githubck"] shouldBe "GitHub仓库" }
    "The first lesson works without a personal entry" { words["usbjk"] shouldBe "USB接口" }
    "The example in settings matches the keyboard" { words["aizs"] shouldBe "AI助手" }
    "Editor and lesson agree" {
        listOf("usbjk", "aizs", "githubck").forEach {
            mixed.keepEnglish(words.getValue(it), "", starter, true, false) shouldBe it
        }
    }
    "Look up complete input only" { code.contains("ctx.caret_pos ~= #raw") shouldBe true }
    "Respect the three existing controls" {
        listOf("_suishen_disable_mixed_exact", "_suishen_disable_lexicon", "_suishen_disable_latin_rank")
            .all { code.contains(it) } shouldBe true
    }
    "Do not commit text automatically" { code.contains("commit_text") shouldBe false }
    "Private fields are excluded" { code.contains("_suishen_private") shouldBe true }
    "Enable both Chinese layouts once" {
        for (schema in listOf("rime_ice","double_pinyin_flypy")) {
            rime.resolve("$schema.custom.yaml").readLines().count {
                it.trim() == "- lua_filter@*suishen_bilingual_keys"
            } shouldBe 1
        }
    }
    "Do not install in English layout" {
        rime.resolve("melt_eng.custom.yaml").readText().contains("suishen_bilingual_keys") shouldBe false
    }
})
