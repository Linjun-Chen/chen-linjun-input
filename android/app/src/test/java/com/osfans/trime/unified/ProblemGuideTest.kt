// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class ProblemGuideTest : StringSpec({
    "Picker undo walks through reset reorder show and hide without changing the initial selection" {
        with(ToolbarChoices) {
            val start = standard.toMutableList()
            val edit = ToolbarDraft(start)
            edit.canUndo() shouldBe false
            edit.change(start)
            edit.undo()
            edit.canUndo() shouldBe false
            edit.change(select(edit.order, PHRASES, true))
            edit.change(first(edit.order, PHRASES))
            edit.change(select(edit.order, CLIP, false))
            edit.change(standard)
            edit.order shouldBe standard
            edit.undo()
            edit.order shouldBe listOf(PHRASES, EDIT, EMOJI)
            edit.undo()
            edit.order shouldBe listOf(PHRASES) + standard
            edit.undo()
            edit.order shouldBe standard + PHRASES
            edit.undo()
            edit.canUndo() shouldBe false
            edit.order shouldBe standard
            start shouldBe standard
        }
    }
    "Position labels match all orders and disappear with hidden buttons" {
        with(ToolbarChoices) {
            var n = 0
            fun visit(order: List<String>) {
                val draft = ToolbarDraft(order)
                for (id in options.drop(1)) {
                    for (en in listOf(true, false)) {
                        val prefix = if (id in order) (1 + order.indexOf(id)).toString() + " · " else ""
                        draft.line(id, en) shouldBe prefix + title(id, en)
                    }
                    if (id !in order) visit(order + id)
                }
                n++
            }
            visit(emptyList())
            n shouldBe 65
        }
    }
    "Picker snapshots have bounded history and never share a mutable list" {
        with(ToolbarChoices) {
            val source = mutableListOf(CLIP)
            val draft = ToolbarDraft(source)
            source.clear()
            draft.order shouldBe listOf(CLIP)
            draft.change(source)
            source.add(EDIT)
            draft.order shouldBe emptyList<String>()
            repeat(80) { draft.change(if (it % 2 == 0) standard else listOf(EDIT)) }
            var count = 0
            while (draft.canUndo()) { draft.undo(); count++ }
            count shouldBe 32
            for (word in listOf("撤销按钮排序", "工具栏改错了", "undo toolbar")) {
                ProblemGuide.resolve(word) shouldBe GuideTask.PIN
            }
        }
    }
    "Full restores the old pin and rejects stale or broken lists without touching Simple" {
        with(ToolbarChoices) {
            for (pin in options + "stale") {
                val before = tools(true, pin)
                for (bad in listOf(null, "", "v2/", "v1/unknown", "v1/,$CLIP", "v1/$CLIP,$CLIP")) {
                    restore(bad, pin) shouldBe before
                }
                restore(encode(emptyList()), pin) shouldBe emptyList<String>()
                restore(encode(standard), pin) shouldBe standard
                tools(false, pin) shouldBe listOfNotNull(sanitize(pin).takeIf { it.isNotEmpty() })
            }
        }
    }
    "All 65 toolbar orders round trip, fit as a stable prefix and never modify the old selection" {
        with(ToolbarChoices) {
            var total = 0
            fun checkOrder(order: List<String>) {
                total++
                val old = order.toList()
                restore(encode(order), EMOJI) shouldBe order
                for (en in listOf(true, false)) {
                    val preview = preview(order, en)
                    preview.isNotBlank() shouldBe true
                    for (id in options.drop(1)) preview.contains(title(id, en)) shouldBe (id in order)
                    for (space in -1..324) {
                        val shown = visible(order, space, en)
                        val used = shown.sumOf { width(it, en) }
                        check(used <= space.coerceAtLeast(0) && shown == order.take(shown.size))
                        if (shown.size < order.size) check(used + width(order[shown.size], en) > space)
                    }
                }
                for (id in options.drop(1)) {
                    if (id in order) {
                        first(order, id) shouldBe listOf(id) + (order - id)
                        select(order, id, false) shouldBe order - id
                        select(order, id, true) shouldBe order
                    } else {
                        first(order, id) shouldBe order
                        checkOrder(select(order, id, true))
                    }
                }
                order shouldBe old
            }
            checkOrder(emptyList())
            total shouldBe 65
        }
    }
    "Captions and beginner help show the actual selection in both languages" {
        with(ToolbarChoices) {
            for (en in listOf(false, true)) {
                val only = listOf(EDIT)
                val shown = title(EDIT, en)
                val absent = title(CLIP, en)
                val full = TypingPanels.modeCaption(true, CLIP, en, only)
                val guide = TypingPanels.modeHelp(true, null, CLIP, en, only)
                for (text in listOf(full, guide)) {
                    text.contains(shown) shouldBe true
                    text.contains(absent) shouldBe false
                }
                val blank = TypingPanels.modeCaption(true, CLIP, en, emptyList())
                blank.contains(absent) shouldBe false
                blank.contains(if (en) "Tools" else "工具") shouldBe true
                TypingPanels.modeCaption(false, CLIP, en, only) shouldBe TypingPanels.modeCaption(false, CLIP, en)
            }
        }
    }
    "Find toolbar order using a button name or an everyday phrase" {
        listOf("工具栏顺序", "隐藏表情按钮", "自选工具栏", "调整工具栏", "hide emoji button", "reorder toolbar",
            "customize toolbar").forEach { ProblemGuide.resolve(it) shouldBe GuideTask.PIN }
    }
    "Mode names and missing tools have a direct destination" {
        listOf("剪接模式", "精简模式", "按钮太多", "simple mode").forEach {
            ProblemGuide.resolve(it) shouldBe GuideTask.SIMPLE
        }
        listOf("完整模式", "切到完整模式", "怎么用完整模式", "剪贴板不见了", "找不到粘贴板",
            "编辑键去哪了", "表情按钮没了", "Full mode", "where is the clipboard", "edit button missing",
            "I can’t find the emoji button", "more toolbar buttons").forEach {
            ProblemGuide.resolve(it) shouldBe GuideTask.FULL
        }
        ProblemGuide.resolve("把剪贴板放在上面") shouldBe GuideTask.PIN
        listOf("完整地址", "full name", "full screen", "clipboard history", "editor", "编辑文档", "找不到剪贴板里的回复").forEach {
            (ProblemGuide.resolve(it) == GuideTask.FULL) shouldBe false
        }
        listOf("英文多按了一次", "英文重复字母", "英文多打了一个字母", "repeated letter", "extra letter").forEach {
            ProblemGuide.resolve(it) shouldBe GuideTask.SPELLING
        }
    }
    "Both languages use the same typing panel and the current label" {
        for ((task, area) in listOf(
            GuideTask.ENGLISH to TypingArea.ENGLISH, GuideTask.SPELLING to TypingArea.ENGLISH,
            GuideTask.BRAND to TypingArea.MIXED, GuideTask.STREET to TypingArea.STREETS,
            GuideTask.REPLIES to TypingArea.WORDS,
        )) {
            task.toZh.split(" → ").take(3) shouldBe listOf("键盘", "打字和选词", area.zh)
            task.toEn.split(" → ").take(3) shouldBe listOf("Keyboard", "Typing", area.en)
        }
        for (task in listOf(GuideTask.PUNCT, GuideTask.UNDO)) {
            task.toZh.split(" → ")[1] shouldBe "编辑和剪贴板"
            task.toEn.split(" → ")[1] shouldBe "Edit and paste"
        }
    }
    "Search supports everyday bilingual requests for a toolbar button" {
        listOf("把常用语放上面", "怎么把剪贴板放到键盘上", "固定按钮", "PIN PHRASES", "how can I unpin emoji")
            .forEach { ProblemGuide.resolve(it) shouldBe GuideTask.PIN }
        ProblemGuide.resolve("怎么关掉拼音显示") shouldBe GuideTask.PINYIN
        ProblemGuide.resolve("a pin for my phone") shouldBe null
        ProblemGuide.resolve("怎么备份常用语") shouldBe GuideTask.BACKUP
        ProblemGuide.resolve("帮我加个自定义短语") shouldBe GuideTask.WRITE
    }
    "Typing errors are not voice or completion requests" {
        listOf("英文打错了", "打英文少打一个字母", "英文拼错了怎么办", "english typos", "fix spelling")
            .forEach { ProblemGuide.resolve(it) shouldBe GuideTask.SPELLING }
        ProblemGuide.resolve("英文补全") shouldBe GuideTask.ENGLISH
        ProblemGuide.resolve("语音把英文听错了") shouldBe GuideTask.MISHEARD
        ProblemGuide.resolve("查拼音") shouldBe GuideTask.LOOKUP
    }
    "Simple and Full are independent with safe defaults" {
        val t = ToolbarChoices
        (t.key(true) == t.key(false)) shouldBe false
        t.tools(true, "stale") shouldBe t.standard
        t.tools(true, null) shouldBe t.standard
        t.tools(false, null) shouldBe emptyList()
        t.tools(false, "stale") shouldBe emptyList()
        t.tools(false, t.PHRASES) shouldBe listOf(t.PHRASES)
        t.tools(true, t.EDIT) shouldBe listOf(t.EDIT, t.CLIP, t.EMOJI)
        t.tools(true, t.PHRASES) shouldBe listOf(t.PHRASES) + t.standard
    }
    "Every width from folded to tablet keeps the leading action and never crowds taps" {
        val t = ToolbarChoices
        for (full in listOf(true, false)) for (en in listOf(false, true)) for (pin in t.options) {
            val all = t.tools(full, pin)
            all.distinct() shouldBe all
            if (pin.isNotEmpty()) all.first() shouldBe pin
            var previous = emptyList<String>()
            for (width in 0..960) {
                val shown = t.visible(full, pin, width, en)
                check(shown == all.take(shown.size) && shown.take(previous.size) == previous)
                check(shown.all { t.width(it, en) >= 48 && t.title(it, en).isNotBlank() })
                val used = shown.sumOf { t.width(it, en) }
                check(used <= width && (shown == all || used + t.width(all[shown.size], en) > width))
                previous = shown
            }
            previous shouldBe all
        }
    }
    "A narrow toolbar returns to its original arrangement after expansion" {
        val t = ToolbarChoices
        t.visible(true, t.PHRASES, 65, false) shouldBe listOf(t.PHRASES)
        t.visible(true, t.PHRASES, 65, true) shouldBe emptyList()
        t.visible(true, t.PHRASES, 128, false) shouldBe listOf(t.PHRASES, t.CLIP)
        t.visible(true, t.PHRASES, 300, false) shouldBe listOf(t.PHRASES) + t.standard
        t.visible(false, t.EDIT, 300, true) shouldBe listOf(t.EDIT)
        t.visible(true, t.PHRASES, 65, false) shouldBe listOf(t.PHRASES)
    }
    "A question about a lost shortcut can use different verb forms" {
        listOf("why did my shortcut disappear", "我的简写不见了", "the shortcut has gone", "my shortcuts stopped working")
            .forEach { ProblemGuide.resolve(it) shouldBe GuideTask.MISSING }
    }
    "Short queries can be complete when typed alone" {
        ProblemGuide.resolve("换手机") shouldBe GuideTask.BACKUP
        ProblemGuide.resolve("先确认") shouldBe GuideTask.REVIEW
        ProblemGuide.resolve("Left HAND!") shouldBe GuideTask.HAND
        ProblemGuide.resolve("批量导入") shouldBe GuideTask.IMPORT
        ProblemGuide.resolve("词频") shouldBe GuideTask.RANK
    }
    "Don't use a short keyword inside an unrelated search" {
        listOf("new phone case", "昨天换手机壳", "how do I clean a street", "mute an alarm", "the street is closed")
            .forEach { ProblemGuide.resolve(it) shouldBe null }
    }
    "The example has two selectable answers and starts over without a preference" {
        val base = listOf("你", "你到了请叫我。")
        SpaceExample.choices(false) shouldBe base
        SpaceExample.choices(true) shouldBe base.reversed()
        SpaceExample.choices(false) shouldBe base
    }
    "All guide cards have distinct searchable titles and bilingual instructions" {
        GuideTask.values().size shouldBe 29
        GuideTask.values().forEach {
            ProblemGuide.resolve(it.zh) shouldBe it
            ProblemGuide.resolve(it.en) shouldBe it
            listOf(it.toZh, it.toEn, it.tipZh, it.tipEn).all(String::isNotBlank) shouldBe true
        }
    }
    "Differentiate backup from deleting a draft and from bulk entry" {
        ProblemGuide.resolve("备份我存下的短语") shouldBe GuideTask.BACKUP
        ProblemGuide.resolve("how to undo") shouldBe GuideTask.UNDO
        ProblemGuide.resolve("import multiple replies") shouldBe GuideTask.IMPORT
    }
    "Distinguish fixing dictation from typing a new name" {
        ProblemGuide.resolve("语音把我名字写错") shouldBe GuideTask.MISHEARD
        ProblemGuide.resolve("帮我记住一个名字") shouldBe GuideTask.NAME
        ProblemGuide.resolve("怎么查一个词") shouldBe GuideTask.LOOKUP
    }
    "Normalize punctuation spaces width and case" {
        ProblemGuide.resolve("ＦＬＹＰＹ  SHoRtCuTS!") shouldBe GuideTask.PRIORITY
        ProblemGuide.resolve("请问，字 太 小？") shouldBe GuideTask.FONT
        ProblemGuide.resolve("One-handed typing") shouldBe GuideTask.HAND
    }
    "Unclear search queries still reach the general settings index" {
        listOf("", "   ", "？", "词典", "forest", "controller", "subnumbers", "dark chocolate", "字太小".repeat(40))
            .forEach { ProblemGuide.resolve(it) shouldBe null }
    }
    "A missing shortcut needs a check before reordering" {
        ProblemGuide.resolve("双拼简写不显示") shouldBe GuideTask.MISSING
        ProblemGuide.resolve("让双拼简写优先") shouldBe GuideTask.PRIORITY
        ProblemGuide.resolve("双拼简写没用") shouldBe GuideTask.MISSING
    }
    "Only permitted editors can request saved replies first" {
        for (mask in 0..127) {
            fun bit(n: Int) = mask and (1 shl n) != 0
            val v = ShortcutVisibility.forEditor(bit(0), bit(1), bit(2), bit(3), bit(4), bit(5))
            v.preferFly(bit(6)) shouldBe (mask and 111 == 97)
        }
    }
    "Personal phrase guidance reflects the two switches independently" {
        for (english in listOf(true, false)) for (full in listOf(true, false)) {
            ShortcutGuide.next(full, false, english, "xy", true) shouldBe ShortcutGuide.next(full, false, english, "xy")
            val tip = ShortcutGuide.next(full, true, english, "xy", true)
            tip.contains(if (english) "Flypy" else "小鹤双拼") shouldBe true
            tip.contains(if (english) "Space" else "空格") shouldBe true
            tip.contains(if (english) "full Pinyin" else "全拼") shouldBe full
        }
    }
    "Explain sentence suggestions using everyday language" {
        listOf("别猜整句", "想关闭整句联想", "只打几个字母能出一句话吗", "打字时提示常用句", "只用词典")
            .forEach { ProblemGuide.resolve(it) shouldBe GuideTask.REPLIES }
    }
    "English questions can open the same reply picker" {
        listOf("Can you guess sentences", "Dictionary only", "Suggest a sentence from initials")
            .forEach { ProblemGuide.resolve(it) shouldBe GuideTask.REPLIES }
    }
    "Do not hijack unrelated questions about initial letters" {
        listOf("save my own sentence with initials", "语音整句首字母", "路名首字母怎么打", "备份简写和整句", "initials", "dictionary")
            .forEach { (ProblemGuide.resolve(it) == GuideTask.REPLIES) shouldBe false }
    }
    "Keep the off choice when upgrading" {
        EverydayMode.from(false, true) shouldBe EverydayMode.OFF
        EverydayMode.from(false, false) shouldBe EverydayMode.OFF
    }
    "Dictionary alone suppresses only guesses" {
        EverydayMode.from(true, false) shouldBe EverydayMode.BOOK
        EverydayMode.BOOK.replies shouldBe true
        EverydayMode.BOOK.guess shouldBe false
    }
    "Both controls are consistent after reopening settings" {
        EverydayMode.entries.forEach { EverydayMode.from(it.replies, it.guess) shouldBe it }
        EverydayMode.from(true, true) shouldBe EverydayMode.BOTH
    }
})
