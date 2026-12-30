// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class SingleMixedChoiceTest : StringSpec({
    val rime = sequenceOf("src/main/assets/rime", "app/src/main/assets/rime").map(::File).first { it.isDirectory }
    val code = rime.resolve("lua/suishen_single_mixed.lua").readText()
    val marker = "- lua_filter@*suishen_single_mixed"

    "One mixed pass before correction and lookup in full Pinyin" {
        val full = rime.resolve("rime_ice.custom.yaml").readLines().map { it.trim() }
        full.count { it == marker } shouldBe 1
        full.filter { it.startsWith("- lua_filter@") }.takeLast(4) shouldBe listOf(
            marker, "- lua_filter@*suishen_pinyin_repair", "- lua_filter@*suishen_lookup",
            "- lua_filter@*suishen_equal_readings",
        )
    }
    "Xiaohe already handles duplicates" { rime.resolve("double_pinyin_flypy.custom.yaml").readText().contains(marker) shouldBe false }
    "English is unchanged" { rime.resolve("melt_eng.custom.yaml").readText().contains(marker) shouldBe false }
    "Disabled full shortcuts skip the final pass" { code.contains("not ctx:get_option(\"_suishen_full_shortcuts\")") shouldBe true }
    "No alternate modes or private fields" {
        listOf("ascii_mode", "traditionalization", "_suishen_private").all { code.contains(it) } shouldBe true
    }
    "An exact saved reply can also be only Chinese or English" {
        code.contains("item.type == \"user_table\" or (length >= 3 and mixed(item.text))") shouldBe true
        code.contains("item.start == 0 and item._end == length") shouldBe true
    }
    "One and two letter personal shortcuts are eligible" {
        code.contains("if #raw < 1 or #raw > 64") shouldBe true
    }
    "Keep original candidate identity and avoid another table query" {
        code.contains("yield(item)") shouldBe true
        listOf("Candidate(", "get_user_data", "get_commit_text").none { code.contains(it) } shouldBe true
    }
    "Partial candidates stay distinct" {
        code.contains("item.start ~= 0 or item._end ~= length or item.text ~= first") shouldBe true
    }
    "Only compare at end of current input" { code.contains("ctx.caret_pos ~= #raw") shouldBe true }
    "Do not load, write or select a personal entry" {
        listOf("TableTranslator", "commit_text", "io.open", "select_candidate").none { code.contains(it) } shouldBe true
    }
})
