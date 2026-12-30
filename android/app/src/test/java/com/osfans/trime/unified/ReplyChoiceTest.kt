// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class ReplyChoiceTest : StringSpec({
    val reply = "收到，谢谢！"
    val other = "收到，晚上说"
    val approved = setOf(ReplyChoice.id(reply))
    val items = listOf(reply, other)
    val table = ChineseContinuation("".reader().buffered())

    "saving without approval shows no personal text" {
        ReplyChoice.select("收到", emptySet(), items) shouldBe emptyList()
    }
    "permission only covers the matching reply, even with the same head" {
        ReplyChoice.select("已收到", approved, items) shouldBe listOf(reply)
        ReplyChoice.select("收到", approved, listOf(other)) shouldBe emptyList()
        ReplyChoice.id(reply).length shouldBe 64
    }
    "preview and keyboard agree about the punctuation and remaining length" {
        for (s in listOf(reply, "我知道了", "我下午回去，谢谢", "一二三四五六七八九十甲乙丙丁", "这边我来处理一下")) {
            val (head, tail) = checkNotNull(ReplyChoice.preview(s))
            val allowed = ReplyChoice.select(head, setOf(ReplyChoice.id(s)), listOf(s))
            table.next(head, "", head, allowed, false) shouldBe listOf(tail)
            (head + tail) shouldBe s
        }
    }
    "sensitive unsupported and punctuation-only endings never get a switch" {
        for (s in listOf("收到！", "口令123", "这是密码", "你，好", "今晚OK", "回复", "收到，麻烦明天中午回复我", "一二三四五六七八九十甲乙丙丁戊")) {
            ReplyChoice.preview(s) shouldBe null
        }
    }
    "edited or deleted text loses consent even after reimport" {
        val changed = ReplyChoice.keepAfterEdit(approved, items, listOf(other))
        changed shouldBe emptySet()
        ReplyChoice.select("收到", changed, items) shouldBe emptyList()
    }
    "an unrelated edit preserves consent for unchanged text" {
        ReplyChoice.keepAfterEdit(approved, items, listOf(reply)) shouldBe approved
        ReplyChoice.keepAfterEdit(approved, listOf(reply, reply), listOf(reply)) shouldBe approved
    }
    "newest approved phrases come first and repeated shortcuts only appear once" {
        val a = approved + ReplyChoice.id(other)
        ReplyChoice.select("收到", a, listOf(reply, reply, other)) shouldBe listOf(other, reply)
    }
    "a punctuation or cursor boundary breaks the match" {
        ReplyChoice.select("收。到", approved, items) shouldBe emptyList()
        ReplyChoice.select("已收", approved, items) shouldBe emptyList()
    }
})
