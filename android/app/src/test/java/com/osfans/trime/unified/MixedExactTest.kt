// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class MixedExactTest : StringSpec({
    val main = sequenceOf("src/main", "app/src/main")
        .map(::File).first { it.resolve("assets/rime").isDirectory }
    val rime = main.resolve("assets/rime")
    val sources = main.resolve("java/com/osfans/trime")
    val index = rime.resolve("lua/suishen_mixed_exact_index.lua").readText()
    val rules = rime.resolve("lua/suishen_mixed_exact.lua").readText()
    val tables = mapOf(
        "rime_ice" to listOf("n" to "en_dicts/cn_en", "e" to "suishen_expansion_mixed_full", "s" to "suishen_mixed"),
        "double_pinyin_flypy" to listOf("n" to "en_dicts/cn_en_flypy", "e" to "suishen_expansion_mixed_flypy"),
    )
    for ((schema, files) in tables) {
        "index only short unambiguous full mixed spellings in $schema" {
            val raw = sortedMapOf<String, MutableMap<String, String>>()
            val code = Regex("[a-z]{3,48}")
            val english = Regex("[a-zA-Z]")
            for ((tag, file) in files) {
                rime.resolve("$file.txt").useLines { lines ->
                    for (line in lines) {
                        val fields = line.removePrefix("\uFEFF").split('\t')
                        if (fields.size < 2 || fields.first().startsWith('#')) continue
                        val (word, key) = fields
                        if (code.matches(key) && word.any { it in '一'..'鿿' } && english.containsMatchIn(word)) {
                            raw.getOrPut(key) { mutableMapOf() }.putIfAbsent(word, tag)
                        }
                    }
                }
            }
            val rows = raw.filterValues { it.size == 1 }.map { (key, words) ->
                val (text, source) = words.entries.single()
                "        [\"$key\"] = \"$source$text\","
            }
            val lines = index.substringAfter("    $schema = {\n").substringBefore("\n    },").lines()
            lines.size shouldBe if (schema == "rime_ice") 1248 else 1249
            lines shouldBe rows
            lines.any { it.contains("[\"aq\"]") || it.contains("[\"okma\"]") } shouldBe false
            val yaml = rime.resolve("$schema.custom.yaml").readLines()
            val filters = yaml.filter { "lua_filter@*" in it }.map { it.trim() }
            filters.count { it == "- lua_filter@*suishen_chat_initials" } shouldBe (if (schema == "rime_ice") 1 else 0)
            if (schema == "rime_ice") {
                filters.takeLast(7) shouldBe listOf("- lua_filter@*suishen_mixed_exact", "- lua_filter@*suishen_abbreviation", "- lua_filter@*suishen_chat_initials", "- lua_filter@*suishen_single_mixed",
                    "- lua_filter@*suishen_pinyin_repair", "- lua_filter@*suishen_lookup", "- lua_filter@*suishen_equal_readings")
            } else {
                // An extra Lua iterator here can cause duplicate glyphs in the first six.
                filters.count { it.endsWith("*suishen_mixed_exact") } shouldBe 0
                filters.count { it.endsWith("*suishen_catalog_assist") } shouldBe 1
            }
        }
    }

    "reuse the Xiaohe pass and release every translator" {
        val source = rime.resolve("lua/suishen_catalog_assist.lua").readText()
        source.contains("env.exact.init(env.mixed)") shouldBe true
        source.contains("env.exact.fini(env.mixed)") shouldBe true
        source.substringAfter("if not segment then").contains("return env.exact.func(input, env.mixed)") shouldBe true
        source.contains("env.exact.tags_match") shouldBe true
    }

    "honor editor restrictions and a resettable option" {
        val options = sources.resolve("unified/InputOptions.kt").readText()
        val ui = sources.resolve("unified/UnifiedSettingsActivity.kt").readText()
        val ime = sources.resolve("ime/core/TrimeInputMethodService.kt").readText()
        options.contains("getBoolean(\"mixed_exact\", true)") shouldBe true
        options.contains("remove(\"mixed_exact\")") shouldBe true
        ui.contains("InputOptions.setMixedExact(this, it)") shouldBe true
        ui.contains("小写输入中英混合词") shouldBe true
        ui.contains("Mixed terms in lowercase") shouldBe true
        ime.contains("val mixedExact = englishSuggestions &&") shouldBe true
        ime.contains("setRuntimeOption(\"_suishen_disable_mixed_exact\", !mixedExact)") shouldBe true
        for (guard in listOf("_suishen_private", "_suishen_disable_mixed_exact", "traditionalization", "ascii_mode", "stabledb")) {
            rules.contains("\"$guard\"") shouldBe true
        }
    }
})
