// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.assertions.throwables.shouldThrow

class ReplyTopicsTest : StringSpec({
    val empty = emptyList<PersonalPhrases.Entry>()
    val state = ReplyShelf.Options(empty)
    val all = ReplyTopics.catalog
    val picks = all.toSet()
    val first = all.first()
    val last = all.last()
    val wait = all.single { it.letters == "dwyx" }
    fun results(text: String, en: Boolean = false) = ReplyTopics.search(text, en, state)
    "Keep the original quick tab and a hundred distinct entries per language" {
        ReplyTopics.topics.size shouldBe 12
        ReplyTopics.topics.first().rows shouldBe ReplyShelf.all
        all.distinctBy { it.text }.size shouldBe 200
        all.distinctBy { it.letters }.size shouldBe 200
        for (language in listOf(false, true)) {
            all.count { it.english == language } shouldBe 100
            for ((i, topic) in ReplyTopics.topics.withIndex()) {
                val rows = ReplyTopics.show(i, language, "", state, picks, false)
                rows shouldBe topic.rows.filter { it.english == language }
                rows.size shouldBe if (i == 0) 12 else 8
            }
        }
    }
    "Find every exact code and message across either tab" {
        for (item in all) {
            PhraseTools.isCalendar(item.letters) shouldBe false
            PhraseTools.problem(item.text, item.letters, 10, null, empty) shouldBe null
            for (english in listOf(true, false)) {
                results(item.letters.uppercase(), english).first() shouldBe item
                results(item.text, english).first() shouldBe item
            }
        }
    }
    "Topics, short text, English apostrophes and mixed words work" {
        results("  等我  ").contains(wait) shouldBe true
        results("  出行   出口 ").any { "出口" in it.text } shouldBe true
        results("I'M wearing").first().letters shouldBe "jacket"
        results("谷里没这个例句").size shouldBe 0
        results("Google　DRIVE").map { it.letters }.toSet() shouldBe setOf("gdwj", "drive")
        results("    ") shouldBe emptyList()
    }
    "Review crosses both tabs and shows exactly the saved order" {
        val some = linkedSetOf(last, wait, first)
        val view = ReplyTopics.show(0, true, "no match", state, some, true)
        view.map { it.text } shouldBe state.preview(some, true).map { it.text }
        ReplyTopics.reviewFirst(some, view, false) shouldBe true
        ReplyTopics.reviewFirst(some, view, true) shouldBe false
        ReplyTopics.reviewFirst(setOf(first), listOf(last), false) shouldBe true
        ReplyTopics.reviewFirst(setOf(first), listOf(first), false) shouldBe false
        ReplyTopics.reviewFirst(emptySet(), view, false) shouldBe false
    }
    "Unchecking an item during review excludes it from the save" {
        val original = setOf(wait, first, last)
        val chosen = original - first
        val preview = state.preview(chosen, true)
        ReplyShelf.checkedMerge(empty, chosen, true, preview).map { it.text } shouldBe listOf(wait.text, last.text)
        shouldThrow<IllegalArgumentException> {
            ReplyShelf.checkedMerge(empty, chosen, true, state.preview(original, true))
        }
    }
    "Select all tap-only, or opt into letters, and round trip without losing punctuation" {
        val local = state.preview(picks, false)
        val ready = state.preview(picks, true)
        PersonalPhrases.shortcutTable(local) shouldBe PersonalPhrases.shortcutTable(empty)
        for (batch in listOf(local, ready)) {
            batch.size shouldBe 200
            PersonalPhrases.parse(PersonalPhrases.formatted(batch)) shouldBe batch
            batch.map { it.text } shouldBe all.map { it.text }
        }
        ready.map { it.code } shouldBe all.map { it.letters }
    }
    "All two hundred collisions get unique letters and the old entries stay as stored" {
        val past = all.mapIndexed { n, item -> PersonalPhrases.Entry("Other $n", item.letters.uppercase(), 45) }
        val conflict = ReplyShelf.Options(past)
        val shown = conflict.preview(picks, true)
        val merged = ReplyShelf.checkedMerge(past, picks, true, shown)
        merged.take(200) shouldBe past
        merged.map { it.code.lowercase() }.distinct().size shouldBe 400
        for (item in all) {
            val code = conflict.letters(item)
            ReplyTopics.search(code, !item.english, conflict).first() shouldBe item
            PhraseTools.validNewShortcut(code) shouldBe true
        }
        shouldThrow<IllegalArgumentException> { ReplyShelf.checkedMerge(past, picks, true, state.preview(picks, true)) }
    }
    "Never replace an existing sentence or accept an unexpected selection" {
        val saved = listOf(PersonalPhrases.Entry(wait.text, "own", 8))
        val existing = ReplyShelf.Options(saved)
        existing.exists(wait) shouldBe true
        existing.letters(wait) shouldBe ""
        shouldThrow<IllegalArgumentException> { existing.preview(setOf(wait), false) }
        shouldThrow<IllegalArgumentException> { existing.preview(setOf(last.copy(text = "edited")), true) }
        shouldThrow<IllegalArgumentException> { ReplyShelf.checkedMerge(saved, setOf(wait), true, state.preview(setOf(wait), true)) }
    }
    "No search is saved and private, unsafe or in-progress drafts are not copied" {
        ReplyTopics.writeYourOwn("  一起走走  ", emptySet(), false) shouldBe "一起走走"
        ReplyTopics.writeYourOwn("一起走走", setOf(wait), false) shouldBe null
        ReplyTopics.writeYourOwn("一起走走", emptySet(), true) shouldBe null
        for (bad in listOf("word@example.com", "#tag", "https://example.com", "a\nb", "a".repeat(129), "a\u202eb"))
            ReplyTopics.writeYourOwn(bad, emptySet(), false) shouldBe null
    }
    "Never write part of a set over the limit" {
        val full = List(PersonalPhrases.LIMIT - 199) { PersonalPhrases.Entry("item$it", "", 10) }
        shouldThrow<IllegalArgumentException> {
            ReplyShelf.checkedMerge(full, picks, true, state.preview(picks, true))
        }
        val rest = picks - last
        ReplyShelf.checkedMerge(full, rest, true, state.preview(rest, true)).size shouldBe PersonalPhrases.LIMIT
    }
})
