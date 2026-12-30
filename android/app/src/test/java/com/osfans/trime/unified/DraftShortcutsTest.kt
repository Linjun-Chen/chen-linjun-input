// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.assertions.throwables.shouldThrow
import java.io.File

class DraftShortcutsTest : StringSpec({
    val main = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
    val first = main.resolve("assets/rime/cn_dicts/8105.dict.yaml").useLines { PhraseTools.initials(it) }
    val empty = emptyList<PersonalPhrases.Entry>()
    val source = "等我一下\n我在银行门口\n去重庆看展\nGitHub\nLet's meet at seven!"
    val old = listOf(PersonalPhrases.Entry("Old", "DWYX", 40), PersonalPhrases.Entry("Other", "dwyxa", 10))
    fun make(value: String, saved: List<PersonalPhrases.Entry> = empty) = DraftShortcuts.prepare(value, saved, first, false)
    "Preserve spelling and use the word reading before choosing a letter" {
        make(source) shouldBe "dwyx 等我一下\nwzyhmk 我在银行门口\nqcqkz 去重庆看展\ngh GitHub\nlsmas Let's meet at seven!"
    }
    "Avoid letter collisions even with capital letters" {
        make("等我一下", old) shouldBe "dwyxb 等我一下"
        make("我在银行门口等你\n我在银行门口排队") shouldBe "wzyhmk 我在银行门口等你\nwzyhmka 我在银行门口排队"
    }
    "Calendar and clock remain usable" {
        val result = PhraseTools.withLetters(make("手机\n时间\n日期")!!, empty)
        result.newEntries.size shouldBe 3
        result.newEntries.none { PhraseTools.isCalendar(it.code) } shouldBe true
    }
    "Keep plain English intact and allow changes before saving" {
        val shown = make("Send the new version\nPlease check your email")!!
        val edited = "share " + shown.substringAfter(' ')
        val preview = PhraseTools.withLetters(edited, empty)
        val stored = DraftShortcuts.confirm(empty, empty, edited, preview, false)
        stored.first().code shouldBe "share"
        stored.map { it.text } shouldBe listOf("Send the new version", "Please check your email")
    }
    "Do not turn a draft into a save after the source or privacy changes" {
        val draft = make(source)!!
        val preview = PhraseTools.withLetters(draft, empty)
        for ((value, visible, blocked) in listOf(Triple("changed",true,false),Triple(source,false,false),Triple(source,true,true)))
            DraftShortcuts.canOpen(source, value, blocked, visible) shouldBe false
        DraftShortcuts.canOpen(source,source,false,true) shouldBe true
        shouldThrow<IllegalArgumentException> { DraftShortcuts.confirm(empty, empty, draft, preview, true) }
        shouldThrow<IllegalArgumentException> { DraftShortcuts.confirm(empty, old, draft, preview, false) }
        shouldThrow<IllegalArgumentException> { DraftShortcuts.confirm(empty, empty, draft + "!", preview, false) }
        DraftShortcuts.prepare(source, empty, first, true) shouldBe null
        DraftShortcuts.prepare(source, empty, emptyMap(), false) shouldBe null
    }
    "Use all illustrated shortcuts exactly when available" {
        val rows = ReplyTopics.catalog
        val result = make(rows.joinToString("\n") { it.text })!!
        result shouldBe rows.joinToString("\n") { it.letters + " " + it.text }
    }
    "Ignore duplicates, do not auto-edit a stored reply" {
        make("\uFEFFOld\r\n  Old \n我来了\n我来了\nOther\n", old) shouldBe "wll 我来了"
        make("Old\nOther", old) shouldBe null
        old.size shouldBe 2
    }
    "Two thousand similar lines get different letters and the next line cannot fit" {
        val lines = (1..2000).map { "我在银行门口等你 " + it }
        val text = lines.joinToString("\n")
        val batch = PhraseTools.withLetters(make(text)!!, empty)
        batch.fits shouldBe true
        batch.newEntries.distinctBy { it.code }.size shouldBe 2000
        batch.newEntries.map { it.text } shouldBe lines
        make(text + "\nExtra") shouldBe null
        make(text, old) shouldBe null
    }
    "Reject partial or invalid lists" {
        for (bad in listOf("A\n#bad", "a\tb", "a".repeat(129), " ", "\n\n", " ".repeat(300001) + "yes")) make(bad) shouldBe null
        val clash = "aa One\naa Two"
        shouldThrow<IllegalArgumentException> {
            DraftShortcuts.confirm(empty, empty, clash, PhraseTools.withLetters(clash, empty), false)
        }
    }
    "Separate the suggestion action from writing or applying shortcuts" {
        val ui = main.resolve("java/com/osfans/trime/unified/PersonalPhrases.kt").readText()
        val section = ui.substringAfter("private fun pasteList(").substringBefore("private fun savedBatch(")
        for (term in listOf("帮我想简写", "Suggest letters", "DraftShortcuts.prepare", "DraftShortcuts.canOpen", "PersonalPhrases.acceptDraft", "PrivacyControls.blocksHistory", "返回原句", "running?.cancel()"))
            section.contains(term) shouldBe true
        for (term in listOf("Clipboard", "Log.", "Timber.", "applyShortcuts.invoke", "currentInputConnection"))
            section.contains(term) shouldBe false
    }
    fun batch453(source: String, start: String, before: List<PersonalPhrases.Entry> = empty) =
        DraftShortcuts.prepareWithStart(source, before, first, false, start)
    "New batches give protected calendar keys their own start" {
        make("日期\n时间\n星期\n地铁") shouldBe "wrq 日期\nwsj 时间\nwxq 星期\nwdt 地铁"
        PhraseTools.suggest("地铁", first, emptySet()) shouldBe "wdt"
    }
    "Exact words ending in a stay intact" {
        batch453("SJA\nRQA\nXQA", "") shouldBe "sja SJA\nrqa RQA\nxqa XQA"
    }
    "An optional group start covers both languages without overwriting" {
        batch453("收到，谢谢！\n日期\nBlueSky", " Go ") shouldBe "gosdxx 收到，谢谢！\ngorq 日期\ngobs BlueSky"
        batch453("等我一下", "w", listOf(PersonalPhrases.Entry("test", "WDWYX", 10))) shouldBe "wdwyxa 等我一下"
    }
    "Do not guess a shorter prefix" {
        for (start in listOf("abcde", "ab.cd", "c1", "简写", "x y", "a\nb")) batch453("明天", start) shouldBe null
        batch453("明天", "   ") shouldBe make("明天")
        batch453("明天", "GOOD") shouldBe "goodmt 明天"
    }
    "Selected prefixes keep date and time available" {
        batch453("J", "s") shouldBe "skj J"
        batch453("SJ\nRQ\nXQ\nDT\nTS\nRQZH\nRQEN\nNL", "")!!.lines().map { it.substringBefore(' ') } shouldBe
            listOf("wsj","wrq","wxq","wdt","wts","wrqzh","wrqen","wnl")
    }
    "Only an explicit request can create a grouped draft" {
        DraftShortcuts.prepareWithStart("测试", empty, first, true, "t") shouldBe null
        val ui = main.resolve("java/com/osfans/trime/unified/PersonalPhrases.kt").readText()
        val section = ui.substringAfter("private fun pasteList(").substringBefore("private fun savedBatch(")
        section.contains("start != commonStart?.text?.toString().orEmpty()") shouldBe true
        section.contains("DraftShortcuts.validStart(start)") shouldBe true
    }
    "Two thousand grouped lines stay editable" {
        val plain = (1..2000).map { "每周到图书馆借书 " + it }
        val draft = batch453(plain.joinToString("\n"), "Book")!!
        val parsed = PhraseTools.withLetters(draft, empty)
        parsed.fits shouldBe true
        parsed.newEntries.map { it.text } shouldBe plain
        parsed.newEntries.map { it.code }.distinct().size shouldBe 2000
        parsed.newEntries.all { it.code.startsWith("book") } shouldBe true
    }
    "Quick start and My phrases have a direct entry" {
        val ui = main.resolve("java/com/osfans/trime/unified/UnifiedSettingsActivity.kt").readText()
        val section = ui.substringAfter("private fun beginners()").substringBefore("private fun ")
        section.contains("Add several replies") shouldBe true
        section.contains("Add a name or word") shouldBe true
        val mine = ui.substringAfter("guide(t(\"我的常用语\", \"My phrases\"))").substringBefore("private fun ")
        (mine.indexOf("Add several replies") in 0 until mine.indexOf("Pick replies")) shouldBe true
    }
})
