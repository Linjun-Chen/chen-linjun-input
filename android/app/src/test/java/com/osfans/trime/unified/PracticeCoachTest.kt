// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class PracticeCoachTest : StringSpec({
    fun deck(fly: Boolean = false, en: Boolean = false, full: Boolean = true, tips: Boolean = true, mixed: Boolean = true) =
        PracticeCoach(if (fly) "double_pinyin_flypy" else "rime_ice", en, full, tips, mixed)
    val ui = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
        .resolve("java/com/osfans/trime/unified/UnifiedSettingsActivity.kt").readText()

    "Greetings and Metro always teach the active scheme" {
        for (en in listOf(false, true)) for (full in listOf(false, true)) {
            for ((goal, p, f) in listOf(Triple("你好","nihao","nihc"), Triple("地铁","ditie","ditp"), Triple("USB接口","usbjiek","usbjpk"))) {
                deck(false,en,full).message(goal,"").contains(p) shouldBe true
                deck(true,en,full).message(goal,"").contains(f) shouldBe true
                deck(true,en,full).message(goal,"").contains(p) shouldBe false
            }
        }
    }
    "Simple leads with one stable instruction during partial, unrelated and composing text" {
        val c = deck(full = false)
        val instruction = c.message("生日快乐","")
        instruction.lines().size shouldBe 1
        instruction.contains("srkl") shouldBe false
        for (text in listOf("s", "生日", "生气", "shengrikuai", "🍒", "生日快乐")) {
            c.message("生日快乐",text,true) shouldBe instruction
        }
        c.message("生日快乐","生日快乐").contains("打对了") shouldBe true
    }
    "Full shows exactly one applicable shortcut or pair breakdown and respects examples off" {
        for (en in listOf(false,true)) {
            deck(en=en).message("辛苦了","").contains("xkl") shouldBe true
            deck(fly=true,en=en).message("辛苦了","").contains("xb ku le") shouldBe true
            deck(fly=true,en=en).message("辛苦了","").contains("xkl") shouldBe false
            deck(en=en,tips=false).message("辛苦了","").lines().size shouldBe 1
        }
    }
    "Mode changes keep the same lesson and the complete cycle never repeats early" {
        for (fly in listOf(false,true)) for (en in listOf(false,true)) for (mix in listOf(false,true)) {
            val c = deck(fly,en,mixed=mix)
            val simple = deck(fly,en,false,mixed=mix)
            val names = c.choices().map { it.first }
            val cycle = generateSequence(c.first, c::next).take(names.size-1).toList()
            cycle.toSet().size shouldBe names.size-1
            c.next(cycle.last()) shouldBe c.first
            names.contains("USB接口") shouldBe mix
            names.forEach { simple.restore(it) shouldBe it }
            simple.choices().map { it.first } shouldBe names
            c.first shouldBe if (en) "hello" else "你好"
        }
    }
    "Free typing preserves input, makes no corrections, and has no score hint" {
        val c = deck()
        c.restore("") shouldBe ""
        c.message("", "long personal draft") shouldBe ""
        c.complete("","") shouldBe false
        c.confirm("你好","draft","",true) shouldBe false
        c.next("") shouldBe c.first
    }
    "Confirmation protects incomplete text and active composition" {
        val c = deck()
        c.confirm("你好","你","地铁",false) shouldBe true
        c.confirm("你好","你好","地铁",true) shouldBe true
        c.confirm("你好","你好","地铁",false) shouldBe false
        c.confirm("你好","你","你好",true) shouldBe false
        c.confirm("你好","","地铁",false) shouldBe false
        c.confirm("","🍒","地铁",false) shouldBe true
        c.confirm("你好","你好！","地铁",false) shouldBe true
    }
    "Draft undo restores the previous public lesson and new text invalidates it" {
        val undo = TypingTips.PracticeUndo()
        undo.beforeClear("你🍒", "你好")
        undo.available("") shouldBe true
        undo.take("") shouldBe ("你🍒" to "你好")
        undo.take("") shouldBe null
        undo.beforeClear("你", "你好")
        undo.available("别的内容") shouldBe false
        undo.take("") shouldBe null
    }
    "A different schema or unsupported mixed words cannot leak stale instructions" {
        val c = PracticeCoach("other",false,true,true,true)
        c.choices().size shouldBe 4
        c.restore("你好") shouldBe ""
        c.restore(null) shouldBe "hello"
        c.restore("personal") shouldBe ""
        deck(mixed=false).message("USB接口","") shouldBe ""
        deck(mixed=false).restore("USB接口") shouldBe ""
    }
    "English handles sentence case and one trailing auto-space without partial matches" {
        val c = deck(en=true)
        for (text in listOf("hello","HELLO","Hello ")) c.complete("hello",text) shouldBe true
        for (text in listOf("hello!","hello  ","hell","hello world")) c.complete("hello",text) shouldBe false
        c.complete("你好","你好 ") shouldBe false
    }
    "Existing English next word practices survive recreation" {
        val c = deck()
        for (pairs in listOf(false,true)) for (repeat in listOf(false,true)) for (model in listOf(false,true)) {
            val label = EnglishPractice.prompt(true,pairs,repeat,model)!!
            c.restore(label) shouldBe label
            c.message(label,label).contains(label) shouldBe true
        }
    }
    "Launch paths use the same local guarded picker and reset per-view counters" {
        listOf("openPractice(coach.first)", "openPractice(PracticeCoach.METRO)", "openPractice(prompt)",
            "practice_exercise", "coach.confirm(", "if (savedInstanceState == null) ImeDiagnostics.clearTrial()",
            "View.ACCESSIBILITY_LIVE_REGION_POLITE", "refreshPractice = null", "launchPractice = null",
            "privateImeOptions = ImeDiagnostics.MAIN_PRACTICE").forEach { ui.contains(it) shouldBe true }
        ui.contains("prompts.random()") shouldBe false
    }
    "A tap to launch or choose never inserts sample text or touches clipboard" {
        val section = ui.substringAfter("fun choose(next: String)").substringBefore("gridButton(edits,")
        section.contains("choose(coach.next(") shouldBe true
        for (token in listOf("test.setText(", "commitText(", "setPrimaryClip", "Log.", "Timber.", "putString(")) {
            section.contains(token) shouldBe false
        }
    }
})
