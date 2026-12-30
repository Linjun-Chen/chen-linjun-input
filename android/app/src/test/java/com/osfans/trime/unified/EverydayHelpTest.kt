// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class EverydayHelpTest : StringSpec({
    for (full in listOf(true, false)) for (fly in listOf(true, false)) for (english in listOf(true, false)) {
        "Show next step for full=$full fly=$fly english=$english" {
            val message = ShortcutGuide.next(full, fly, english, "wmsd")
            message.contains("wmsd") shouldBe (full || fly)
            message.contains(if (english) "full Pinyin" else "全拼") shouldBe full
            message.contains(if (english) "Flypy" else "小鹤双拼") shouldBe fly
            message.contains(if (english) "Where shortcuts appear" else "在哪种键盘显示简写") shouldBe (!full && !fly)
            ShortcutGuide.next(full, fly, english).contains("wmsd") shouldBe false
        }
    }
    for ((topic, query) in listOf(
        HelpTopic.START to "初次安装输入法",
        HelpTopic.BOOK to "怎么查看自己的词库",
        HelpTopic.ADD to "商店名没法输入",
        HelpTopic.LEARN to "人名能挪到第一吗",
        HelpTopic.PHRASE to "每次发地址都要打字",
        HelpTopic.PRACTICE to "想试试怎么存一句话",
        HelpTopic.FIX to "我说的名字被写成别的字",
        HelpTopic.FEEDBACK to "打字咔哒一声响",
        HelpTopic.HEIGHT to "怎么把键盘调大",
        HelpTopic.START to "help setting up a keyboard",
        HelpTopic.BOOK to "manage vocabulary",
        HelpTopic.ADD to "put a nickname in here",
        HelpTopic.LEARN to "make the word come before others",
        HelpTopic.PHRASE to "my message under three letters",
        HelpTopic.PRACTICE to "let me try a canned response",
        HelpTopic.FIX to "speech to text has the name incorrect",
        HelpTopic.FEEDBACK to "the keyboard is noisy",
        HelpTopic.HEIGHT to "this keyboard takes so much space",
    )) {
        "Common words route to $topic for $query" {
            HelpTopic.find(query) shouldBe topic
        }
    }
})
