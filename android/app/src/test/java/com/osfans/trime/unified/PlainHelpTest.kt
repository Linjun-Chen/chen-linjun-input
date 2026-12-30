// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class PlainHelpTest : StringSpec({
    val dir = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
    val pairs = dir.resolve("assets/rime/lua/suishen_chat_initials.lua").readLines().filter { it.trim().startsWith("[\"") }
    "Every exact search offers two valid drafts and both can be found in help" {
        pairs.size shouldBe 93
        pairs.forEach {
            val fields = it.split('"')
            val row = ChatInitials.Example(fields[1], fields[3], fields[5])
            ChatInitials.pairFor("  " + row.code.uppercase() + " ") shouldBe row
            for (w in listOf(row.original, row.chat)) {
                ChatInitials.pairFor(w) shouldBe row
                ChatInitials.draft(w) shouldBe ChatInitials.Draft(w, row.code)
                HelpTopic.find("为什么打" + row.code + "先出来" + w) shouldBe HelpTopic.CHAT
                HelpTopic.find("Why does " + row.code + " show " + w + " first") shouldBe HelpTopic.CHAT
            }
        }
    }
    listOf("", "x", "谢", "x2", "#xx", "xxoo", "x x", "x\nx", "我想说谢谢", "a".repeat(200)).forEachIndexed { i, q ->
        "Do not guess a pair $i" { ChatInitials.pairFor(q) shouldBe null }
    }
    listOf("怎么添加名字", "怎么存我的名字", "怎么打出我的名字", "打不出这个名字", "我的名字写错了",
        "我想存一句话", "语音里名字听错了", "我叫mz 这是我的名字", "mz 名字", "MZ and my name", "怎么把名字加到词典", "为什么打mz先出来我的名字").forEachIndexed { i, q ->
        "Do not route personal requests to chat $i" { (HelpTopic.find(q) == HelpTopic.CHAT) shouldBe false }
    }
    listOf("老是要打同一句", "每次都得打同一句", "每次都要打同一句", "能不能少打几个字发整句", "我想用几个字母打一段话", "不想重复打同一句",
        "I keep typing the same thing", "I keep typing the same sentence", "type a few letters for a whole sentence", "I type the same reply every time").forEachIndexed { i, q ->
        "Repeated reply $i" { HelpTopic.find(q) shouldBe HelpTopic.PHRASE }
    }
    "Pick only prepares an editable reply" {
        val text = dir.resolve("java/com/osfans/trime/unified/UnifiedSettingsActivity.kt").readText()
        val pick = text.substringAfter("val picks = List(2)").substringBefore("fun refreshPicks")
        pick.contains("lookup.setText(word)") shouldBe true
        listOf("save(", ".edit(", "apply(", "commitText(", "setChatMode(").none { it in pick } shouldBe true
        text.contains("refreshPicks(query)") shouldBe true
    }
})
