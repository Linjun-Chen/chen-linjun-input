// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified.choice

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class CorpusHeadTest : StringSpec({
    val rime = sequenceOf("src/main/assets/rime", "app/src/main/assets/rime")
        .map(::File).first { it.isDirectory }
    val flags = File(rime, "lua/suishen_corpus_heads.lua").readText()
    val codes = Regex("""([a-z]+)=true""").findAll(flags).map { it.groupValues[1] }.toList()
    val rule = File(rime, "lua/suishen_corpus_initials.lua").readText()
    "all priority codes map to a single existing complete phrase with repeated support" {
        val words = File(rime, "suishen_corpus_initials.txt").readLines()
            .filterNot { it.startsWith("#") }.map { it.split('\t') }.groupBy { it[1] }
        codes.isNotEmpty() shouldBe true
        codes.distinct().size shouldBe codes.size
        for (code in codes) {
            code.matches(Regex("[bcdfghjklmnpqrstvwxyz]{5,8}")) shouldBe true
            Regex("[zcs]h").containsMatchIn(code) shouldBe false
            val entry = words.getValue(code).single()
            entry[0].length shouldBe code.length
            (entry[2].toInt() >= 3) shouldBe true
        }
    }
    "registered and longer public abbreviations never compete with the new defaults" {
        val registered = File(rime, "lua/suishen_public_initials_index.lua").readText()
        val longer = File(rime, "lua/suishen_longer_prefixes.lua").readText()
        for (code in codes) {
            registered.contains("|$code=") shouldBe false
            longer.contains("|$code|") shouldBe false
        }
    }
    "only a preexisting seventh suggestion can advance past a generated sentence" {
        for (gate in listOf("replace_seventh and head_slot", "page[1].type ~= \"sentence\"",
            "source.type ~= item.type", "source.text ~= item.text",
            "utf8.codepoint(page[1].text) == utf8.codepoint(addition.text)",
            "_suishen_private", "_suishen_disable_sentence_alternatives", "traditionalization",
            "ascii_mode", "ctx.caret_pos ~= #code", "env.page_size == 7")) {
            rule.contains(gate) shouldBe true
        }
    }
})
