// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class MixedSpacingTest : StringSpec({
    val main = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
    val lines = main.resolve("assets/rime/suishen_mixed_examples.tsv").readLines()
    val book = MixedWordBook.read(lines.asSequence())
    fun preview(text: String) = MixedWordBook.Row(text, "abc", "", "").spaced
    "Use the same letters for either style" {
        val row = book.find("USB 接口").first()
        row.keys shouldBe "usbjk"
        row.spaced shouldBe "USB 接口"
        row.text shouldBe "USB接口"
    }
    "Keep capitals and all the words" {
        preview("试用Google地图") shouldBe "试用 Google 地图"
        preview("存为PDF") shouldBe "存为 PDF"
        preview("用AI写PPT") shouldBe "用 AI 写 PPT"
    }
    "Do not change an ordinary phrase" {
        listOf("明天见", "Office", "USB 接口", "两 点", "OK!", "").forEach { preview(it) shouldBe it }
    }
    "Each bundled example offers a lossless alternative" {
        lines.size shouldBe 5482
        lines.forEach { line ->
            val name = line.substringBefore('\t')
            val other = preview(name)
            other.contains(' ') shouldBe true
            other.replace(" ", "") shouldBe name
            preview(other) shouldBe other
        }
    }
    "Spacing questions in Chinese open the word finder" {
        listOf("带空格", "中英文之间加空格", "我想打带空格的词").forEach {
            ProblemGuide.resolve(it) shouldBe GuideTask.LOOKUP
        }
    }
    "Spacing questions in English open the word finder" {
        listOf("Mixed spacing", "Space between Chinese and English", "words with spaces").forEach {
            ProblemGuide.resolve(it) shouldBe GuideTask.LOOKUP
        }
    }
    "The new choice can be reset and goes through the editor switch" {
        val pkg = main.resolve("java/com/osfans/trime")
        val options = pkg.resolve("unified/InputOptions.kt").readText()
        options.contains("getBoolean(\"mixed_spaced\", true)") shouldBe true
        options.contains("remove(\"mixed_spaced\")") shouldBe true
        pkg.resolve("ime/core/TrimeInputMethodService.kt").readText()
            .contains("setRuntimeOption(\"_suishen_hide_spaced\", !showSpaced)") shouldBe true
    }
    "Changing selection clears the spelling choice and saving goes through the editor" {
        val ui = main.resolve("java/com/osfans/trime/unified/UnifiedSettingsActivity.kt").readText()
        ui.contains("useSpace.isChecked = false") shouldBe true
        ui.contains("if (useSpace.isChecked) phrases().wordShortcut(word.spaced)") shouldBe true
        ui.contains("else phrases().wordShortcut(word.text)") shouldBe true
    }
})
