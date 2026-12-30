// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class KeyboardSurfaceTest : StringSpec({
    "custom actions keep meaningful captions on one line" {
        KeyboardSurface.enter("  确认\n订单  ", true) shouldBe "确认 订单"
        KeyboardSurface.enter("Review\t  draft", false) shouldBe "Review draft"
    }
    "custom action controls cannot reverse the key cap" {
        KeyboardSurface.enter("A\u202eB\u2069", false) shouldBe "A B"
        KeyboardSurface.enter("核对\u0000表格", true) shouldBe "核对 表格"
    }
    "unreadable custom actions still have a name" {
        KeyboardSurface.enter(" \n ", true) shouldBe "操作"
        KeyboardSurface.enter("\t\u2066", false) shouldBe "Action"
    }
    "a full action name stays available before fitting it into the key" {
        val full = "Confirm and continue to review"
        KeyboardSurface.enter(full, true) shouldBe full
        KeyboardSurface.enter("提交并进入下一步", false) shouldBe "提交并进入下一步"
    }
    "an unfinished spelling never promises a send or a search" {
        for (schema in listOf("rime_ice", "double_pinyin_flypy", "melt_eng")) {
            KeyboardSurface.letterEnter("发送", true, true, false, schema) shouldBe "原文"
            KeyboardSurface.letterEnter("搜索", false, true, false, schema) shouldBe "Raw"
        }
    }
    "the editor action returns as soon as composing ends" {
        KeyboardSurface.letterEnter("搜索", true, false, false, "rime_ice") shouldBe "搜索"
        KeyboardSurface.letterEnter("下一步", false, false, false, "double_pinyin_flypy") shouldBe "下一步"
        KeyboardSurface.letterEnter("Enter", false, false, false, "melt_eng") shouldBe "↵"
    }
    "direct typing and third party layouts keep their own editor labels" {
        KeyboardSurface.letterEnter("发送", false, true, true, "rime_ice") shouldBe "Send"
        KeyboardSurface.letterEnter("确认", true, true, false, "other") shouldBe "确认"
    }
    "visibility is scoped to full Pinyin and Xiaohe" {
        for (schema in listOf("rime_ice", "double_pinyin_flypy")) {
            KeyboardSurface.showPreedit(false, schema, false, "ni hao") shouldBe false
            KeyboardSurface.showPreedit(true, schema, false, "ni hao") shouldBe true
            KeyboardSurface.showPreedit(false, schema, true, "ni hao") shouldBe true
        }
    }
    "the Pinyin setting never hides pending symbols or number codes" {
        for (pending in listOf("/", "/sm", "3.14", "，", "。", "、")) {
            KeyboardSurface.showPreedit(false, "rime_ice", false, pending) shouldBe true
        }
    }
    "English and unrelated schemes retain their composition" {
        for (schema in listOf("melt_eng", "other", "")) {
            KeyboardSurface.showPreedit(false, schema, false, "ni hao") shouldBe true
        }
    }
    "numerals form three columns with zero directly below eight" {
        val rows = KeyboardSurface.pad
        rows.map { it.size } shouldBe listOf(5, 5, 5, 5)
        rows.map { it[2] } shouldBe listOf("2", "5", "8", "0")
        rows.flatten().filter { it.singleOrNull()?.isDigit() == true }.joinToString("") shouldBe "1234567890"
    }
    "navigation backspace and return have distinct corners" {
        val keys = KeyboardSurface.pad
        keys.first().last() shouldBe "⌫"
        keys.last() shouldBe listOf("ABC", ".", "0", "␣", "↵")
        listOf("ABC", "⌫", "↵", "␣").forEach { key -> keys.flatten().count { it == key } shouldBe 1 }
    }
    "all original math and language symbols are reachable" {
        for (english in listOf(true, false)) {
            val symbols = KeyboardSurface.symbols(english)
            val available = (KeyboardSurface.pad.flatten() + KeyboardSurface.math.flatten() + symbols).toSet()
            val punctuation = if (english) ",?!'\"" else "，。、？！"
            for (ch in "²³√×÷±π≠()+-</:>≤.=≥@#%" + punctuation) {
                (ch.toString() in available) shouldBe true
            }
        }
    }
    "only the cap changes for localized editor actions" {
        KeyboardSurface.enter("Enter", true) shouldBe "↵"
        KeyboardSurface.enter("发送", true) shouldBe "发送"
        KeyboardSurface.enter("搜索", false) shouldBe "Search"
        KeyboardSurface.enter("完成", false) shouldBe "Done"
        KeyboardSurface.enter("My action", true) shouldBe "My action"
    }
    "literal Chinese marks insert exactly the glyph on the cap" {
        for (label in listOf("，", "。", "、")) {
            KeyboardSurface.literalMark(label, false) shouldBe label
            KeyboardSurface.literalMark(label, true) shouldBe null
        }
    }
    "English punctuation and numbers stay on the normal path" {
        for (label in listOf(",", ".", "/", "1", "？", "，。", "上标", "ABC", "")) {
            KeyboardSurface.literalMark(label, false) shouldBe null
        }
    }
    "asymmetric punctuation gets ink centering without changing letter baselines" {
        "，。、,.?!*".forEach { KeyboardSurface.optical(it.toString()) shouldBe true }
        listOf("q", "b", "English", "中文", "0", "中/英").forEach { KeyboardSurface.optical(it) shouldBe false }
    }
})
