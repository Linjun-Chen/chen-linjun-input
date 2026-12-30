// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class SpellingHelpTest : StringSpec({
    "plain typing questions lead to spelling" {
        listOf("英文老是打错", "多打一个字母", "我把字母打反了", "typo", "fix spelling", "missed a letter").forEach {
            HelpTopic.find(it) shouldBe HelpTopic.SPELL
        }
    }
    "dictation and settings questions keep their destinations" {
        HelpTopic.find("语音英文听错了") shouldBe HelpTopic.FIX
        HelpTopic.find("voice spelling") shouldBe HelpTopic.FIX
        HelpTopic.find("英文界面语言") shouldBe HelpTopic.LANG
        HelpTopic.find("拼音显示") shouldBe HelpTopic.PINYIN
    }
    "a reply shortcut has its own help route" {
        listOf("简写怎么设", "一句话怎么存", "回复简写", "reply shortcut", "save a reply").forEach {
            HelpTopic.find(it) shouldBe HelpTopic.PHRASE
        }
    }
    "uppercase letters pasted or typed are normalized only for new shortcuts" {
        PhraseTools.shortcut(" SDxx ", null) shouldBe "sdxx"
        PhraseTools.shortcut("TGI", "old") shouldBe "tgi"
        PhraseTools.shortcut("LEGACY", "LEGACY") shouldBe "LEGACY"
        PhraseTools.shortcut(" ", null) shouldBe ""
        PhraseTools.shortcut("ÄBC", null) shouldBe "ÄBC"
        PhraseTools.problem("ok", PhraseTools.shortcut("5XX", null), 10, null, emptyList()) shouldBe PhraseTools.Issue.CODE
    }
    "duplicate checks use the same spelling as the shortcut preview" {
        val existing = PersonalPhrases.Entry("ok", "tgi", 10)
        PhraseTools.problem("ok", PhraseTools.shortcut("TGI", null), 10, null, listOf(existing)) shouldBe PhraseTools.Issue.DUPLICATE
    }
    "typo lookup is opt out and does not write to the editor" {
        val root = sequenceOf("src/main","app/src/main").map(::File).first { it.isDirectory }
        val file = root.resolve("assets/rime/lua/suishen_typo.lua").readText()
        listOf("_suishen_disable_english_correction","ascii_mode","_suishen_private","user_phrase","user_entry","user_table","ctx.caret_pos").forEach {
            file.contains(it) shouldBe true
        }
        file.contains("commit_text") shouldBe false
        file.contains("io.write") shouldBe false
    }
})
