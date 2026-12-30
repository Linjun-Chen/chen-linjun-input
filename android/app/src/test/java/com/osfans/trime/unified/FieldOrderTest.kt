// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class FieldOrderTest : StringSpec({
    val txt = InputType.TYPE_CLASS_TEXT
    val send = EditorInfo.IME_ACTION_SEND
    val short = txt or InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE
    val long = txt or InputType.TYPE_TEXT_VARIATION_LONG_MESSAGE
    val web = txt or InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT
    val auto = ChatInitials.AUTO
    val writing = ChatInitials.WRITING
    val chat = ChatInitials.CONVERSATION
    fun decide(mode: Int, type: Int, flags: Int) = ChatInitials.orderForEditor(mode, type, flags, true, false)
    val cases = listOf(
        Triple(txt, 0, writing), Triple(txt, send, chat), Triple(txt, 6, writing),
        Triple(short, 0, chat), Triple(short, send, chat), Triple(short, 1, chat),
        Triple(web, 0, writing), Triple(web, send, chat), Triple(long, send, writing),
        Triple(long, 0, writing), Triple(txt or InputType.TYPE_TEXT_FLAG_MULTI_LINE, 0, writing),
        Triple(txt, send or EditorInfo.IME_FLAG_NO_ENTER_ACTION, writing),
        Triple(short, send or EditorInfo.IME_FLAG_NO_ENTER_ACTION, chat),
        Triple(short, EditorInfo.IME_ACTION_SEARCH, 0), Triple(txt, EditorInfo.IME_ACTION_SEARCH, 0),
        Triple(txt, EditorInfo.IME_ACTION_GO, 0), Triple(txt, EditorInfo.IME_ACTION_NEXT, 0),
        Triple(txt, EditorInfo.IME_ACTION_PREVIOUS, 0), Triple(txt, 255, 0),
        Triple(txt or InputType.TYPE_TEXT_VARIATION_EMAIL_SUBJECT, send, 0),
        Triple(txt or InputType.TYPE_TEXT_VARIATION_PERSON_NAME, send, 0),
        Triple(txt or InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS, send, 0),
        Triple(txt or InputType.TYPE_TEXT_VARIATION_PHONETIC, 0, 0),
        Triple(txt, send or EditorInfo.IME_FLAG_FORCE_ASCII, 0)
    )
    for ((index, item) in cases.withIndex()) {
        "Select by field metadata $index" {
            val (type, flags, wanted) = item
            decide(auto, type, flags) shouldBe wanted
            decide(ChatInitials.OFF, type, flags) shouldBe 0
            decide(ChatInitials.ALWAYS, type, flags) shouldBe chat
            decide(-1, type, flags) shouldBe 0
            decide(3, type, flags) shouldBe 0
            for (mode in 0..2) {
                ChatInitials.orderForEditor(mode, type, flags, false, false) shouldBe 0
                ChatInitials.orderForEditor(mode, type, flags, true, true) shouldBe 0
                decide(mode, type, flags or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) shouldBe 0
            }
        }
    }
    val exclude = listOf(0, InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_DATETIME,
        txt or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, txt or InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
        txt or InputType.TYPE_TEXT_VARIATION_PASSWORD, txt or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
        txt or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD, txt or InputType.TYPE_TEXT_VARIATION_URI,
        txt or InputType.TYPE_TEXT_VARIATION_FILTER, short or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
    for ((i, type) in exclude.withIndex()) {
        "Never reorder a protected input $i" {
            for (mode in 0..2) for (action in 0..7) decide(mode, type, action) shouldBe 0
        }
    }
    val prompts = listOf("聊天和写作分开", "怎么都按聊天习惯", "写作和聊天", "GS 怎么出公司", "gs告诉", "hy 会议",
        "怎么让 xs 先出学生", "谁把行文里的 xx 换成谢谢了", "chat and writing", "separate chats", "only in chats", "use chat order everywhere")
    for ((i, q) in prompts.withIndex()) {
        "Find field order from ordinary words $i" { HelpTopic.find(q) shouldBe HelpTopic.CHAT }
    }
    "Do not steal voice or saved phrase questions" {
        for (q in listOf("语音输入时 xx 谢谢", "怎么添加 hy 会议", "gs公司常用语", "save xx 谢谢", "my shortcut for chat words first", "abcxx 学校")) {
            (HelpTopic.find(q) == HelpTopic.CHAT) shouldBe false
        }
    }
    "Old selections are preserved and reset is unambiguous" {
        ChatInitials.preference(false, false) shouldBe ChatInitials.OFF
        ChatInitials.preference(false, true) shouldBe ChatInitials.OFF
        ChatInitials.preference(true, false) shouldBe ChatInitials.ALWAYS
        ChatInitials.preference(true, true) shouldBe ChatInitials.AUTO
    }
    val dir = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
    "Every preview matches the field and no chat rows disappear" {
        var w = 0
        var c = 0
        var both = 0
        dir.resolve("assets/rime/lua/suishen_chat_initials.lua").readLines().filter { it.trim().startsWith("[\"") }.forEach {
            val entry = ChatInitials.lookup(it.split('"')[1]).single()
            val flag = it.substringBefore('}').substringAfterLast(", ").toInt()
            (flag in 1..3) shouldBe true
            if (flag != 2) w++
            if (flag != 1) c++
            if (flag == 3) both++
            ChatInitials.exampleWord(entry, 0) shouldBe entry.original
            ChatInitials.exampleWord(entry, chat) shouldBe if (flag == 1) entry.original else entry.chat
            ChatInitials.exampleWord(entry, writing) shouldBe if (flag == 2) entry.original else entry.chat
        }
        listOf(w, c, both) shouldBe listOf(33, 74, 14)
    }
    "Editor restart sets both Rime options, and resetting settings clears both choices" {
        val s = dir.resolve("java/com/osfans/trime/ime/core/TrimeInputMethodService.kt").readText()
        val logic = s.substringAfter("val initialOrder = ").substringBefore("val prefixHint = ")
        logic.contains("ChatInitials.orderForEditor(") shouldBe true
        listOf("getText", "commitText", "getExtractedText", "packageName").none { it in logic } shouldBe true
        for (v in listOf("chat", "writing")) s.contains("setRuntimeOption(\"_suishen_" + v + "_initials\", initialOrder ==") shouldBe true
        val pref = dir.resolve("java/com/osfans/trime/unified/InputOptions.kt").readText()
        pref.contains("getBoolean(\"chat_by_field\", false)") shouldBe true
        pref.contains("remove(\"chat_by_field\")") shouldBe true
    }
})
