// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class SubjectInitialsTest : StringSpec({
    val main = sequenceOf("src/main", "app/src/main").map(::File).first { it.resolve("assets/rime").isDirectory }
    val rime = main.resolve("assets/rime")
    val java = main.resolve("java/com/osfans/trime")
    val rules = rime.resolve("lua/suishen_mixed_exact.lua").readText()
    val entries = rime.resolve("suishen_subject_initials.txt").readLines()
        .filter { it.isNotEmpty() && !it.startsWith('#') }.map { it.split('\t') }
    val words = entries.associate { it[1] to it[0] }

    "keep a single validated subject per complete spelling" {
        entries.size shouldBe 34898
        words.size shouldBe entries.size
        entries.all { it.size == 3 && it[2] == "1" && it.first().all { c -> c in '一'..'鿿' } } shouldBe true
        val code = Regex("[bcdfghjklmnpqrstwxyz]{4,9}")
        val pure = words.filter { (k, word) -> code.matches(k) && k.length == word.length }
        pure.size shouldBe 19877
        pure.all { (k, v) -> k.length == v.length } shouldBe true
        (words.size - pure.size) shouldBe 15021
        words["bddlv"] shouldBe "波德定律"
        val reserved = rime.listFiles().orEmpty().filter {
            it.name.endsWith("initials.txt") && it.name != "suishen_subject_initials.txt"
        }.flatMap { file ->
            file.readLines().filter { !it.startsWith('#') && '\t' in it }.map { it.split('\t')[1] }
        }.toMutableSet()
        val publicIndex = rime.resolve("lua/suishen_public_initials_index.lua").readText()
        reserved.addAll(Regex("[|]([a-z]{4,8})=").findAll(publicIndex).map { it.groupValues[1] }.toList())
        words.keys.intersect(reserved).isEmpty() shouldBe true
        words["mdjz"] shouldBe null
        words["mdengjz"] shouldBe "幂等矩阵"
        words["mdujz"] shouldBe "密度矩阵"
        words["bbsz"] shouldBe "闭包算子"
    }

    "the index matches the native dictionary in full" {
        val actual = rime.resolve("lua/suishen_subject_initials_index.lua").readLines().filter { it.startsWith("    [") }
        val expected = words.entries.groupBy { it.key.take(2) }.map { (prefix, rows) ->
            val payload = rows.joinToString("|") { it.key.drop(2) + "=" + it.value }
            "    [\"$prefix\"] = \"|$payload|\","
        }
        actual shouldBe expected
        val full = rime.resolve("rime_ice.custom.yaml").readText()
        full.contains("user_dict: suishen_subject_initials\n    db_class: stabledb\n    enable_completion: false") shouldBe true
        rime.resolve("double_pinyin_flypy.custom.yaml").readText().contains("suishen_subject_initials") shouldBe false
    }

    "skip learned, literal, private and restricted editors and allow reset" {
        val settings = java.resolve("unified/UnifiedSettingsActivity.kt").readText()
        val options = java.resolve("unified/InputOptions.kt").readText()
        val service = java.resolve("ime/core/TrimeInputMethodService.kt").readText()
        options.contains("getBoolean(\"subject_initials\", true)") shouldBe true
        options.contains("remove(\"subject_initials\")") shouldBe true
        settings.contains("setSubjectInitials(this, it)") shouldBe true
        settings.contains("理科术语简拼") shouldBe true
        settings.contains("Science abbreviations") shouldBe true
        service.contains("val subjectInitials = englishSuggestions &&") shouldBe true
        service.contains("setRuntimeOption(\"_suishen_disable_subject_initials\", !subjectInitials)") shouldBe true
        listOf("env.full", "_suishen_private", "ascii_mode", "traditionalization", "_suishen_disable_subject_initials",
            "stabledb", "item.text == text", "movable(item)", "seg.start ~= 0", "ctx.caret_pos ~= #raw").all { it in rules } shouldBe true
        rules.contains("commit_text(") shouldBe false
    }
})
