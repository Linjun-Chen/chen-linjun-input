// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class EnglishNameGuardTest : StringSpec({
    val rime = sequenceOf("src/main/assets/rime", "app/src/main/assets/rime")
        .map(::File).first { it.isDirectory }
    val body = rime.resolve("lua/suishen_typo.lua").readText()
        .substringAfter("function M.priority(").substringBefore("local function plain_prefix")
    "consult the exact bundled index only when considering automatic promotion" {
        val steps = listOf(
            "schema_id == \"melt_eng\"", "ctx.caret_pos == #raw", "_suishen_private",
            "_suishen_disable_english_correction", "_suishen_disable_lexicon",
            "_suishen_keep_english_literal", "if not eligible then return end",
            "#page == 2 and precise(", "unprotected_word(raw)", "if promote then",
            "require(\"suishen_word_index\")(raw)", "exact ~= raw and exact:lower() == raw",
            "promote = false", "yield(page[2])", "yield(page[1])",
        ).map { body.indexOf(it) }
        steps.all { it >= 0 } shouldBe true
        steps.zipWithNext().all { (a, b) -> b > a } shouldBe true
    }
    "keep the old page on an ambiguous correction without remembering keystrokes" {
        val rest = body.substringAfter("promote = false")
        rest.contains("else\n        for _,item in ipairs(page) do yield(item) end") shouldBe true
        listOf("commit_text(", "ctx.input =", "Candidate(", "update_entry(", "io.", "os.", "set_option(")
            .forEach { body.contains(it) shouldBe false }
        rime.resolve("lua/suishen_word_index.lua").isFile shouldBe true
    }
})
