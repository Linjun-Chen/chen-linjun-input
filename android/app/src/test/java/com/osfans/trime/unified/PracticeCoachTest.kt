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

    "a newly opened empty exercise drops previous picks and backspaces" {
        PracticeCoach.startsTrial("", false, false) shouldBe true
        for (draft in listOf("", " ", "还在写")) for (pending in listOf(false, true)) {
            PracticeCoach.startsTrial(draft, pending, true) shouldBe false
            if (pending || draft.isNotEmpty()) PracticeCoach.startsTrial(draft, pending, false) shouldBe false
        }
        ui.contains("PracticeCoach.startsTrial(field.text, composing, shown && field.hasFocus())") shouldBe true
        ui.contains("PracticeCoach.startsTrial(test.text,") shouldBe true
    }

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
    "the reading lesson matches verified full and Xiaohe spellings in both toolbar modes" {
        val lesson = PracticeCoach.READING
        for (fly in listOf(false, true)) for (english in listOf(false, true)) for (full in listOf(false, true)) {
            val coach = PracticeCoach(if (fly) "double_pinyin_flypy" else "rime_ice",
                english, full, true, true, canChangeReading = true)
            coach.next(PracticeCoach.METRO) shouldBe lesson
            coach.choices().single { it.first == lesson }.second.contains("她") shouldBe true
            val instruction = coach.message(lesson, "")
            instruction.contains(if (fly) "tamftsyile" else "tamentongyile") shouldBe true
            instruction.contains(if (english) "hold" else "长按") shouldBe true
            instruction.lines().size shouldBe if (full) 2 else 1
            coach.complete(lesson, "他们同意了") shouldBe false
            coach.complete(lesson, "她们同意了") shouldBe true
            coach.message(lesson, lesson).contains(if (english) "Got it" else "打对了") shouldBe true
            for (chosen in listOf("他们同意了", "它们同意了")) {
                coach.retryReading(lesson, chosen, false) shouldBe true
                coach.retryReading(lesson, chosen, true) shouldBe false
                coach.retryReading("", chosen, false) shouldBe false
                coach.message(lesson, chosen).contains(if (english) "Retry" else "重试") shouldBe true
                coach.message(lesson, chosen, true) shouldBe instruction
            }
            for (typed in listOf("", "他们", "她们同意了", "他们同意了。", "他们同意了 ")) {
                coach.retryReading(lesson, typed, false) shouldBe false
            }
        }
    }
    "unsupported schemes and disabled alternatives hide the lesson and its retry" {
        val lesson = PracticeCoach.READING
        for (model in listOf(deck(), PracticeCoach("other", false, true, true, true, canChangeReading = true))) {
            model.restore(lesson) shouldBe ""
            model.choices().none { it.first == lesson } shouldBe true
            model.message(lesson, "") shouldBe ""
            model.retryReading(lesson, "他们同意了", false) shouldBe false
        }
        val config = ui.substringAfter("private fun practiceCoach()").substringBefore("private fun updatePracticeHint()")
        // The supported 5, 7 and 9 item menus have the same lesson. The
        // keyboard still checks the configured boundary before offering it.
        config.contains("canChangeReading = !PrivacyControls.enabled && InputOptions.sentenceAlternatives(this),") shouldBe true
        config.substringAfter("canChangeReading = ").substringBefore("canEditDraft = ")
            .trim() shouldBe "!PrivacyControls.enabled && InputOptions.sentenceAlternatives(this),"
        (ui.indexOf("style.add(card, exerciseHeader, 0)") < ui.indexOf("style.add(card, test, 10)")) shouldBe true
    }

    "exercise rows have short examples and separate hints in both languages and layouts" {
        for (en in listOf(false,true)) for (full in listOf(false,true)) for (fly in listOf(false,true)) {
            val c = PracticeCoach(if (fly) "double_pinyin_flypy" else "rime_ice", en, full,
                examples = true, mixed = true, canChangeReading = true)
            val rows = c.choices()
            rows.map { it.first }.distinct().size shouldBe rows.size
            for ((target, text) in rows) {
                val lines = text.lines()
                lines.size shouldBe 2
                lines.all { it.isNotBlank() && it.trim() == it } shouldBe true
                if (target.isNotEmpty()) lines.first() shouldBe target
                if (target == PracticeCoach.READING) lines.last().contains(if (en) "Hold" else "长按") shouldBe true
                if (target == PracticeCoach.EXPAND) lines.last().contains(if (en) "More suggestions" else "展开") shouldBe false
            }
        }
    }

    "reopening the checked lesson also shows earlier choices without changing focus" {
        ui.contains(".show().listView.showPracticeContext()") shouldBe true
        practiceScroll(1860, 165, 0) shouldBe -847
        practiceScroll(480, 260, 20) shouldBe -90
        for (space in listOf(0, 150, 340, 701, 3021)) {
            for (row in listOf(0, 98, 173, 385, 4000)) {
                for (top in listOf(-1, 0, 12, 300, 800)) {
                    val offset = practiceScroll(space, row, top)
                    (offset <= 0) shouldBe true
                    if (row == 0 || top < 0 || row + top >= space) offset shouldBe 0
                    if (offset != 0) {
                        (top - offset + row <= space) shouldBe true
                        (top - offset == (space - row) / 2) shouldBe true
                    }
                }
            }
        }
    }

    "the undo is above the practice editor and appears only before the next edit" {
        val header = ui.indexOf("style.add(card, exerciseHeader, 0)")
        val undo = ui.indexOf("style.add(card, it, 0)", header)
        val entry = ui.indexOf("style.add(card, test, 10)")
        (header >= 0 && header < undo && undo < entry) shouldBe true
        ui.contains("action(undoArea,") shouldBe true
        ui.contains("val showRestore = undo.available(draft)") shouldBe true
        ui.contains(".setSingleChoiceItems(PracticeRows(style, choices)") shouldBe true
    }

    "Retry can be undone when resetting the first pick counter refreshes the UI immediately" {
        val undo = TypingTips.PracticeUndo()
        val draft = StringBuilder("他们同意了")
        val prompt = PracticeCoach.READING
        val seen = mutableListOf<Boolean>()
        undo.clear(draft, prompt, {
            draft.clear()
            seen += undo.available(draft)
        }, { seen += undo.available(draft) })
        seen shouldBe listOf(true, true)
        undo.take(draft) shouldBe ("他们同意了" to prompt)
        undo.take(draft) shouldBe null
        ui.contains("undo.clear(test.text, practicePrompt, { test.text.clear() }, ImeDiagnostics::clearTrial)") shouldBe true
    }

    "Typing instead of restoring the last exercise prevents a delayed undo" {
        val undo = TypingTips.PracticeUndo()
        val draft = StringBuilder("他们同意了")
        undo.clear(draft, PracticeCoach.READING, { draft.clear() }, { undo.available(draft) })
        draft.append("她们")
        undo.take(draft) shouldBe null
        draft.clear()
        undo.take(draft) shouldBe null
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
