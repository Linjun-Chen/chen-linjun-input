// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class ChatInitialsTest : StringSpec({
    for (n in 0..31) {
        "Only enabled ordinary text without privacy flags $n" {
            ChatInitials.allowed(n and 1 != 0, n and 2 != 0, n and 4 != 0, n and 8 != 0, n and 16 != 0) shouldBe (n == 19)
        }
    }
    for ((answer, question) in listOf(
        HelpTopic.CHAT to "怎么让xx先出谢谢",
        HelpTopic.CHAT to "SD 收到",
        HelpTopic.CHAT to "MT为什么不是明天",
        HelpTopic.CHAT to "hd打好的",
        HelpTopic.CHAT to "关掉聊天简拼",
        HelpTopic.CHAT to "聊天常用词排前面",
        HelpTopic.CHAT to "turn off chat initials",
        HelpTopic.CHAT to "where is Chat words first",
        HelpTopic.CAPS to "怎样不用切键盘就能打大写",
        HelpTopic.CAPS to "how do I get uppercase letters in Chinese",
        HelpTopic.LEARN to "老是常用的词排最后面",
        HelpTopic.LEARN to "常用词老在后面"
    )) {
        "Open the right guide for $question" { HelpTopic.find(question) shouldBe answer }
    }
    for (q in listOf("谢谢xxy", "怎么添加谢谢xx", "语音把谢谢听成了xx", "我的常用语xx谢谢", "save a shortcut for chat initials", "dictation chat suggestions")) {
        "Do not redirect $q to conversation order" { (HelpTopic.find(q) == HelpTopic.CHAT) shouldBe false }
    }
    "Lookup previews three common keys and a response" {
        ChatInitials.lookup("").map { it.code } shouldBe listOf("xx", "sd", "mt", "hd")
        ChatInitials.lookup(" SD ").single().chat shouldBe "收到"
        ChatInitials.lookup("学校").single().chat shouldBe "谢谢"
        ChatInitials.lookup("明天").single().original shouldBe "每天"
    }
    "A lookup cannot create new pairs" {
        ChatInitials.lookup("xxa").size shouldBe 0
        ChatInitials.lookup("wx").size shouldBe 0
        ChatInitials.lookup("中".repeat(200)).size shouldBe 0
    }
    val dir = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
    "Every example uses the actual first and target in the keyboard rules" {
        val data = dir.resolve("assets/rime/lua/suishen_chat_initials.lua").readLines().filter { it.trim().startsWith("[\"") }
        data.size shouldBe 93
        val codes = data.map {
            val words = it.split('"')
            ChatInitials.lookup(words[1]).single() shouldBe ChatInitials.Example(words[1], words[3], words[5])
            words[1]
        }
        codes.distinct().size shouldBe 93
    }
    "Opt in only and resettable" {
        val options = dir.resolve("java/com/osfans/trime/unified/InputOptions.kt").readText()
        options.contains("getBoolean(\"chat_initials\", false)") shouldBe true
        options.contains("remove(\"chat_initials\")") shouldBe true
    }
})
