// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class EnglishEditorWindowTest : StringSpec({
    val subject = "The station is open. He".padStart(96, ' ')
    fun slice(value: String, offset: Int = 0) = EnglishEditorWindow.split(value, value.length, offset)!!
    "one trailing space preserves a complete clause at the exact editor boundary" {
        val window = slice(subject + " ")
        window.atStart shouldBe true
        window.before shouldBe subject + " "
        window.after shouldBe ""
        EnglishEditorWindow.REQUEST_BEFORE shouldBe 98
        EnglishEditorWindow.LOOK_AHEAD shouldBe 2
    }
    "all supported subjects retain only one or two blanks or tabs" {
        for (word in listOf("It", "She", "He", "They")) {
            for (pad in listOf(" ", "\t", "  ", "\t ", " \t")) {
                val s = ("The station is open. " + word).padStart(96, ' ')
                slice(s + pad).before shouldBe s + pad
                slice(s + pad, 4).atStart shouldBe false
            }
        }
        slice(subject + "   ").before.length shouldBe 96
    }
    "an earlier clipped prefix does not become an actual field start" {
        val p = "X." + "The station is open. He".padStart(95, ' ')
        slice(p + " ").before shouldBe p.takeLast(96) + " "
        slice(p + " ").atStart shouldBe false
        slice(subject + " ", 1).atStart shouldBe false
    }
    "preserve the previous limit for other endings and ordinary punctuation" {
        for (tail in listOf("The route is open. You ", "has no boundary He ", "He is ", "home. it ", "路线 是 ", "A. HE ", "A. He\n")) {
            val s = "a".repeat(120) + tail
            slice(s).before shouldBe s.takeLast(96)
            slice(s).atStart shouldBe false
        }
    }
    "right text and an invalid cursor cannot opt into a bigger window" {
        val p = subject + " "
        val s = EnglishEditorWindow.split(p + "next", p.length, 0)!!
        s.before shouldBe p.takeLast(96)
        s.after shouldBe "ne"
        s.atStart shouldBe false
        EnglishEditorWindow.split(p, 0, 0) shouldBe null
        EnglishEditorWindow.split(p, p.length + 1, 0) shouldBe null
        EnglishEditorWindow.split(p, 2, -1) shouldBe null
    }
    "a stable window still contains literal spaces for insertion and freshness checks" {
        val full = slice(subject)
        val spaced = slice(subject + " ")
        (full == spaced) shouldBe false
        val engine = EnglishNextWords("he\twas\tis\tdidn't\nhe has\ta\tto\tbeen".reader().buffered())
        for (s in listOf(full, spaced, slice(subject + "  "))) {
            engine.predict(s.before, s.after, s.atStart) shouldBe listOf("is", "was", "has")
        }
    }
})
