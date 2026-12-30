// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class LiteralSpaceTest : StringSpec({
    for ((answer, question) in listOf(
        HelpTopic.START to "刚装好还没用过输入法，第一步点什么",
        HelpTopic.START to "第一次打开输入法怎么办",
        HelpTopic.START to "随身输入刚安装",
        HelpTopic.START to "初次打开这个键盘",
        HelpTopic.START to "输入法安装后第一步",
        HelpTopic.LEARN to "怎样让常用的词排到最前",
        HelpTopic.LEARN to "常选的词总在后面",
        HelpTopic.LEARN to "常用词能排第一吗",
        HelpTopic.LEARN to "常打的字能靠前一些吗",
        HelpTopic.BOOK to "where can I see my saved dictionary",
        HelpTopic.BOOK to "show my saved words",
        HelpTopic.BOOK to "view my saved dictionary",
        HelpTopic.PHRASE to "让键盘记住一整句问候",
        HelpTopic.PHRASE to "记住一段话",
        HelpTopic.PHRASE to "保存一条问候",
        HelpTopic.PHRASE to "留着这一句问候",
        HelpTopic.CAPS to "怎样打出API",
        HelpTopic.CAPS to "pdf怎么输入",
        HelpTopic.CAPS to "我想输入大写USB",
        HelpTopic.CAPS to "CPU in Pinyin"
    )) {
        "Everyday help connects $question to $answer" {
            HelpTopic.find(question) shouldBe answer
        }
    }
    for (q in listOf("大写的apiary怎么打", "小写cpuz怎么输入", "怎么打pdfx", "怎么打myusb")) {
        "Avoid partial match for $q" {
            (HelpTopic.find(q) == HelpTopic.CAPS) shouldBe false
        }
    }
    "An empty list first offers the literal lowercase input" {
        val dir = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
        val rules = dir.resolve("assets/rime/lua/suishen_abbreviation.lua").readText()
        val branch = rules.substringAfter("if n == 0 then").substringBefore("local at =")
        branch.contains("page[1] = Candidate(\"suishen_literal\", 0, #word, word:lower()") shouldBe true
        branch.contains("n = 1") shouldBe true
    }
})
