// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class ReplyLessonTest : StringSpec({
    val empty = emptyList<PersonalPhrases.Entry>()
    fun inserted(text: String): ReplyLesson.Preview {
        var step = ReplyLesson.start(text)!!
        repeat(3) { step = step.tap(step.page) }
        return step
    }
    "Both practice examples exist on the real shelf" {
        listOf(true, false).forEach { english ->
            val phrase = ReplyLesson.example(english)
            ReplyShelf.all.any { it.english == english && it.text == phrase } shouldBe true
            inserted(phrase).draft shouldBe phrase
        }
    }
    "A practice message appears after the same three taps as the keyboard" {
        var step = ReplyLesson.start("  下午 3 点到 A 区  ")!!
        for (action in ReplyLesson.Page.entries.take(3)) {
            step.draft shouldBe ""
            step.selection(empty, false) shouldBe null
            step.page shouldBe action
            step = step.tap(action)
        }
        step.draft shouldBe "下午 3 点到 A 区"
        step.tap(step.page) shouldBe step
        step.selection(empty, false)!!.newEntries shouldBe listOf(PersonalPhrases.Entry(step.draft, "", 10))
    }
    "Back and undo never create an entry" {
        val done = inserted("回头聊！")
        val undo = done.back()!!
        undo.draft shouldBe ""
        undo.selection(empty, false) shouldBe null
        undo.tap(undo.page) shouldBe done
        undo.back()!!.back()!!.back() shouldBe null
        ReplyLesson.start("新的句子")!!.draft shouldBe ""
    }
    "Out of sequence or repeated taps cannot skip steps" {
        for (page in ReplyLesson.Page.entries) {
            var s = ReplyLesson.start("Hi")!!
            repeat(page.ordinal) { s = s.tap(s.page) }
            for (tap in ReplyLesson.Page.entries.filterNot { it == page }) s.tap(tap) shouldBe s
        }
    }
    "Training accepts a single valid line only" {
        for (s in listOf("", "　 ", " #skip", "a\nb", "\tHi", "a\u0000b", "a\uFEFF", "\u200B", "\uD801", "x".repeat(129))) {
            ReplyLesson.start(s) shouldBe null
        }
        val emoji = "🙂".repeat(64)
        inserted(emoji).draft shouldBe emoji
    }
    "Practice never overwrites saved spelling or consumes a shortcut" {
        val existing = listOf(PersonalPhrases.Entry("I’m here", "ih", 92))
        inserted("I’m here").selection(existing, false) shouldBe null
        val add = inserted("aa 手动输入").selection(existing, false)!!
        PersonalPhrases.parse(PersonalPhrases.formatted(existing + add.newEntries)) shouldBe
            existing + PersonalPhrases.Entry("aa 手动输入", "", 10)
        PersonalPhrases.shortcutTable(existing + add.newEntries) shouldBe PersonalPhrases.shortcutTable(existing)
    }
    "Private fields and full collections refuse saves" {
        val done = inserted("Got it")
        done.selection(empty, true) shouldBe null
        val full = List(PersonalPhrases.LIMIT) { PersonalPhrases.Entry("reply $it", "", 10) }
        done.selection(full, false) shouldBe null
        done.selection(full.drop(1), false)!!.fits shouldBe true
    }
    "The keyboard and settings name the same actions in both languages" {
        val src = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }.resolve("java/com/osfans/trime/unified")
        val code = src.resolve("PersonalPhrases.kt").readText().substringAfter("fun learnReply()").substringBefore("fun chooseExamples()")
        val settings = src.resolve("UnifiedSettingsActivity.kt").readText()
        for (term in listOf("Clipboard", "Log.", "Timber.", "commitText(", "deploy(", "currentInputConnection", "startActivity(", "setPrimaryClip")) code.contains(term) shouldBe false
        for (term in listOf("isSaveEnabled = false", "check(!PrivacyControls.blocksHistory)", "step.selection(", "addBatch(", "setOnDismissListener", "entry.text.clear()", "current == revision", "工具", "Tools", "常用语", "Phrases")) code.contains(term) shouldBe true
        settings.contains("::myDictionary") shouldBe true
        (settings.split("phrases().learnReply()").size >= 5) shouldBe true
    }
    "New users can locate the right dictionary in Chinese or English" {
        for (q in listOf("词典","个人词典","我的字典","我的词典在哪里？","My dictionary", "Custom dictionary")) HelpTopic.find(q) shouldBe HelpTopic.BOOK
        for (q in listOf("名字打不出来","品牌搜不到","添加新词","记住这个词","店名输不出", "I CAN'T TYPE A NAME","add a word","missing street")) HelpTopic.find(q) shouldBe HelpTopic.ADD
    }
    "A ranking question or speech mistake is distinct from adding a name" {
        for (q in listOf("名字排得太后","这个词太靠后","move up a word")) HelpTopic.find(q) shouldBe HelpTopic.LEARN
        for (q in listOf("语音老是听错名字","名字听错了","misheard name", "voice spelling")) HelpTopic.find(q) shouldBe HelpTopic.FIX
        for (q in listOf("练习存一句","教我练习常用语", "跟着存一句", "Practice saving a reply", "Try a reply")) HelpTopic.find(q) shouldBe HelpTopic.PRACTICE
        for (q in listOf("自定义短语","怎么保存同一句话","save a reply")) HelpTopic.find(q) shouldBe HelpTopic.PHRASE
    }
})
