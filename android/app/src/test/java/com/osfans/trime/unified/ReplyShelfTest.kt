// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.assertions.throwables.shouldThrow
import java.io.File

class ReplyShelfTest : StringSpec({
    val all = ReplyShelf.all
    val books = all.toSet()
    val none = emptyList<PersonalPhrases.Entry>()
    val empty = ReplyShelf.Options(none)
    val row = all.first()
    val first = setOf(row)
    val stored = PersonalPhrases.Entry(row.text, "mine", 89)
    val used = PersonalPhrases.Entry("Existing", row.letters.uppercase(), 25)
    "There are twelve choices per language and all are valid" {
        for (english in listOf(true, false)) all.count { it.english == english } shouldBe 12
        all.distinctBy { it.letters }.size shouldBe 24
        all.distinctBy { it.text }.size shouldBe 24
        for (item in all) {
            PhraseTools.problem(item.text, item.letters, 10, null, none) shouldBe null
            PhraseTools.isCalendar(item.letters) shouldBe false
        }
    }
    "No selection cannot change saved data" {
        empty.preview(emptySet(), false) shouldBe none
        shouldThrow<IllegalArgumentException> { ReplyShelf.checkedMerge(none, emptySet(), false, none) }
    }
    "Tap only does not change candidate table even with mixed languages" {
        val saved = listOf(used)
        val seen = ReplyShelf.Options(saved).preview(books, false)
        val after = ReplyShelf.checkedMerge(saved, books, false, seen)
        PersonalPhrases.shortcutTable(after) shouldBe PersonalPhrases.shortcutTable(saved)
        PersonalPhrases.parse(PersonalPhrases.formatted(after)) shouldBe after
        PhraseTools.recent(after).size shouldBe 25
    }
    "Switching languages preserves the same two checked entries" {
        val mixed = setOf(all.last(), row)
        val chosen = empty.preview(mixed, true)
        chosen.map { it.code } shouldBe listOf(row.letters, all.last().letters)
        empty.preview(mixed, false).map { it.text } shouldBe chosen.map { it.text }
        empty.preview(mixed, true) shouldBe chosen
    }
    "A saved reply is protected regardless of shortcut or surrounding spaces" {
        for (entry in listOf(stored, stored.copy(text = " " + stored.text + " ", code = ""))) {
            val state = ReplyShelf.Options(listOf(entry))
            state.exists(row) shouldBe true
            shouldThrow<IllegalArgumentException> { state.preview(first, true) }
            shouldThrow<IllegalArgumentException> { state.preview(first, false) }
        }
    }
    "Mixed case shortcut conflicts use visible alternatives and never overwrite" {
        val saved = listOf(used, used.copy(text = "Next", code = row.letters + "a"))
        val state = ReplyShelf.Options(saved)
        state.letters(row) shouldBe row.letters + "b"
        val seen = state.preview(books, true)
        state.preview(first, true).first() shouldBe seen.first()
        val after = ReplyShelf.checkedMerge(saved, books, true, seen)
        after.take(2) shouldBe saved
        after.map { it.code.lowercase() }.distinct().size shouldBe 26
    }
    "No stale changes or additions outside the list" {
        val seen = empty.preview(first, true)
        for (entry in listOf(used, stored)) shouldThrow<IllegalArgumentException> {
            ReplyShelf.checkedMerge(listOf(entry), first, true, seen)
        }
        shouldThrow<IllegalArgumentException> { ReplyShelf.checkedMerge(none, first, false, seen) }
        shouldThrow<IllegalArgumentException> { empty.preview(setOf(row.copy(text = "Other")), true) }
    }
    "Limit applies to the whole selection without partial writes" {
        val saved = List(PersonalPhrases.LIMIT - 1) { PersonalPhrases.Entry("Test" + it, "", 10) }
        val more = empty.preview(books, false)
        shouldThrow<IllegalArgumentException> { ReplyShelf.checkedMerge(saved, books, false, more) }
        val result = ReplyShelf.checkedMerge(saved, first, false, empty.preview(first, false))
        result.size shouldBe PersonalPhrases.LIMIT
        ReplyShelf.Options(result).free shouldBe 0
    }
    "Shortcut preview matches the existing practice panel" {
        val seen = empty.preview(books, true)
        for (entry in seen) {
            ReplyPractice.lookup(seen, entry.code.uppercase()).lines shouldBe listOf(entry.text)
        }
    }
    "No clipboard access or implicit keyboard changes in picker" {
        val main = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
        val ui = main.resolve("java/com/osfans/trime/unified")
        val text = ui.resolve("PersonalPhrases.kt").readText().substringAfter("fun chooseExamples()").substringBefore("fun pasteReplies()")
        for (label in listOf("Clipboard", "Log.", "Timber.", "deploy(", "applyShortcuts.invoke", "currentInputConnection")) text.contains(label) shouldBe false
        for (label in listOf("addExamples(", "isSaveEnabled = false", "savedBatch(", "state.exists(item)", "submit.isEnabled", "edit(suggestedText")) text.contains(label) shouldBe true
        ui.resolve("UnifiedSettingsActivity.kt").readText().contains("phrases().chooseExamples()") shouldBe true
    }
})
