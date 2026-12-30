// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class TypingPanelsTest : StringSpec({
    "The two lookup prefixes are explained in both languages" {
        val rows = TypingTips.lookupExamples
        rows.size shouldBe 3
        listOf("pphuawei", "dmbeijing", "dmde", "dmsyx").forEach { key ->
            rows.count { key in it.first && key in it.second } shouldBe 1
        }
    }
    "Lookup help never suggests changing a setting while private" {
        listOf(false, true).forEach { schema ->
            listOf(false, true).forEach { priority ->
                TypingTips.lookupStep(schema, priority, true) shouldBe TypingTips.LookupStep.PRIVATE
            }
        }
    }
    "Lookup help only points at the next relevant setting" {
        TypingTips.lookupStep(false, false, false) shouldBe TypingTips.LookupStep.SCHEME
        TypingTips.lookupStep(false, true, false) shouldBe TypingTips.LookupStep.SCHEME
        TypingTips.lookupStep(true, false, false) shouldBe TypingTips.LookupStep.PRIORITY
        TypingTips.lookupStep(true, true, false) shouldBe TypingTips.LookupStep.READY
    }
    "Five independent bilingual headings tell users where to start" {
        TypingArea.entries.map { it.zh }.distinct().size shouldBe 5
        TypingArea.entries.map { it.en }.distinct().size shouldBe 5
        TypingArea.entries.all { it.hint.isNotBlank() && it.summary.isNotBlank() } shouldBe true
    }
    "A new keyboard starts with compact settings in both modes" {
        val panels = TypingPanels()
        panels[false] shouldBe null
        panels[true] shouldBe null
    }
    "One section is open per mode and saved state survives a theme change" {
        val panels = TypingPanels()
        panels.select(false, TypingArea.WORDS)
        panels.select(true, TypingArea.STREETS)
        panels.select(true, TypingArea.NEXT)
        val restored = TypingPanels(panels[false]?.name, panels[true]?.name)
        restored[true] shouldBe TypingArea.NEXT
        restored[false] shouldBe TypingArea.WORDS
        restored.select(false, TypingArea.WORDS, toggle = true)
        restored[false] shouldBe null
        restored[true] shouldBe TypingArea.NEXT
    }
    "A repeat search reveals the same panel instead of closing it" {
        for (full in listOf(true, false)) {
            val state = TypingPanels("obsolete", "unrecognized")
            state[full] shouldBe null
            for (area in TypingArea.entries) {
                repeat(2) { state.select(full, area) }
                state[full] shouldBe area
                state[!full] shouldBe null
            }
        }
    }
    "Word suggestions require both normal Latin ranking and mixed typing in a valid editor" {
        for (mask in 0..63) {
            fun flag(bit: Int) = mask and bit != 0
            val latin = InputOptions.allowLatinPriority(flag(2), flag(8), flag(16), flag(32))
            TypingPanels.allowEnglish(flag(1), latin, flag(4)) shouldBe (mask == 15)
        }
    }
    "Help lists exactly the missing switches in either language" {
        for (n in 0..2) {
            val hint = TypingPanels.englishHelp(true, n == 1, n == 2, false, false)!!
            hint.first.contains("品牌与英文优先") shouldBe (n != 1)
            hint.second.contains("Prioritize brands and English") shouldBe (n != 1)
            hint.first.contains("小写输入中英混合词") shouldBe (n != 2)
            hint.second.contains("Mixed terms in lowercase") shouldBe (n != 2)
        }
    }
    "No confusing test invitation while disabled or looking for addresses" {
        for (examples in listOf(false, true)) {
            TypingPanels.englishHelp(false, true, true, false, examples) shouldBe null
            val street = TypingPanels.englishHelp(true, true, true, true, examples)!!
            street.first.contains("地址优先") shouldBe true
            street.second.contains("Prioritize street names") shouldBe true
            street.first.contains("blends") shouldBe false
        }
    }
    "Space behavior is clear even without examples" {
        for (examples in listOf(true, false)) {
            val hint = TypingPanels.englishHelp(true, true, true, false, examples)!!
            hint.first.contains("blends") shouldBe examples
            hint.second.contains("blends") shouldBe examples
            hint.first.contains("空格仍选第一个词") shouldBe true
            hint.second.contains("Space still picks the first") shouldBe true
        }
    }
    "Default modes describe their actual center buttons in the active language" {
        for (english in listOf(true, false)) {
            val simple = TypingPanels.modeHelp(false, null, null, english)
            val full = TypingPanels.modeHelp(true, null, null, english)
            simple.startsWith(if (english) "Simple keeps the middle clear" else "简洁模式把中间留空") shouldBe true
            full.startsWith(if (english) "Full shows" else "完整模式显示") shouldBe true
            full.lines()[1] shouldBe if (english) "Clipboard · Edit · Emoji" else "剪贴板 · 编辑 · 表情"
        }
    }
    "Switching modes puts the current layout first and keeps both pins" {
        for (en in listOf(true, false)) for (a in ToolbarChoices.options) for (b in ToolbarChoices.options) {
            val old = TypingPanels.modeHelp(false, a, b, en)
            val now = TypingPanels.modeHelp(true, a, b, en)
            val order = ToolbarChoices.tools(true, b).joinToString(" · ") { ToolbarChoices.title(it, en) }
            now.lines()[1] shouldBe order
            old.lines().last() shouldBe order
            if (a.isNotEmpty()) {
                val one = ToolbarChoices.title(a, en)
                old.lines().first().contains(one) shouldBe true
                now.lines().last().contains(one) shouldBe true
            }
        }
    }
    "A missing or old button falls back to the actual defaults" {
        for (en in listOf(true, false)) for (full in listOf(false, true)) {
            TypingPanels.modeHelp(full, "unknown", "unknown", en) shouldBe TypingPanels.modeHelp(full, null, null, en)
        }
    }
    "Descriptions always tell the user where to get hidden buttons" {
        for (en in listOf(true, false)) for (full in listOf(false, true)) {
            val help = TypingPanels.modeHelp(full, ToolbarChoices.PHRASES, ToolbarChoices.PHRASES, en)
            help.contains(if (en) "Tools" else "「工具」") shouldBe true
            help.contains("null") shouldBe false
            help.lines().size shouldBe 3
        }
    }
    "Linked settings return step by step in the same mode" {
        for (mode in listOf(false, true)) {
            val panels = TypingPanels()
            panels.select(mode, TypingArea.MIXED)
            panels.follow(mode, TypingArea.STREETS)
            panels.follow(mode, TypingArea.WORDS)
            panels.previous(!mode) shouldBe null
            panels.back(!mode) shouldBe null
            panels.back(mode) shouldBe TypingArea.STREETS
            panels.back(mode) shouldBe TypingArea.MIXED
            panels.back(mode) shouldBe null
            panels[mode] shouldBe TypingArea.MIXED
        }
    }
    "Self links and cycles do not make Back endless" {
        for (start in TypingArea.entries) for (end in TypingArea.entries) {
            val p = TypingPanels(start.name)
            repeat(4) { p.follow(false, end) }
            p.previous(false) shouldBe start.takeUnless { it == end }
            p.follow(false, start)
            p.previous(false) shouldBe null
            p[false] shouldBe start
        }
    }
    "A fresh search or a collapsed panel cancels only its own links" {
        for (toggle in listOf(false, true)) {
            val p = TypingPanels("WORDS", "MIXED")
            p.follow(false, TypingArea.STREETS)
            p.follow(true, TypingArea.ENGLISH)
            p.select(true, TypingArea.ENGLISH, toggle)
            p.previous(true) shouldBe null
            p.previous(false) shouldBe TypingArea.WORDS
            p.forgetLinks(false)
            p[false] shouldBe TypingArea.STREETS
            p.previous(false) shouldBe null
        }
    }
    "Both navigation paths survive language or theme changes without storing input" {
        val p = TypingPanels("WORDS", "MIXED")
        p.follow(false, TypingArea.STREETS)
        p.follow(true, TypingArea.ENGLISH)
        p.follow(true, TypingArea.NEXT)
        val q = TypingPanels(p[false]?.name, p[true]?.name)
        for (mode in listOf(true, false)) q.restoreTrail(mode, p.snapshot(mode))
        q.back(true) shouldBe TypingArea.ENGLISH
        q.back(false) shouldBe TypingArea.WORDS
        q.back(true) shouldBe TypingArea.MIXED
    }
    "Unknown and invalid navigation paths are ignored as a unit" {
        val q = TypingPanels("MIXED")
        for (path in listOf(null, "", "WORDS,old", "WORDS,WORDS", "WORDS,MIXED", "NEXT,")) {
            q.restoreTrail(false, "WORDS")
            q.restoreTrail(false, path)
            q.previous(false) shouldBe null
        }
        q.restoreTrail(true, "WORDS")
        q.previous(true) shouldBe null
    }
    "The return button names the originating section in both languages" {
        for (a in TypingArea.entries) {
            TypingPanels.returnLabel(a, false).contains(a.zh) shouldBe true
            TypingPanels.returnLabel(a, true).contains(a.en) shouldBe true
        }
    }
    "Cross links match the active dependency even without examples" {
        for (street in 0..2) for (mask in 0..7) {
            fun flag(bit: Int) = mask and bit != 0
            TypingPanels.extraNeedsWords(flag(1), street, flag(2), flag(4)) shouldBe (street == 0 && mask == 3)
            TypingPanels.needsCompletions(flag(1), flag(2)) shouldBe (mask == 1 || mask == 5)
        }
    }
    "Repeat Backspace no longer teaches an unavailable clear gesture" {
        val repeat = TypingPanels.backspaceHelp(false)
        repeat.first.contains("松手就停") shouldBe true
        repeat.second.contains("Release to stop") shouldBe true
        repeat.first.contains("撤销") shouldBe false
        repeat.second.contains("Undo") shouldBe false
        TypingPanels.backspaceHelp(true).first.contains("撤销") shouldBe true
        TypingPanels.backspaceHelp(true).second.contains("Undo") shouldBe true
    }
    "Paused sentence controls give a single recovery path in both languages" {
        for (local in listOf(false, true)) for (mode in EverydayMode.entries) {
            for (step in TypingTips.ReplyStep.entries) for (examples in listOf(false, true)) {
                val page = TypingTips.sentencePanel(false, local, mode, step, examples)
                page.note!!.first.contains("自己存的常用语仍能用") shouldBe true
                page.note!!.second.contains("Your own phrases still work") shouldBe true
                page.note!!.first.contains("优选") shouldBe local
                page.note!!.second.contains("ranking") shouldBe local
                page.note!!.first.contains("常用句提示") shouldBe (mode != EverydayMode.OFF)
                page.reply shouldBe null
                page.link shouldBe null
                page.rank shouldBe null
            }
        }
    }
    "Compact view omits repeated hints and keeps the action that fixes a conflict" {
        for (step in TypingTips.ReplyStep.entries) {
            val page = TypingTips.sentencePanel(true, true, EverydayMode.BOOK, step, false)
            val conflict = step == TypingTips.ReplyStep.COUNT
            page.note shouldBe null
            page.rank shouldBe null
            page.link shouldBe step.takeIf { conflict }
            (page.reply != null) shouldBe (conflict || step == TypingTips.ReplyStep.FLY || step == TypingTips.ReplyStep.STREETS)
        }
    }
    "Full view tells how to type and explains privacy only with ranking enabled" {
        for (local in listOf(false, true)) {
            val p = TypingTips.sentencePanel(true, local, EverydayMode.BOOK, TypingTips.ReplyStep.BOOK, true)
            p.reply!!.first.contains("wdzlx") shouldBe true
            p.reply!!.second.contains("wdzlx") shouldBe true
            (p.rank != null) shouldBe local
            if (local) {
                p.rank!!.first.contains("隐私") shouldBe true
                p.rank!!.second.contains("private") shouldBe true
            }
        }
    }
    "Turning off replies never asks users to change their street preference" {
        for (step in TypingTips.ReplyStep.entries) {
            val p = TypingTips.sentencePanel(true, false, EverydayMode.OFF, step, true)
            p shouldBe TypingTips.SentencePanel()
        }
    }
    "Compact spelling help keeps both languages short and explains Space" {
        val brief = TypingTips.spellingHelp(true, false)
        brief.first.contains("空格") shouldBe true
        brief.second.contains("Space") shouldBe true
        (brief.first.length < 20 && brief.second.length < 60) shouldBe true
        brief.first.contains("softwaree") shouldBe false
    }
    "An off switch never invites practice with live corrections in either mode" {
        for (examples in listOf(true, false)) {
            val off = TypingTips.spellingHelp(false, examples)
            off.first.contains("已关") shouldBe true
            off.second.contains("are off") shouldBe true
            off.first.contains("softwaree") shouldBe false
            off.second.contains("softwaree") shouldBe false
        }
    }
    "Expanded spelling help describes the visible choice and preserves the first" {
        val visible = TypingTips.spellingHelp(true, true)
        visible.first.contains("softwaree") shouldBe true
        visible.first.contains("第一项") shouldBe true
        visible.second.contains("softwaree") shouldBe true
        visible.second.contains("Space still picks") shouldBe true
    }
    "Common word priority is separate from spelling suggestions" {
        TypingTips.completionHelp(true).first.contains("靠前") shouldBe true
        TypingTips.completionHelp(false).first.contains("仍然") shouldBe true
        TypingTips.completionHelp(true).second.contains("sooner") shouldBe true
        TypingTips.completionHelp(false).second.contains("still pick") shouldBe true
    }
    "Spacing example reflects the switch without changing a preference" {
        for (enabled in listOf(false, true)) {
            val msg = TypingTips.spacingHelp(enabled)
            msg.first.contains("自己") shouldBe !enabled
            msg.second.contains("yourself") shouldBe !enabled
            msg.first.contains("good morning") shouldBe true
            msg.second.contains("good morning") shouldBe true
        }
    }
    "No selection uses the draft and trims only the outer spaces" {
        TypingTips.practiceText("  站点 ABC  123 ", 4, 4) shouldBe "站点 ABC  123"
        TypingTips.practiceText("  中文\nEnglish  ", -1, -1) shouldBe "中文\nEnglish"
        TypingTips.practiceText(" \n ", 0, 0) shouldBe null
    }
    "Practice actions accept forward and backward highlights" {
        for ((i, j) in listOf(2 to 7, 7 to 2)) {
            TypingTips.practiceText("备注 ABC 后文", i, j) shouldBe "ABC"
        }
    }
    "A blank or stale selection must not silently send the whole reply to an editor" {
        for ((i, j) in listOf(1 to 3, -1 to 3, 1 to 7, 5 to 5)) {
            TypingTips.practiceText("甲  乙", i, j) shouldBe null
        }
    }
    "Keep complete emoji and reject a cut through a surrogate pair" {
        TypingTips.practiceText("甲😀乙", 1, 3) shouldBe "😀"
        TypingTips.practiceText("甲😀乙", 3, 2) shouldBe null
        TypingTips.practiceText("甲😀乙", 1, 2) shouldBe null
    }
    "Practice return preserves independent Full and Simple destinations" {
        val panels = TypingPanels()
        panels.select(true, TypingArea.WORDS)
        panels.follow(true, TypingArea.ENGLISH)
        panels.select(false, TypingArea.STREETS)
        panels[true] shouldBe TypingArea.ENGLISH
        panels[false] shouldBe TypingArea.STREETS
        panels.back(true) shouldBe TypingArea.WORDS
        panels[false] shouldBe TypingArea.STREETS
    }
    "Undo clear restores exact line breaks and the original practice prompt once" {
        val undo = TypingTips.PracticeUndo()
        undo.beforeClear("  明天\nSend it 😀 ", "原题")
        undo.available("") shouldBe true
        undo.take("") shouldBe ("  明天\nSend it 😀 " to "原题")
        undo.take("") shouldBe null
    }
    "Editing a new practice draft discards the previous undo" {
        val undo = TypingTips.PracticeUndo()
        undo.beforeClear("earlier", "prompt")
        undo.available(" ") shouldBe false
        undo.take("") shouldBe null
    }
    "A second clear on an empty field preserves the pending undo" {
        val undo = TypingTips.PracticeUndo()
        undo.beforeClear("reply", "first")
        undo.beforeClear("", "second")
        undo.take("") shouldBe ("reply" to "first")
    }
    "A restore cannot overwrite a new draft even if a click was queued" {
        val undo = TypingTips.PracticeUndo()
        undo.beforeClear("text", "prompt")
        undo.take("new") shouldBe null
        undo.available("") shouldBe false
    }
    "Practice undo is local to each view and snapshots editable text" {
        val first = TypingTips.PracticeUndo()
        val other = TypingTips.PracticeUndo()
        val source = StringBuilder("原稿")
        first.beforeClear(source, "题目")
        source.clear()
        other.available("") shouldBe false
        first.take("") shouldBe ("原稿" to "题目")
    }
    "One Back closes a root topic without closing settings in either mode" {
        for (mode in listOf(true, false)) for (area in TypingArea.entries) {
            val panels = TypingPanels()
            panels.select(!mode, TypingArea.MIXED)
            panels.select(mode, area)
            panels.stepOut(mode) shouldBe TypingPanels.Step(area, false)
            panels[mode] shouldBe null
            panels.stepOut(mode) shouldBe null
            panels[!mode] shouldBe TypingArea.MIXED
        }
    }
    "Visible linked topics unwind by one heading then collapse the last one" {
        for (mode in listOf(true, false)) {
            val panels = TypingPanels()
            for (area in TypingArea.entries) panels.follow(mode, area)
            for (area in TypingArea.entries.dropLast(1).reversed()) {
                panels.stepOut(mode) shouldBe TypingPanels.Step(area, true)
                panels[mode] shouldBe area
            }
            panels.stepOut(mode) shouldBe TypingPanels.Step(TypingArea.WORDS, false)
            panels.snapshot(mode) shouldBe ""
        }
    }
    "Scrolled away headings and panels cannot capture the system back gesture" {
        for (mode in listOf(true, false)) for (h in listOf(true, false)) for (p in listOf(true, false)) {
            val panels = TypingPanels()
            panels.canStepOut(mode, h, p) shouldBe false
            panels.select(mode, TypingArea.ENGLISH)
            panels.canStepOut(mode, h, p) shouldBe (h || p)
            panels.canStepOut(!mode, h, p) shouldBe false
            panels.stepOut(mode)
            panels.canStepOut(mode, h, p) shouldBe false
        }
    }
    "Search and packs keep independent positions and consume them once" {
        val p = TypingPanels.ReturnPoints()
        p.packsFrom(1080, false)
        p.searchFrom(322)
        p.finishSearch() shouldBe 322
        p.finishSearch() shouldBe 0
        p.finishPacks() shouldBe 1080
        p.finishPacks() shouldBe 0
    }
    "Opening packs from search uses the original settings position after rotation" {
        val p = TypingPanels.ReturnPoints()
        p.searchFrom(879)
        p.packsFrom(213, true)
        p.finishSearch()
        val restored = TypingPanels.ReturnPoints(p.search, p.packs)
        restored.finishPacks() shouldBe 879
        restored.finishSearch() shouldBe 0
    }
    "Over-scroll and stale saved offsets are clamped" {
        val p = TypingPanels.ReturnPoints(-50, Int.MIN_VALUE)
        p.finishPacks() shouldBe 0
        p.finishSearch() shouldBe 0
        p.searchFrom(-99)
        p.packsFrom(-100, false)
        p.finishSearch() shouldBe 0
        p.finishPacks() shouldBe 0
    }
    "Compact preview only describes the active toolbar in both languages" {
        for (en in listOf(true, false)) for (full in listOf(true, false)) for (pin in ToolbarChoices.options) {
            val caption = TypingPanels.modeCaption(full, pin, en)
            val names = ToolbarChoices.tools(full, pin).joinToString(" · ") { ToolbarChoices.title(it, en) }
            caption.contains(if (en) "Tools" else "「工具」") shouldBe true
            if (full) caption.lines()[1] shouldBe names else {
                caption.lines().size shouldBe 1
                caption.contains(" · ") shouldBe false
                if (names.isNotEmpty()) caption.contains(names) shouldBe true
            }
            caption.contains("null") shouldBe false
        }
    }
    "Unknown buttons in the compact preview use the real toolbar fallback" {
        for (en in listOf(true, false)) for (full in listOf(true, false)) {
            TypingPanels.modeCaption(full, "outdated", en) shouldBe TypingPanels.modeCaption(full, null, en)
        }
    }
})
