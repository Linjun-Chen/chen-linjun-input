// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class ChatDraftTest : StringSpec({
    for ((i, q) in listOf(
        Triple("SD", "收到", "sd"),
        Triple("xx", "谢谢", "xx"),
        Triple(" 学校 ", "学校", "xx"),
        Triple("谢谢", "谢谢", "xx"),
        Triple(" 每天", "每天", "mt"),
        Triple("MT ", "明天", "mt"),
        Triple("收到", "收到", "sd"),
        Triple("  明天  ", "明天", "mt"),
        Triple("xyz", "", "xyz"),
        Triple("s", "", "s"),
        Triple("wx", "", "wx"),
        Triple("xyz7", "", ""),
        Triple("m't", "", ""),
        Triple("我在路上啦！", "我在路上啦！", ""),
        Triple("去 Google 开会", "去 Google 开会", ""),
        Triple("   ", "", ""),
        Triple("123", "", ""),
        Triple("a".repeat(65), "", ""),
        Triple("你".repeat(129), "", ""),
        Triple("去\n医院", "", "")
    ).withIndex()) {
        "Draft preserves only the requested value $i" {
            ChatInitials.draft(q.first) shouldBe ChatInitials.Draft(q.second, q.third)
        }
    }
    for (q in listOf("我的常用字怎么排在最后", "常选的字老在后面", "常用的字排最后", "经常打的字排得很后", "常用字怎么排第一", "字总是排在后面能改吗")) {
        "Find learned words for $q" { HelpTopic.find(q) shouldBe HelpTopic.LEARN }
    }
    for (text in listOf("怎么让输入法记住我的回复", "帮我记下这条回复", "把这句回复留着")) {
        "Save reply from a plain question $text" { HelpTopic.find(text) shouldBe HelpTopic.PHRASE }
    }
    "Do not prefill invalid codes or commented lines" {
        for (q in listOf("#你好", "Jr2", "xyz7", "m't", "xx99", "t".repeat(65))) {
            ChatInitials.draft(q) shouldBe ChatInitials.Draft()
        }
    }
    "The same validation accepts every offered code and text" {
        for (q in listOf("d", "SD", "收到", "学校", "谢谢", "微信", "我在路上！", "t".repeat(64), "明".repeat(128))) {
            val d = ChatInitials.draft(q)
            (d.code.isNotBlank() || d.text.isNotBlank()) shouldBe true
            PhraseTools.problem(d.text.ifBlank { "测试" }, d.code, 10, null, emptyList()) shouldBe null
        }
    }
    "Keep the existing nonletter shortcut unchanged on edit" {
        PhraseTools.problem("测试", "xyz7", 10, null, emptyList()) shouldBe PhraseTools.Issue.CODE
        val old = PersonalPhrases.Entry("已保存", "x2", 10)
        PhraseTools.problem("已保存", "x2", 10, old, listOf(old)) shouldBe null
        PhraseTools.problem("新建", "x2", 10, null, emptyList()) shouldBe PhraseTools.Issue.CODE
    }
    "Every exact word is preserved regardless of the chat switch" {
        val dir = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
        val rows = dir.resolve("assets/rime/lua/suishen_chat_initials.lua").readLines().filter { it.trim().startsWith("[\"") }
        rows.size shouldBe 93
        rows.forEach {
            val fields = it.split('"')
            val (code, original, chat) = listOf(fields[1], fields[3], fields[5])
            ChatInitials.draft(code) shouldBe ChatInitials.Draft(chat, code)
            ChatInitials.draft(original) shouldBe ChatInitials.Draft(original, code)
            ChatInitials.draft(chat) shouldBe ChatInitials.Draft(chat, code)
        }
    }
})
