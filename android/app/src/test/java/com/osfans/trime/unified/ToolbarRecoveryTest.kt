// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class ToolbarRecoveryTest : StringSpec({
    "A full layout can be redone after every move" {
        with(ToolbarChoices) {
            val d = ToolbarDraft(standard)
            d.useLayout(reply = true)
            val a = d.order
            d.shift(EMOJI, -1)
            val b = d.order
            d.undo()
            d.undo()
            d.order shouldBe standard
            d.redo()
            d.order shouldBe a
            d.redo()
            d.order shouldBe b
            d.canRedo() shouldBe false
        }
    }
    "No-op actions preserve redo and an actual edit branches" {
        val d = ToolbarDraft(emptyList())
        d.useLayout(false)
        d.undo()
        d.change(emptyList())
        d.shift(ToolbarChoices.EDIT, 1)
        d.canRedo() shouldBe true
        d.useLayout(true)
        val last = d.order
        d.redo()
        d.order shouldBe last
        d.canRedo() shouldBe false
    }
    "Undo and redo share the same 32 change limit" {
        val d = ToolbarDraft(emptyList())
        repeat(100) { d.useLayout(it % 2 == 0) }
        val end = d.order
        repeat(32) { d.undo() }
        d.canUndo() shouldBe false
        repeat(32) { d.redo() }
        d.canRedo() shouldBe false
        d.order shouldBe end
    }
    "Simple mode can undo any single tap including leaving the middle empty" {
        with(ToolbarChoices) {
            for (a in options) for (b in options) {
                val state = ToolbarRevert()
                val before = tools(false, a)
                val after = tools(false, b)
                state.remember(false, before, after)
                state.available(false, after) shouldBe (a != b)
                state.take(false, after) shouldBe if (a != b) before else null
                state.take(false, after) shouldBe null
            }
        }
    }
    "A stale change may not overwrite a newer preference" {
        with(ToolbarChoices) {
            val d = ToolbarRevert()
            d.remember(true, standard, emptyList())
            d.take(true, listOf(PHRASES)) shouldBe null
            d.available(true, emptyList()) shouldBe false
        }
    }
    "Switching modes keeps recovery separate" {
        with(ToolbarChoices) {
            val d = ToolbarRevert()
            d.remember(true, standard, emptyList())
            d.remember(false, listOf(CLIP), emptyList())
            d.take(false, emptyList()) shouldBe listOf(CLIP)
            d.take(true, emptyList()) shouldBe standard
        }
    }
    "Only the last saved layout can be restored, from a copy" {
        with(ToolbarChoices) {
            val d = ToolbarRevert()
            val mid = standard.toMutableList()
            d.remember(true, emptyList(), mid)
            d.remember(true, mid, listOf(EDIT))
            mid.clear()
            d.take(true, listOf(EDIT)) shouldBe standard
            d.available(true, standard) shouldBe false
        }
    }
    "No hidden shortcut, duplicate or multi-button Simple order can be saved" {
        with(ToolbarChoices) {
            for (value in listOf(standard, listOf(EDIT, EDIT), listOf("unknown"), listOf(DEFAULT))) {
                runCatching { ToolbarRevert().remember(false, emptyList(), value) }.isFailure shouldBe true
            }
        }
    }
    "Revert is exact for every valid full arrangement" {
        with(ToolbarChoices) {
            fun walk(row: List<String>): List<List<String>> =
                listOf(row) + options.drop(1).filterNot { it in row }.flatMap { walk(row + it) }
            val all = walk(emptyList())
            all.size shouldBe 65
            for (before in all) for (after in all) {
                val d = ToolbarRevert()
                d.remember(true, before, after)
                if (before != after) d.take(true, after) shouldBe before
                d.available(true, after) shouldBe false
            }
        }
    }
    "Help uses the real move gesture in both languages" {
        GuideTask.PIN.tipZh.contains("长按 ↑") shouldBe true
        GuideTask.PIN.tipEn.contains("Hold ↑") shouldBe true
    }
    "Undo and redo can be found by the words on the buttons" {
        for (q in listOf("重做按钮排序", "还原工具栏", "撤销工具栏改动", "redo toolbar", "undo toolbar")) {
            ProblemGuide.resolve(q) shouldBe GuideTask.PIN
        }
    }
    "Only enabled examples show the idiom spelling" {
        for (step in TypingTips.WordStep.entries) for (show in listOf(true, false)) {
            val (zh, en) = TypingTips.extraWord(step, show)
            for (s in listOf(zh, en)) s.contains("hshetz") shouldBe (show && step == TypingTips.WordStep.READY)
        }
    }
})
