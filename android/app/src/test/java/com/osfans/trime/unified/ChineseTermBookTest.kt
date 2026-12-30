// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class ChineseTermBookTest : StringSpec({
    val main = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
    val lines = main.resolve("assets/rime/lua/suishen_whole_keys.lua").readLines()
    val book = ChineseTermBook.read(lines.asSequence())
    val mixed = MixedWordBook.read(main.resolve("assets/rime/suishen_mixed_examples.tsv").readLines().asSequence())
    "Read exact Chinese words and explain the letters in order" {
        val row = book.search("快递柜").first()
        row.keys shouldBe "kdg"
        row.hanOnly shouldBe true
        row.steps() shouldBe "快 k   递 d   柜 g"
        book.search(" ＫＤＧ ") shouldBe listOf(row)
    }
    "Preserve the entire word when a fragment is entered" {
        book.search("快递").any { it.text == "快递柜" } shouldBe true
        book.search("函数").any { it.text == "损失函数" } shouldBe true
        book.search("损失 函数").first().keys shouldBe "sshs"
    }
    "Show all the different terms with exactly the same letters" {
        val terms = book.search("shdz")
        terms.all { it.keys == "shdz" && it.hanOnly } shouldBe true
        terms.any { it.text == "收货地址" } shouldBe true
        terms.any { it.text == "送货地址" } shouldBe true
        val results = mixed.search("shdz").withTerms(terms, "shdz")
        (0 until results.pages).flatMap { results.page(it) }.containsAll(terms) shouldBe true
    }
    "Do not use incomplete codes or punctuation as keys" {
        for (q in listOf("", "快", "aa", "快递*", "快递k", "»", "=~", "k|dg", "k\n|", "''", "a".repeat(129))) {
            book.search(q).isEmpty() shouldBe true
        }
    }
    "Leave mixed spelling first when it is explicitly requested" {
        val hits = mixed.search("usbjk").withTerms(book.search("usbjk"), "usbjk")
        hits.page(0).first().text shouldBe "USB接口"
        hits.page(0).first().hanOnly shouldBe false
        hits.page(0).first().steps() shouldBe ""
    }
    "Keep exact Chinese terms ahead of longer examples" {
        val hits = mixed.search("快递柜").withTerms(book.search("快递柜"), "快递柜")
        hits.page(0).first().text shouldBe "快递柜"
        hits.page(-1).isEmpty() shouldBe true
        hits.page(hits.pages).isEmpty() shouldBe true
    }
    "Use the built-in code as a draft and leave saved shortcuts alone" {
        val taken = setOf("WKDG", "wkdga")
        PhraseTools.available("w" + book.search("快递柜").first().keys, taken) shouldBe "wkdgb"
        taken shouldBe setOf("WKDG", "wkdga")
        PhraseTools.missingWord("快递柜", true) shouldBe null
    }
    "Help is searchable without the term for abbreviated pinyin" {
        for (q in listOf("查首字母", "查中文词", "查拼音", "中文词典", "Chinese initials", "word initials")) {
            ProblemGuide.resolve(q) shouldBe GuideTask.LOOKUP
        }
    }
    "Do not execute or accept other text as a table" {
        runCatching { ChineseTermBook.read(sequenceOf("return {}", "print('test')")) }.isFailure shouldBe true
        runCatching { ChineseTermBook.read(sequenceOf(lines[3], lines[3])) }.isFailure shouldBe true
    }
    "Every published group uses the same ordering as the keyboard" {
        var count = 0
        for (line in lines.filter { it.startsWith("[") }) {
            val head = line.substring(2,4)
            for (pair in line.substringAfter('|').substringBeforeLast('|').split('|')) {
                val key = head + pair.substringBefore('=')
                val names = pair.substringAfter('=').split('~')
                book.search(key).map { it.text } shouldBe names
                count += names.size
            }
        }
        count shouldBe 158053
    }
    "A user can turn this off and return to the default" {
        val root = main.resolve("java/com/osfans/trime")
        val prefs = root.resolve("unified/InputOptions.kt").readText()
        prefs.contains("getBoolean(\"whole_terms\", true)") shouldBe true
        prefs.contains("remove(\"whole_terms\")") shouldBe true
        root.resolve("ime/core/TrimeInputMethodService.kt").readText()
            .contains("setRuntimeOption(\"_suishen_hide_whole_terms\", !wholeTerms)") shouldBe true
    }
    "Changing or closing the search invalidates previous choices" {
        val ui = main.resolve("java/com/osfans/trime/unified/UnifiedSettingsActivity.kt").readText()
        ui.contains("load.cancel(); search?.cancel()") shouldBe true
        ui.contains("if (query == field.text.toString()) display(result, 0)") shouldBe true
        ui.contains("wordShortcut(word.text, fromBook = word.keys)") shouldBe true
    }
    "Ask the Chinese filter before skipping a segment" {
        val source = main.resolve("assets/rime/lua/suishen_abbreviation.lua").readText()
        val entry = source.substringAfter("function M.tags_match").substringBefore("\nend")
        entry.contains("whole.match(seg,env) ~= nil") shouldBe true
        source.contains("return whole.func(input, env, matches)") shouldBe true
    }
})
