// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class HelpTopicTest : StringSpec({
    "help routes ordinary questions about names and saving a reply" {
        HelpTopic.find("名字老是写错，怎么办？") shouldBe HelpTopic.FIX
        HelpTopic.find("上文") shouldBe HelpTopic.FIX
        HelpTopic.find("每次都要打同一句") shouldBe HelpTopic.PHRASE
        HelpTopic.find("怎么让词排在前面") shouldBe HelpTopic.LEARN
    }
    "position and key size stay separate from candidate text size" {
        HelpTopic.find("键盘太靠下") shouldBe HelpTopic.POSITION
        HelpTopic.find("按键太小") shouldBe HelpTopic.HEIGHT
        HelpTopic.find("选字看不清") shouldBe HelpTopic.FONT
    }
    "case and punctuation do not hide common tasks" {
        HelpTopic.find("  How do I SAVE a REPLY?  ") shouldBe HelpTopic.PHRASE
        HelpTopic.find("ONE-HANDED typing") shouldBe HelpTopic.POSITION
        HelpTopic.find("How do I get started?") shouldBe HelpTopic.START
        HelpTopic.find("Hide   PINYIN") shouldBe HelpTopic.PINYIN
    }
    "review settings outrank recording controls" {
        HelpTopic.find("长段听写先确认") shouldBe HelpTopic.REVIEW
        HelpTopic.find("按住空格说话") shouldBe HelpTopic.SHORT
        HelpTopic.find("不要自动暂停") shouldBe HelpTopic.LONG
    }
    "unrelated input and oversized queries get no suggested route" {
        listOf("", "  ", "。？", "听歌", "数字键盘", "same things", "dark chocolate", "name of a song", "识别二维码", "我的词典".repeat(32)).forEach {
            HelpTopic.find(it) shouldBe null
        }
    }
    "each route has two localized explanations and requires a tap" {
        val root = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
        val code = root.resolve("java/com/osfans/trime/unified/UnifiedSettingsActivity.kt").readText()
        HelpTopic.entries.forEach { topic ->
            topic.zh.isNotBlank() shouldBe true
            topic.en.isNotBlank() shouldBe true
            (code.contains(", HelpTopic." + topic.name + ") {") || code.contains(", HelpTopic." + topic.name + "),")) shouldBe true
        }
        val listener = "action(results, text, primary) {"
        code.contains(listener) shouldBe true
        val search = code.substringAfter("private fun searchPage()").substringBefore("private fun ")
        search.contains("SettingsSearch.find(index, query)") shouldBe true
        search.substringBefore(listener).contains("item.open()") shouldBe false
        search.substringAfter(listener).contains("item.open()") shouldBe true
        var taps = 0
        val item = Setting("Sample", "Test", "green blue") { taps++ }
        val index = listOf(item)
        SettingsSearch.find(index, "green yellow").items.isEmpty() shouldBe true
        val answer = SettingsSearch.find(index, "blue GREEN")
        taps shouldBe 0
        answer.items.single().open()
        taps shouldBe 1
    }
})
