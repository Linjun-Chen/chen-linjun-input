// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class FinishedWordGuideTest : StringSpec({
    val assets = sequenceOf("src/main/assets", "app/src/main/assets").map { File(it) }
        .first { it.resolve("english_finished.tsv").isFile }
    val empty = EnglishPhraseHints.Menu(emptyList())
    val extra = EnglishFinishedWords { assets.resolve("english_finished.tsv").bufferedReader() }

    "one or two spaces and a complete word are required" {
        for (s in listOf("latte ", "Latte  ", "a latte ", "I like latte ")) {
            extra.fill(s, "", true, false, empty).words shouldBe listOf("with", "and")
        }
        extra.fill("cheddar ", "", true, false, empty).words shouldBe listOf("cheese")
        extra.fill("order cheddar ", "", false, false, empty).words shouldBe listOf("cheese")
        extra.fill("cheddar ", "", false, false, empty) shouldBe empty
        extra.fill("latt ", "", true, false, empty) shouldBe empty
    }
    "partial words, code, addresses and pasted lines never open the table" {
        val unused = EnglishFinishedWords { error("not allowed") }
        for (s in listOf("", " ", "     ", "latte", "lat ", "latte   ", "LATTE ", "eLatte ", "abc_latte ",
            "2latte ", "user@latte ", "foo.latte ", "a-latte ", "/latte ", "'latte ", "中文latte ",
            "first\nlatte ", "latte\t", "test@abc latte ", "a".repeat(96) + " latte ")) {
            unused.fill(s, "", true, false, empty) shouldBe empty
        }
        for (r in listOf("a", "?", " ", "/", ".")) unused.fill("latte ", r, true, false, empty) shouldBe empty
    }
    "existing choices, More and longer sentence model keep priority" {
        val unused = EnglishFinishedWords { error("not allowed") }
        for (m in listOf(EnglishPhraseHints.Menu(listOf("my")), EnglishPhraseHints.Menu(emptyList(), listOf("one")),
            EnglishPhraseHints.Menu(emptyList(), emptyList(), true))) {
            (unused.fill("latte ", "", true, false, m) === m) shouldBe true
        }
        unused.fill("latte ", "", true, true, empty) shouldBe empty
    }
    "missing offline extra table does not break typing" {
        var opens = 0
        val missing = EnglishFinishedWords { opens++; throw java.io.FileNotFoundException() }
        repeat(5) { missing.fill("latte ", "", true, false, empty) shouldBe empty }
        opens shouldBe 1
    }
    "all new rows have valid lowercase words and leave the original single word keys alone" {
        val stock = assets.resolve("english_continuation.tsv").useLines { lines ->
            lines.map { it.substringBefore('\t') }.filter { ' ' !in it }.toHashSet()
        }
        val seen = hashSetOf<String>()
        val word = Regex("[a-z]{4,20}")
        val item = Regex("[a-z]{1,16}")
        assets.resolve("english_finished.tsv").forEachLine { row ->
            val key = row.substringBefore('\t')
            val entries = row.split('\t').drop(1)
            check(word.matches(key) && key !in stock && seen.add(key))
            check(entries.size in 1..3 && entries.distinct() == entries && entries.all { item.matches(it) && it in stock })
            check(extra.fill("$key ", "", true, false, empty).words == entries)
        }
        seen.size shouldBe 6707
    }
    "exercise follows the live switches and is absent when suggestions are off" {
        for (phrases in listOf(false, true)) for (repeat in listOf(false, true)) for (model in listOf(false, true)) {
            EnglishPractice.prompt(false, phrases, repeat, model) shouldBe null
            val sample = EnglishPractice.prompt(true, phrases, repeat, model)!!
            sample shouldBe (if (repeat && !model) "I like green tea. Do you have green" else if (phrases) "Google" else "thank")
            for (english in listOf(false, true)) {
                EnglishPractice.hint(true, phrases, repeat, model, english).contains(sample) shouldBe true
                EnglishPractice.hint(false, phrases, repeat, model, english).contains(sample) shouldBe false
            }
        }
    }
    "the examples lead to actual choices in the bundled tables" {
        val next = EnglishNextWords(assets.resolve("english_continuation.tsv").bufferedReader())
        val phrases = EnglishPhraseHints(assets.resolve("english_phrases.tsv").bufferedReader())
        for (pair in listOf(false, true)) for (repeat in listOf(false, true)) for (model in listOf(false, true)) {
            val before = EnglishPractice.prompt(true, pair, repeat, model)!!
            val result = next.lookup(before, "", true)
            (model && result.canSupplement) shouldBe false
            val menu = if (pair) phrases.menu(before, "", true, result.words) else EnglishPhraseHints.Menu(result.words)
            val end = if (repeat) next.forThisMessage(before, "", true, menu) else menu
            val target = if (repeat && !model) "tea" else if (pair) "Drive" else "you"
            (target in end.words + end.extra) shouldBe true
        }
    }
    "toolbar layouts stage changes and undo exactly without losing the old order" {
        val orders = mutableListOf<List<String>>()
        fun enumerate(prefix: List<String>) {
            orders.add(prefix)
            for (id in ToolbarChoices.options.drop(1) - prefix.toSet()) enumerate(prefix + id)
        }
        enumerate(emptyList())
        orders.size shouldBe 65
        for (original in orders) for (reply in listOf(false, true)) {
            val draft = ToolbarDraft(original)
            draft.useLayout(reply)
            val order = draft.order
            order shouldBe (if (reply) listOf(ToolbarChoices.PHRASES, ToolbarChoices.CLIP, ToolbarChoices.EMOJI)
                else listOf(ToolbarChoices.EDIT, ToolbarChoices.CLIP))
            draft.useLayout(reply)
            ToolbarChoices.restore(ToolbarChoices.encode(order), null) shouldBe order
            draft.preview(original, true).contains("unsaved") shouldBe (order != original)
            draft.preview(original, false).contains("未保存") shouldBe (order != original)
            draft.undo()
            draft.order shouldBe original
            draft.canUndo() shouldBe false
        }
    }
    "both layouts fit narrow windows without hiding earlier selected buttons behind later ones" {
        val draft = ToolbarDraft(emptyList())
        for (reply in listOf(false, true)) for (english in listOf(true, false)) {
            draft.useLayout(reply)
            for (dp in 0..600) {
                val visible = ToolbarChoices.visible(draft.order, dp, english)
                check(visible == draft.order.take(visible.size))
                check(visible.sumOf { ToolbarChoices.width(it, english) } <= dp)
            }
        }
    }
    "the simple middle choice is separate from either full layout" {
        for (pin in ToolbarChoices.options) {
            val middle = ToolbarChoices.tools(false, pin)
            for (reply in listOf(false, true)) {
                val draft = ToolbarDraft(ToolbarChoices.tools(true, pin))
                draft.useLayout(reply)
                ToolbarChoices.tools(false, pin) shouldBe middle
                (ToolbarChoices.key(true) == ToolbarChoices.key(false)) shouldBe false
            }
        }
    }
})
