// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class RepeatedPairTest : StringSpec({
    val assets = sequenceOf("src/main/assets", "app/src/main/assets").map(::File).first { it.isDirectory }
    val dictionary = EnglishNextWords(assets.resolve("english_continuation.tsv").bufferedReader())
    val demo = "I like green tea. Do you have green"
    val start = EnglishPhraseHints.Menu(listOf("eyes", "fingers", "leaves"))
    fun hint(text: String, tail: String = "", opened: Boolean = true, bar: EnglishPhraseHints.Menu = start) =
        dictionary.forThisMessage(text, tail, opened, bar)
    "the lesson works with the shipping dictionary" {
        dictionary.predict(demo, "", true) shouldBe start.words
        hint(demo).words shouldBe listOf("eyes", "fingers", "tea")
        hint(demo).turn().words shouldBe listOf("leaves")
        hint(demo).turn().turn() shouldBe hint(demo)
    }
    "one or two trailing spaces give identical suggestions" {
        hint("$demo ") shouldBe hint(demo)
        hint("$demo  ") shouldBe hint(demo)
        hint("$demo   ") shouldBe start
        hint("$demo\t") shouldBe start
    }
    "do not fill inside a draft or after a partial editor word" {
        for (tail in listOf("!", ".", " ", "a", "中文", "\n")) hint(demo, tail) shouldBe start
        hint("green tea. Do you have green", opened = false) shouldBe start
        hint("x green tea. Do you have green", opened = false) shouldBe hint(demo)
    }
    "a short subject requires two matching tokens without overlap" {
        hint("Can I book a ticket or book a").words.last() shouldBe "ticket"
        hint("Can I buy a ticket or book a") shouldBe start
        hint("Can I book a ticket or try a") shouldBe start
        hint("Can I book a book a") shouldBe start
    }
    "leave unknown pairs and private strings out" {
        for (text in listOf("green zxqplm", "green Tea", "green tea@site", "green tea_code",
            "green tea/abc", "green tea8", "green tea.net", "green tea-bag", "green tea's",
            "green tea\n", "green 'tea'", "green 茶", "green tea#id", "green tea:word", "green tea+"))
            hint("I like $text. Do you have green") shouldBe start
        val tiny = EnglishNextWords("green\tbrown\ntea\tpot\n".reader().buffered())
        tiny.forThisMessage(demo, "", true, start) shouldBe start
        val missing = EnglishNextWords("green tea\tfor\n".reader().buffered())
        missing.forThisMessage(demo, "", true, start) shouldBe start
    }
    "limit the recent match without changing the existing editor window" {
        val old = "green tea " + "a ".repeat(44) + "have green"
        for (spaces in 0..2) {
            val text = old + " ".repeat(spaces)
            val win = requireNotNull(EnglishEditorWindow.split(text, text.length, 0))
            hint(win.before, win.after, win.atStart) shouldBe start
        }
        hint("green tea " + "a ".repeat(33) + "have green") shouldBe hint(demo)
        hint("green tea " + "a ".repeat(39) + "have green") shouldBe start
    }
    "do not change a brand list or duplicate words across pages" {
        for (bar in listOf(start.copy(extra = listOf("Tea")), start.copy(expanded = true),
            start.copy(words = listOf("Tea", "eyes", "leaves")), start.copy(words = emptyList()),
            start.copy(words = listOf("eyes")))) hint(demo, bar = bar) shouldBe bar
        val two = start.copy(words = start.words.take(2))
        hint(demo, bar = two).words shouldBe hint(demo).words
        hint(demo, bar = two).extra shouldBe emptyList()
    }
    "only the last matching occurrence can suggest a pair" {
        hint("I like green tea and green zxqplm. Do you have green") shouldBe start
        hint("I like green zxqplm and green tea. Do you have green") shouldBe hint(demo)
        hint("I like green tea. Do you have gre") shouldBe start
    }
    "the switch is opt in and respects editor safety and the local model" {
        val root = requireNotNull(assets.parentFile).resolve("java/com/osfans/trime/unified")
        val config = root.resolve("InputOptions.kt").readText()
        config.contains("getBoolean(\"english_repeat\", false)") shouldBe true
        config.contains("remove(\"english_repeat\")") shouldBe true
        val code = root.resolve("EnglishContinuation.kt").readText()
        code.contains("directory == null && InputOptions.englishRepeat(context)") shouldBe true
        code.contains("current == suggestion.surrounding") shouldBe true
        code.contains("PrivacyControls.blocksHistory || PrivacyControls.password(info)") shouldBe true
        code.contains("EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING") shouldBe true
        val ui = root.resolve("UnifiedSettingsActivity.kt").readText()
        ui.contains("提示这段里用过的搭配") shouldBe true
        ui.contains("Suggest repeated word pairs") shouldBe true
        ui.contains("val visible = if (on) View.VISIBLE else View.GONE") shouldBe true
        ui.contains("choices.visibility = visible") shouldBe true
        ui.contains("practice?.visibility = visible") shouldBe true
        ui.contains("val prompt = EnglishPractice.prompt(InputOptions.englishContinuation(this)") shouldBe true
        ui.contains("practicePrompt = prompt") shouldBe true
        EnglishPractice.prompt(on = true, phrases = false, repeat = true, model = false) shouldBe demo
        EnglishPractice.prompt(on = true, phrases = false, repeat = false, model = false) shouldBe "thank"
        EnglishPractice.prompt(on = false, phrases = true, repeat = true, model = false) shouldBe null
    }
})
