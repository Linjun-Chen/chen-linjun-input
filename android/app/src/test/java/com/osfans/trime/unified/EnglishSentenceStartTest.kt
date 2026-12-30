// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class EnglishSentenceStartTest : StringSpec({
    val base = EnglishPhraseHints.Menu(emptyList())
    fun hint(text: String, after: String = "", start: Boolean = true, model: Boolean = false,
             menu: EnglishPhraseHints.Menu = base) = EnglishSentenceStart.fill(text, after, start, model, menu)
    "after a greeting offer How and keep follow-ups capitalized" {
        for (line in listOf("Good morning! ", "Hello there. ", "Hi, Alex! ")) {
            hint(line).words shouldBe listOf("How", "I", "Can")
        }
    }
    "follow subjects without copying the name" {
        hint("She is here. ").words.first() shouldBe "She"
        hint("They left. ").words.first() shouldBe "They"
        hint("He'll call. ").words.first() shouldBe "He"
        hint("Her ticket arrived. ").words.first() shouldBe "She"
        hint("Matt was happy. ").words shouldBe listOf("The", "It", "This")
    }
    "read just the last complete sentence" {
        hint("She is away. We stayed. ").words.first() shouldBe "We"
        hint("d gone. They are here. ", start = false).words.first() shouldBe "They"
        hint("Can you help? ").words shouldBe listOf("I", "What", "Do")
    }
    "require exactly one space after a complete sentence" {
        for (s in listOf("", "Hi ", "We went,", "We went, ", "We went.", "We went.  ", "We left.\n",
            "We went.. ", "They win?! ", "We went。 ", "He  went. ", "He went; ", "No. ", "he went. ", "They go.\t")) {
            (hint(s) === base) shouldBe true
        }
    }
    "protect the right side, clipped context and long input" {
        for (s in listOf(" ", "x", ".", "0", "/", "🙂")) (hint("She went. ", after = s) === base) shouldBe true
        (hint("She went. ", start = false) === base) shouldBe true
        (hint("Text " + "x".repeat(90) + ". ") === base) shouldBe true
    }
    "reject identifiers, addresses, titles, abbreviations and mixed scripts" {
        for (s in listOf("Send user@abc. ", "They use www.test. ", "Hi Bill Jr. ", "Call Mr. ", "Read vol. ",
            "Hello A. ", "Check U.S. ", "Send API. ", "Open a/b. ", "Read a_b. ", "It costs 42. ",
            "联系 She went. ", "Hi. Good morning! 🙂 ", "Hi\nWe left. ")) {
            (hint(s) === base) shouldBe true
        }
    }
    "keep expanded, extra, existing and model suggestions" {
        for (m in listOf(base.copy(words = listOf("old")), base.copy(extra = listOf("x")), base.turn().copy(expanded = true))) {
            (hint("She came. ", menu = m) === m) shouldBe true
        }
        (hint("She came. ", model = true) === base) shouldBe true
    }
    "successive calls do not carry text or choices over" {
        repeat(12) {
            hint("I arrived. ").words shouldBe listOf("I", "Can", "What")
            hint("Thanks again! ").words shouldBe listOf("I", "Have", "Can")
            hint("She arrived. ").words shouldBe listOf("She", "The", "It")
        }
    }
})
