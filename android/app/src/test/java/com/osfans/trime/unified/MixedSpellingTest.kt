// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class MixedSpellingTest : StringSpec({
    val root = sequenceOf("src/main/assets/rime", "app/src/main/assets/rime")
        .map(::File).first { it.isDirectory }
    fun asset(name: String) = File(root, name).readText()
    val filter = asset("lua/suishen_spelling.lua")
    val parse = asset("lua/suishen_constrained.lua")

    "all allowed characters come from matching existing pronunciations" {
        val source = File(root, "cn_dicts/8105.dict.yaml").readLines()
            .map { it.split('\t') }.filter { it.size >= 2 && it[0].matches(Regex("[一-鿿]")) }
            .filter { it[1].matches(Regex("[bcdfghjklmnpqrstvwxyz][a-z]{1,5}")) && it[1].contains(Regex("[aeiou]")) }
            .groupBy({ it[1] }, { it[0] }).mapValues { (_, s) -> s.distinct().sorted().joinToString("") }
        val index = Regex("""\["([a-z]+)"\]="([一-鿿]+)",""")
            .findAll(asset("lua/suishen_readings.lua")).associate { it.groupValues[1] to it.groupValues[2] }
        index.size shouldBe 398
        index shouldBe source
    }

    "optional sentence has no learning, commit or editor side effects" {
        listOf("commit_text(", "push_input(", "update_userdict(", "set_option(", "os.execute(", "io.open(")
            .forEach { (it in (filter + parse)) shouldBe false }
        ("yield(first)" in filter) shouldBe true
        ("Candidate(\"suishen_spelling\", 0, #raw" in filter) shouldBe true
        ("extra.preedit = first.preedit" in filter) shouldBe true
    }

    "mixed mode checks the full schema, protected modes and ambiguous readings" {
        listOf("schema.schema_id ~= \"rime_ice\"", "_suishen_private", "_suishen_disable_sentence_alternatives",
            "traditionalization", "ascii_mode", "ctx.caret_pos ~= #raw", "base.type ~= item.type")
            .forEach { (it in filter) shouldBe true }
        ("not conflict" in parse) shouldBe true
        ("spelling.run(input, env)" in asset("lua/suishen_frame_initials.lua")) shouldBe true
        ("suishen_spelling" in asset("double_pinyin_flypy.custom.yaml")) shouldBe false
    }
})
