// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import android.text.InputType
import android.view.inputmethod.EditorInfo

class PhraseToolsTest : StringSpec({
    val main = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
    val root = main.resolve("java/com/osfans/trime/unified")
    val table = main.resolve("assets/rime/cn_dicts/8105.dict.yaml").useLines { PhraseTools.initials(it) }
    val empty = emptyList<PersonalPhrases.Entry>()
    val phrase = PersonalPhrases.Entry("明天见。", "mtj", 10)
    val other = PersonalPhrases.Entry("明天见！", "mtj", 15)
    "Calendar shortcuts are flagged even if an imported code has capitals" {
        for (key in listOf("sj","DT","rq","Ts","xq","nl","rqzh","rqen")) {
            PhraseTools.needsReview(key, emptySet()) shouldBe true
        }
        for (key in listOf("sjh", "xqs", "date", "", "wmsd")) {
            PhraseTools.needsReview(key, emptySet()) shouldBe false
        }
    }
    "Shortcut review finds all shared letters and skips tap-only replies" {
        val list = listOf(phrase,other.copy(code="MTJ"),phrase.copy(code=""),other.copy(code=""),phrase.copy(code="abc"))
        val shared = PhraseTools.sharedCodes(list)
        shared shouldBe setOf("mtj")
        list.map { PhraseTools.needsReview(it.code, shared) } shouldBe listOf(true,true,false,false,false)
        list[1].code shouldBe "MTJ"
    }
    "Proposed letters avoid calendar codes and older uppercase replies without changing them" {
        val existing = setOf("SJA","sjb")
        PhraseTools.suggest("手机", table, existing) shouldBe "wsj"
        PhraseTools.suggest("地铁", table, emptySet()) shouldBe "wdt"
        existing shouldBe setOf("SJA","sjb")
    }
    "People can keep calendar shortcuts when writing or pasting a reply" {
        PhraseTools.problem("稍后见", "sj", 10, null, empty) shouldBe null
        val batch = PhraseTools.withLetters("sj 稍后见\ndt 等他", empty)
        batch.fits shouldBe true
        batch.newEntries.map { it.code } shouldBe listOf("sj", "dt")
    }
    "The settings switch is local and applies when the editor starts" {
        val opts = root.resolve("InputOptions.kt").readText()
        val service = root.parentFile.resolve("ime/core/TrimeInputMethodService.kt").readText()
        opts.contains("getBoolean(\"calendar_first\", false)") shouldBe true
        service.contains("setRuntimeOption(\"_suishen_clock_first\", calendarFirst)") shouldBe true
        val layout = main.resolve("assets/rime")
        val chain = layout.resolve("rime_ice.custom.yaml").readText()
        val position = chain.indexOf("@*suishen_calendar")
        // Privacy replaces candidates with literals. Sort calendar items first so we never need
        // to preserve type information past that boundary.
        (position >= 0 && position < chain.indexOf("@*suishen_privacy")) shouldBe true
        layout.resolve("double_pinyin_flypy.custom.yaml").readText().contains("@*suishen_calendar") shouldBe false
    }
    "Review is easy to find and offers no mass delete" {
        val activity = root.resolve("UnifiedSettingsActivity.kt").readText()
        val edit = root.resolve("PersonalPhrases.kt").readText()
        for (text in listOf("简写不好找？检查一下", "Check my shortcuts", "先显示中文还是时间？", "Words or time first?", "怎么打日期和时间？")) activity.contains(text) shouldBe true
        edit.contains("if (!review && query.isNotBlank()") shouldBe true
        edit.contains("if (review) saved.filter") shouldBe true
    }
    "Common Chinese replies use the initials from the keyboard" {
        PhraseTools.suggest("我马上到。", table, emptySet()) shouldBe "wmsd"
        PhraseTools.suggest("收到，谢谢！", table, emptySet()) shouldBe "sdxx"
    }
    "Mixed replies use word starts and ignore punctuation" {
        PhraseTools.suggest("用 Google Drive 同步。", table, emptySet()) shouldBe "ygdtb"
        PhraseTools.suggest("Thanks, got it!", table, emptySet()) shouldBe "tgi"
        PhraseTools.suggest("🙂", table, emptySet()) shouldBe "kj"
    }
    "Only the first public reading is used for a suggestion" {
        PhraseTools.initials(sequenceOf("重庆\tc", "重\tzhong", "重\tchong", "abc", "")) shouldBe mapOf('重' to 'z')
    }
    "Avoid shortcut collisions for every slot up to the phrase limit" {
        val used = mutableSetOf<String>()
        repeat(2000) {
            val next = PhraseTools.suggest("马上到", table, used)
            check(next.matches(Regex("[a-z]{1,64}")) && used.add(next))
        }
        used.size shouldBe 2000
    }
    "The phrase list shows the last edit and removes duplicate visible replies" {
        PhraseTools.recent(listOf(phrase,other,phrase.copy(code="mtja"))) shouldBe listOf(phrase.copy(code="mtja"),other)
    }
    "Templates are only suggestions and can be saved in either language" {
        for (en in listOf(true,false)) {
            val templates = PhraseTools.starters(en)
            templates.map { it.code }.distinct().size shouldBe 3
            for (x in templates) PhraseTools.problem(x.text,x.code,10,null,empty) shouldBe null
        }
    }
    "A shortcut may intentionally have more than one reply" {
        PhraseTools.problem(other.text,phrase.code,5,null,listOf(phrase)) shouldBe null
        PhraseTools.problem(phrase.text,phrase.code,14,null,listOf(phrase)) shouldBe PhraseTools.Issue.DUPLICATE
        PhraseTools.problem(phrase.text,phrase.code,14,phrase,listOf(phrase)) shouldBe null
    }
    "An edit cannot accidentally overwrite another personal reply" {
        PhraseTools.problem(phrase.text,phrase.code,14,other,listOf(phrase,other)) shouldBe PhraseTools.Issue.DUPLICATE
    }
    "Previously imported alphanumeric codes can still be edited" {
        val old = phrase.copy(code = "Ab'1")
        PhraseTools.problem("new",old.code,10,old,listOf(old)) shouldBe null
        PhraseTools.problem("new",old.code,10,null,empty) shouldBe PhraseTools.Issue.CODE
        val rows = listOf(old,other)
        PersonalPhrases.parse(PersonalPhrases.formatted(rows)) shouldBe rows
    }
    "Blank replies and comment prefixes are caught before saving" {
        PhraseTools.problem(" ", "aa",10,null,empty) shouldBe PhraseTools.Issue.EMPTY
        for (bad in listOf("#skip","a\tb","a\nb","啊".repeat(129))) {
            PhraseTools.problem(bad,"aa",10,null,empty) shouldBe PhraseTools.Issue.TEXT
        }
    }
    "Invalid priorities and hard to type codes are explained" {
        for (bad in listOf(-1,0,101,null)) PhraseTools.problem("ok","ok",bad,null,empty) shouldBe PhraseTools.Issue.WEIGHT
        for (bad in listOf("a b", "AB", "12", "a".repeat(65))) PhraseTools.problem("ok",bad,10,null,empty) shouldBe PhraseTools.Issue.CODE
    }
    "A full collection still allows an edit" {
        val all = List(PersonalPhrases.LIMIT) { phrase.copy(text = "reply $it") }
        PhraseTools.problem("ok","hello",10,null,all) shouldBe PhraseTools.Issue.LIMIT
        PhraseTools.problem("ok","hello",10,all[17],all) shouldBe null
        PersonalPhrases.parse(PersonalPhrases.formatted(all)) shouldBe all
    }
    "Text areas can show phrases, unlike password, numeric or private fields" {
        val text=InputType.TYPE_CLASS_TEXT
        PhraseTools.canShow(text,0,false,false,true) shouldBe true
        PhraseTools.canShow(text or InputType.TYPE_TEXT_FLAG_MULTI_LINE,0,false,false,true) shouldBe true
        for (v in listOf(InputType.TYPE_TEXT_VARIATION_PASSWORD,InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD))
            PhraseTools.canShow(text or v,0,false,false,true) shouldBe false
        for (otherType in listOf(0,InputType.TYPE_CLASS_NUMBER,InputType.TYPE_CLASS_PHONE,InputType.TYPE_CLASS_DATETIME))
            PhraseTools.canShow(otherType,0,false,false,true) shouldBe false
    }
    "A changed input connection or privacy setting invalidates an open list" {
        PhraseTools.canShow(1,0,true,false,true) shouldBe false
        PhraseTools.canShow(1,0,false,true,true) shouldBe false
        PhraseTools.canShow(1,0,false,false,false) shouldBe false
        PhraseTools.canShow(1,EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING,false,false,true) shouldBe false
    }
    "Shortcut insertion goes to the current field and never sends a message" {
        val panel=root.resolve("KeyboardToolsWindow.kt").readText().substringAfter("private fun showPhrases").substringBefore("private fun showGifs")
        for (part in listOf("service.afterComposition", "allowed() && current === connection","service.commitText(entry.text)","if (!allowed()) return@launch"))
            panel.contains(part) shouldBe true
        for (part in listOf("performEditorAction", "sendKey", "sendDownUpKeyEvent", "ClipboardManager","Log.","Timber.")) panel.contains(part) shouldBe false
    }
    "Both settings routes lead to the same quick start and local collection" {
        val ui=root.resolve("UnifiedSettingsActivity.kt").readText()
        for (part in listOf("PHRASE_SETTINGS","::beginners", "::phraseSettings", "PhraseTools.starters", "学过的词", "My phrases", "new user", "Tools → Phrases")) ui.contains(part) shouldBe true
    }
    "A new reply can skip letters and never enters typed suggestions" {
        PhraseTools.problem(phrase.text,"",10,null,empty) shouldBe null
        val tap = phrase.copy(code="")
        val table = PersonalPhrases.shortcutTable(listOf(tap, other))
        table.contains(tap.text) shouldBe false
        table.contains(other.text) shouldBe true
        PersonalPhrases.shortcutTable(listOf(tap)) shouldBe PersonalPhrases.shortcutTable(empty)
        PersonalPhrases.parse(PersonalPhrases.formatted(listOf(tap,other))) shouldBe listOf(tap,other)
    }
    "Tap only and shortcut backups survive a round trip in their original order" {
        val all = (1..2000).map { PersonalPhrases.Entry("明天见 $it", if (it % 2 == 0) "" else "m$it", 10) }
        PersonalPhrases.parse(PersonalPhrases.formatted(all)) shouldBe all
        PersonalPhrases.shortcutTable(all).lineSequence().count { it.startsWith("明天见") } shouldBe 1000
    }
    "Omitting a shortcut does not accept malformed old files" {
        for (bad in listOf("没有列","坏数据\t","坏数据\t\t0","坏数据\t\t1000","坏数据\t12abc\t10")) {
            runCatching { PersonalPhrases.parse(bad) }.isFailure shouldBe true
        }
    }
    "An optional shortcut cannot replace an existing tap only reply" {
        val tap = phrase.copy(code="")
        PhraseTools.problem(phrase.text,"",10,phrase,listOf(phrase,tap)) shouldBe PhraseTools.Issue.DUPLICATE
        PhraseTools.problem(phrase.text,"",10,tap,listOf(phrase,tap)) shouldBe null
    }
    "Multi-line paste keeps the first occurrence and existing shortcuts" {
        val result=PhraseTools.pasted("\uFEFF明天见。\r\n I’m here. \n\n收到！\r\n收到！\n",listOf(phrase))
        result.fits shouldBe true
        result.repeated shouldBe 2
        result.newEntries.map { it.text } shouldBe listOf("I’m here.","收到！")
        result.newEntries.all { it.code.isEmpty() && it.weight==10 } shouldBe true
        result.remaining shouldBe 1999
    }
    "Invalid pasted lines reject the batch and identify their original line number" {
        for (bad in listOf("x\ty", "#skip", "长".repeat(129), "ab\u0000c")) {
            val result=PhraseTools.pasted("第一句\n\n$bad\n下一句",empty)
            result.invalidLine shouldBe 3
            result.fits shouldBe false
            result.newEntries.isEmpty() shouldBe true
        }
    }
    "Batches never silently cut off lines past the limit" {
        val current=(1..1999).map { phrase.copy(text=it.toString()) }
        PhraseTools.pasted("a\nb",current).fits shouldBe false
        PhraseTools.pasted("a\na",current).fits shouldBe true
        PhraseTools.pasted("1\n2\n",current).fits shouldBe false
        PhraseTools.pasted(" \n\n",empty).fits shouldBe false
    }
    "Explicit shortcut mode accepts full width spaces and keeps original punctuation" {
        val b = PhraseTools.withLetters("\uFEFFSDXX　收到，谢谢！\r\nomw On my way!\nmtj\t明天见。", listOf(phrase))
        b.fits shouldBe true
        b.repeated shouldBe 1
        b.newEntries.map { it.text to it.code } shouldBe listOf("收到，谢谢！" to "sdxx", "On my way!" to "omw")
        PersonalPhrases.parse(PersonalPhrases.formatted(b.newEntries)) shouldBe b.newEntries
    }
    "A shortcut conflict rejects the whole batch and reports the right row" {
        for (b in listOf(PhraseTools.withLetters("ab 一\n\nMTJ 二", listOf(phrase)),
            PhraseTools.withLetters("ab 一\n\nAB 二", empty))) {
            b.conflict shouldBe true
            b.fits shouldBe false
            b.invalidLine shouldBe 3
            b.newEntries.isEmpty() shouldBe true
        }
    }
    "A missing or unreadable shortcut never turns into a partial reply" {
        for (s in listOf("ab", "ab2 test", "ab test\tbad", "ab #note", "ab  ","a".repeat(65)+" text", "ab "+"文".repeat(129))) {
            val b = PhraseTools.withLetters("ok Good\n"+s, empty)
            b.invalidLine shouldBe 2
            b.newEntries.isEmpty() shouldBe true
        }
    }
    "Plain sentences stay intact while opt in shortcuts are deduplicated" {
        PhraseTools.pasted("omw On my way!", empty).newEntries.single().text shouldBe "omw On my way!"
        val b = PhraseTools.withLetters("omw On my way!\nOMW  On my way!", empty)
        b.repeated shouldBe 1
        b.newEntries.single().code shouldBe "omw"
        PhraseTools.withLetters("omw On my way!",b.newEntries).fits shouldBe false
        PhraseTools.withLetters("omw On my way!",List(2000){phrase}).fits shouldBe false
    }
    "The batch editor never reads the clipboard or auto applies settings" {
        val body=root.resolve("PersonalPhrases.kt").readText().substringAfter("fun pasteReplies()").substringBefore("fun open()")
        for (marker in listOf("ClipboardManager", "getPrimaryClip", "deploy()", "setPrimaryClip", "Log.", "Timber.")) body.contains(marker) shouldBe false
        for (marker in listOf("add.isEnabled = next.fits", "PersonalPhrases.addBatch", "setOnClickListener", "isSaveEnabled = false")) body.contains(marker) shouldBe true
    }
})
