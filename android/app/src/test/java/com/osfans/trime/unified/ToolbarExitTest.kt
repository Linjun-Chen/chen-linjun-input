// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class ToolbarExitTest : StringSpec({
    "No warning until the order changes" {
        val d = ToolbarDraft(ToolbarChoices.standard)
        d.changed() shouldBe false
        d.change(ToolbarChoices.standard)
        d.changed() shouldBe false
    }
    "Undo to saved order clears the warning and redo restores it" {
        val d = ToolbarDraft(emptyList())
        d.useLayout(true)
        d.changed() shouldBe true
        d.undo()
        d.changed() shouldBe false
        d.redo()
        d.changed() shouldBe true
    }
    "Reordering alone is an edit even with all the same buttons" {
        val d = ToolbarDraft(ToolbarChoices.standard)
        d.shift(ToolbarChoices.CLIP, 1)
        d.changed() shouldBe true
        d.shift(ToolbarChoices.CLIP, -1)
        d.changed() shouldBe false
    }
    "Restore the saved layout after exhausting the undo stack" {
        val d = ToolbarDraft(emptyList())
        repeat(45) { d.useLayout(it % 2 == 0) }
        d.change(emptyList())
        d.canUndo() shouldBe true
        d.changed() shouldBe false
    }
    "Copy original layout on entry" {
        val list = ToolbarChoices.standard.toMutableList()
        val d = ToolbarDraft(list)
        list.clear()
        d.changed() shouldBe false
        d.order shouldBe ToolbarChoices.standard
    }
    "Show current and pending layouts in Chinese" {
        val d = ToolbarDraft(emptyList())
        d.useLayout(false)
        d.summary(false) shouldBe "当前  中间留空\n保存后  编辑  →  剪贴板"
        d.changed() shouldBe true
    }
    "An empty toolbar is a visible change" {
        val d = ToolbarDraft(listOf(ToolbarChoices.EDIT))
        d.change(emptyList())
        d.summary(true) shouldBe "Now  Edit\nAfter saving  No middle buttons"
        d.undo()
        d.summary(true) shouldBe "Now  Edit"
    }
    "Each Simple option explains its action and has a single selection mark" {
        for (en in listOf(false, true)) {
            val labels = ToolbarChoices.options.map { ToolbarChoices.pickLabel(it, true, en) }
            labels.map { it.substringAfter('\n') }.distinct().size shouldBe 5
            for (text in labels) {
                text.lines().size shouldBe 2
                text.count { it == '✓' } shouldBe 1
                text.contains("suishen_") shouldBe false
            }
        }
    }
    "Simple never checks an unselected option" {
        for (en in listOf(false, true)) for (id in ToolbarChoices.options) {
            val label = ToolbarChoices.pickLabel(id, false, en)
            label.substringBefore('\n') shouldBe ToolbarChoices.simpleTitle(id, en)
            label.contains("✓") shouldBe false
        }
    }
    "Unknown settings lead to Tools" {
        ToolbarChoices.useHint("old", true) shouldBe "Find buttons in Tools"
        ToolbarChoices.useHint(null, false) shouldBe "需要时点「工具」"
    }
    "Switching modes invalidates pending edits even when both are empty" {
        for (full in listOf(false, true)) {
            ToolbarChoices.canApply(full, !full, emptyList(), emptyList()) shouldBe false
            ToolbarChoices.canApply(full, full, emptyList(), emptyList()) shouldBe true
        }
    }
    "New choices cannot be overwritten by an older screen" {
        with(ToolbarChoices) {
            canApply(true, true, standard, standard.reversed()) shouldBe false
            canApply(false, false, listOf(EDIT), listOf(EMOJI)) shouldBe false
            canApply(false, false, listOf(EDIT), listOf(EDIT)) shouldBe true
        }
    }

    "Four buttons show where to find the rest in both languages" {
        with(ToolbarChoices) {
            val all = listOf(PHRASES, CLIP, EDIT, EMOJI)
            placement(all, 360, false).shown shouldBe all.take(3)
            placement(all, 360, false).note(false).contains("表情") shouldBe true
            placement(all, 360, true).note(true).contains("Emoji") shouldBe true
            placement(all, 480, false).note(false) shouldBe ""
            placement(all, 480, true).promote shouldBe null
        }
    }
    "Preview and button fitting agree for all orders, widths and languages" {
        with(ToolbarChoices) {
            fun visit(order: List<String>) {
                for (english in listOf(true, false)) for (width in 130..510) {
                    val fit = placement(order, width, english)
                    check(fit.shown == visible(order, width - 152, english))
                    check(fit.shown + fit.rest == order)
                    fit.promote?.let { key ->
                        check(key in fit.rest && first(order, key).first() == key)
                        check(placement(first(order, key), width, english).shown.firstOrNull() == key)
                    }
                }
                for (id in options.drop(1) - order.toSet()) visit(order + id)
            }
            visit(emptyList())
        }
    }
    "A hidden Full button can be promoted and undone without changing Simple" {
        with(ToolbarChoices) {
            val simple = tools(false, CLIP)
            val order = listOf(PHRASES, CLIP, EDIT, EMOJI)
            val draft = ToolbarDraft(order)
            val promote = requireNotNull(placement(order, 360, false).promote)
            draft.change(first(order, promote))
            draft.order.first() shouldBe EMOJI
            draft.undo()
            draft.order shouldBe order
            draft.redo()
            draft.order.first() shouldBe EMOJI
            simple shouldBe listOf(CLIP)
            placement(simple, 180, true).promote shouldBe null
            placement(emptyList(), 180, true).note(true) shouldBe ""
        }
    }
})
