// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class CommaAndShelfTest : StringSpec({
    val assets = sequenceOf("src/main/assets", "app/src/main/assets").map { File(it) }
        .first { it.resolve("english_comma.tsv").isFile }
    val empty = EnglishPhraseHints.Menu(emptyList())
    val model = EnglishCommaWords { assets.resolve("english_comma.tsv").bufferedReader() }
    fun words(s: String) = model.fill(s, "", true, false, empty).words
    "common comma cues need an explicit space and preserve capitalization" {
        words("Yes, ") shouldBe listOf("I", "I'm", "that's")
        words("Sorry, ") shouldBe listOf("I", "but", "I'm")
        words("Hi, ") shouldBe listOf("my", "I'm", "how")
        words("If you want, ") shouldBe listOf("you", "I", "but")
        words("In fact, ") shouldBe listOf("I", "he", "the")
        words("Dinner? Yes, ") shouldBe words("Yes, ")
        model.fill("long text. Yes, ", "", false, false, empty).words shouldBe words("Yes, ")
    }
    "partial, numeric, code, unsafe and mid-sentence edits do not even read the extra table" {
        val unused = EnglishCommaWords { error("unexpected lookup") }
        for (s in listOf("", ", ", "Yes", "Yes,", "Yes,  ", "A, ", "USA, ", "YES, ", "No,  Yes, ", "Hi\nYes, ",
            "中文Yes, ", "OK\tYes, ", "you@home.net Yes, ", "foo.Yes, ", "https://x.y Yes, ", "abc_YES, ",
            "x+y Yes, ", "1, ", "name1, ", "20 Yes, ", "foo-Yes, ", "x/Yes, ", "Yes. ", "Yes, I",
            ", Yes, ", "A".repeat(96) + " Yes, ")) unused.fill(s, "", true, false, empty) shouldBe empty
        unused.fill("Yes, ", "", false, false, empty) shouldBe empty
        for (s in listOf("x", " ", ".", "…")) unused.fill("Yes, ", s, true, false, empty) shouldBe empty
    }
    "existing candidates, model results and More always take precedence" {
        val unused = EnglishCommaWords { error("unexpected lookup") }
        for (m in listOf(EnglishPhraseHints.Menu(listOf("it")), EnglishPhraseHints.Menu(emptyList(), listOf("it")),
            EnglishPhraseHints.Menu(emptyList(), emptyList(), true))) {
            (unused.fill("Yes, ", "", true, false, m) === m) shouldBe true
        }
        unused.fill("Yes, ", "", true, true, empty) shouldBe empty
    }
    "one IO error leaves the strip alone" {
        var opens = 0
        val bad = EnglishCommaWords { opens++; throw java.io.IOException() }
        repeat(5) { bad.fill("Yes, ", "", true, false, empty) shouldBe empty }
        opens shouldBe 1
    }
    "every key has unique short suggestions" {
        val rows = assets.resolve("english_comma.tsv").readLines().map { it.split('\t') }
        rows.size shouldBe 1058
        rows.map { it.first() }.distinct().size shouldBe 1058
        rows.sumOf { it.size - 1 } shouldBe 3049
        for (r in rows) {
            check(r[0].startsWith(",") && r.size in 2..4)
            check(r.drop(1).distinct().size == r.size - 1)
            check(r.drop(1).all { Regex("[a-zI]+(?:'[a-z]+)?").matches(it) })
        }
    }
    "comma option has reset, master switch, opt-out and bilingual guide" {
        val root = assets.parentFile.resolve("java/com/osfans/trime/unified")
        val options = root.resolve("InputOptions.kt").readText()
        options.contains("remove(\"english_comma\")") shouldBe true
        options.contains("getBoolean(\"english_comma\", true)") shouldBe true
        val panel = root.resolve("UnifiedSettingsActivity.kt").readText()
        panel.contains("toggle(choices, t(\"逗号后也提示\", \"Suggest after a comma\")") shouldBe true
        val code = root.resolve("EnglishContinuation.kt").readText()
        code.contains("InputOptions.englishComma(context)") shouldBe true
        code.contains("current == suggestion.surrounding") shouldBe true
    }
    val a = PhraseShelf.Tab.ALL
    val c = PhraseShelf.Tab.SHORTCUT
    val t = PhraseShelf.Tab.TAP
    fun entry(text: String, key: String = "") = PersonalPhrases.Entry(text, key, 10)
    val entries = listOf(entry("On my way", "omw"), entry("收到", "sd"), entry("谢谢"), entry("On my way", "zz"), entry("收到"))
    val shelf = PhraseShelf(entries)
    "simple keeps a single recent list and never shows letters" {
        shelf.tabs(false) shouldBe listOf(a)
        shelf.items(a).map { it.label(false) } shouldBe PhraseTools.recent(entries).map { it.text }
    }
    "full groups duplicates and sorts on the latest non-empty shortcut" {
        shelf.tabs(true) shouldBe listOf(a, c, t)
        shelf.items(c).map { it.label(true) } shouldBe listOf("收到\nsd", "On my way\nzz  ·  omw")
        shelf.items(t).map { it.text } shouldBe listOf("谢谢")
        shelf.items(a).map { it.text } shouldBe listOf("收到", "On my way", "谢谢")
    }
    "every list stays disjoint and complete at the storage limit" {
        val replies = List(2000) { entry("Reply $it", if (it % 3 == 0) "" else "abc$it") }
        val all = PhraseShelf(replies)
        (all.items(c) + all.items(t)).toSet() shouldBe all.items(a).toSet()
        all.items(c).size + all.items(t).size shouldBe replies.size
        all.items(a).map { it.text } shouldBe replies.reversed().map { it.text }
    }
    "single option panels do not waste a row on navigation" {
        for (s in listOf(emptyList(), listOf(entry("Hi")), listOf(entry("OK", "ok")),
            listOf(entry("Good"), entry("Yes")))) PhraseShelf(s).tabs(true) shouldBe listOf(a)
        PhraseShelf(listOf(entry("good", "g"), entry("am", "a"))).tabs(true) shouldBe listOf(a, c)
    }
    "show at most two examples, keep the full phrase, never commit the label" {
        val text = "长".repeat(128)
        val group = PhraseShelf(List(7) { entry(text, "c$it") }).items(a).single()
        group.label(true) shouldBe "$text\nc6  ·  c5  +5"
        group.text shouldBe text
        val code = assets.parentFile.resolve("java/com/osfans/trime/unified/KeyboardToolsWindow.kt").readText()
            .substringAfter("private fun showPhrases").substringBefore("private fun showGifs")
        code.contains("service.commitText(entry.text)") shouldBe true
        code.contains("stamp == revision") shouldBe true
        code.contains("start + 8") shouldBe false
        code.contains("list.adapter = replies") shouldBe true
    }
})
