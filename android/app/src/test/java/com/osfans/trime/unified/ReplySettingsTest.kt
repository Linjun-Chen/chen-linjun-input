// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class ReplySettingsTest : StringSpec({
    fun tip(
        mode: EverydayMode = EverydayMode.BOTH,
        street: Int = 0,
        sentences: Boolean = true,
        count: Int = 7,
        fly: Boolean = false,
        examples: Boolean = false,
    ) = TypingTips.replyHint(mode, street, sentences, count, fly, examples)

    "Simple and Full remember examples independently and keep every setting" {
        (TypingTips.exampleKey(true) == TypingTips.exampleKey(false)) shouldBe false
        listOf(true, false).forEach { full ->
            TypingTips.examples(full, null) shouldBe full
            TypingTips.examples(full, !full) shouldBe !full
        }
    }
    "Hiding examples leaves an actionable reply and keeps first choice" {
        listOf(true, false).forEach { examples ->
            val (zh, en) = tip(examples = examples)
            listOf(zh, en).forEach { s ->
                s.contains("wdzailx") shouldBe true
                s.contains("晚点再联系") shouldBe true
            }
        }
        tip(examples = true).second.contains("Space") shouldBe true
    }
    "Off wins over dependencies and never asks to change a setting" {
        val hint = tip(EverydayMode.OFF, 1, false, 9, true)
        hint.first.contains("已关闭") shouldBe true
        hint.second.contains("saved phrases") shouldBe true
    }
    "Reply tips identify the next conflicting switch in both languages" {
        listOf(1, 2).forEach { mode ->
            tip(street = mode).first.contains("地址优先") shouldBe true
            tip(street = mode).second.contains("street") shouldBe true
        }
        tip(sentences = false).second.contains("More sentence") shouldBe true
        listOf(5, 9).forEach { count ->
            tip(count = count).first.contains("候选栏") shouldBe true
            tip(count = count).second.contains("7 words") shouldBe true
        }
    }
    "Dictionary and Flypy never show a mixed spelling demo" {
        listOf(tip(EverydayMode.BOOK), tip(fly = true)).forEach { (zh, en) ->
            zh.contains("词典") shouldBe true
            en.contains("listed") shouldBe true
            zh.contains("wdzailx") shouldBe false
        }
    }
    "Plain language questions find replies without capturing saved phrases or streets" {
        listOf("整句怎么补拼", "打整句中间一个字打全", "也可以猜一句", "wdzailx", "spell out one syllable in a sentence", "Allow guesses")
            .forEach { ProblemGuide.resolve(it) shouldBe GuideTask.REPLIES }
        listOf("路名补拼", "保存自己的整句", "语音整句", "拼音", "save my own sentence with initials")
            .forEach { (ProblemGuide.resolve(it) == GuideTask.REPLIES) shouldBe false }
    }
    "Brand help shows all missing switches without duplicates" {
        val hint = requireNotNull(TypingTips.brandHint(true, false, false, true, false))
        hint.first.split("品牌与英文优先").size shouldBe 2
        hint.first.contains("小写输入中英混合词") shouldBe true
        hint.second.contains("Prioritize common English") shouldBe true
        TypingTips.brandHint(false, false, false, false, false) shouldBe null
        TypingTips.brandHint(true, true, true, true, true) shouldBe null
    }
    "Full examples show both spellings and Simple keeps the compact instruction in each language" {
        listOf(false, true).forEach { full ->
            listOf<Boolean?>(null, false, true).forEach { saved ->
                val visible = TypingTips.examples(full, saved)
                val pair = tip(examples = visible)
                listOf(pair.first, pair.second).forEach { text ->
                    text.contains("wandianzlx") shouldBe (saved ?: full)
                    text.contains("wdzailx") shouldBe true
                    text.contains("wdzlx") shouldBe true
                    text.contains("\n") shouldBe visible
                }
            }
        }
    }
    "Each preview links to exactly the first relevant setting or to practice" {
        for (mode in EverydayMode.entries) for (street in 0..2) for (on in listOf(true, false))
            for (count in listOf(5, 7, 9)) for (fly in listOf(true, false)) {
                val step = TypingTips.replyStep(mode, street, on, count, fly)
                val expected = when {
                    mode == EverydayMode.OFF -> "OFF"
                    !on -> "SENTENCES"
                    count != 7 -> "COUNT"
                    fly -> "FLY"
                    street != 0 -> "STREETS"
                    mode == EverydayMode.BOOK -> "BOOK"
                    else -> "TYPE"
                }
                step.name shouldBe expected
                val hint = tip(mode, street, on, count, fly, true)
                hint shouldBe TypingTips.replyHint(step, true)
                hint.first.contains("wandianzlx") shouldBe (expected == "TYPE")
                hint.second.contains("wandianzlx") shouldBe (expected == "TYPE")
            }
    }
    "Find the lesson in ordinary language and keep unrelated requests separate" {
        listOf("整句两个字打全", "wandianzlx", "整句补打两个字", "spell out two syllables in a sentence")
            .forEach { ProblemGuide.resolve(it) shouldBe GuideTask.REPLIES }
        listOf("保存自己的整句", "路名两个字打全", "语音整句补打两个字", "save my own sentence with initials")
            .forEach { (ProblemGuide.resolve(it) == GuideTask.REPLIES) shouldBe false }
    }
    "Listed replies give a short example even when guesses are disabled" {
        listOf(true, false).forEach { enabled ->
            val pair = tip(EverydayMode.BOOK, examples = enabled)
            listOf(pair.first, pair.second).forEach { text ->
                text.contains("wdzlx") shouldBe true
                text.contains("wdzailx") shouldBe false
                text.contains("wandianzlx") shouldBe false
            }
        }
    }
    "Street priority keeps the lesson and stops directing people to disable their address setting" {
        for (mode in listOf(EverydayMode.BOOK, EverydayMode.BOTH)) for (street in 1..2)
            for (examples in listOf(false, true)) {
                val step = TypingTips.replyStep(mode, street, true, 7, false)
                val panel = TypingTips.sentencePanel(true, false, mode, step, examples)
                panel.link shouldBe null
                panel.reply shouldBe tip(mode, street, examples = examples)
                val (zh, en) = requireNotNull(panel.reply)
                zh.contains("关掉") shouldBe false
                en.contains("Turn off") shouldBe false
                listOf(zh, en).forEach {
                    it.contains("wdzlx") shouldBe true
                    it.contains("wandianzailx") shouldBe examples
                }
            }
    }
    "With streets enabled show the actual missing step before the practice button" {
        for (mode in listOf(EverydayMode.BOOK, EverydayMode.BOTH)) for (street in 1..2) {
            TypingTips.replyStep(mode, street, false, 5, true) shouldBe TypingTips.ReplyStep.SENTENCES
            TypingTips.replyStep(mode, street, true, 5, true) shouldBe TypingTips.ReplyStep.COUNT
            TypingTips.replyStep(mode, street, true, 7, true) shouldBe TypingTips.ReplyStep.FLY
        }
    }
    "Examples explain three syllables in both modes and languages and respect explicit preferences" {
        for (mode in listOf(EverydayMode.BOOK, EverydayMode.BOTH)) for (full in listOf(false,true))
            for (pref in listOf<Boolean?>(null, true, false)) {
                val (zh, en) = tip(mode, examples = TypingTips.examples(full,pref))
                listOf(zh,en).forEach {
                    it.contains("wandianzailx") shouldBe (pref ?: full)
                    it.contains("晚点再联系") shouldBe true
                }
            }
    }
    "Find longer mixed spellings without sending address or dictation questions to replies" {
        listOf("整句三个字打全", "句子打全几个字", "wandianzailx", "spell out three syllables in a sentence")
            .forEach { ProblemGuide.resolve(it) shouldBe GuideTask.REPLIES }
        listOf("路名三个字打全", "语音整句三个字打全", "保存自己的句子打全几个字")
            .forEach { (ProblemGuide.resolve(it) == GuideTask.REPLIES) shouldBe false }
    }
    "Reply order is available only when the list can actually appear" {
        for (step in TypingTips.ReplyStep.entries) {
            TypingTips.replyOrderVisible(step) shouldBe (step.name in listOf("TYPE", "BOOK", "STREETS", "FLY"))
        }
    }
    "Compact and full guidance preserve first choice in Chinese and English" {
        for (early in listOf(false, true)) for (examples in listOf(false, true)) {
            val (zh, en) = TypingTips.replyOrderTip(early, examples)
            zh.contains("第二") shouldBe (examples && early)
            en.contains("third") shouldBe (examples && early)
            zh.contains("第七") shouldBe (examples && !early)
            en.contains("seventh") shouldBe (examples && !early)
            en.contains("first choice") shouldBe true
        }
    }
    "Reply order is searchable without misrouting streets and speech" {
        listOf("常用句太靠后", "让词典里的常用句靠前", "常用句放后面", "show listed replies earlier", "replies too far back")
            .forEach { ProblemGuide.resolve(it) shouldBe GuideTask.REPLIES }
        listOf("语音常用句靠前", "路名常用句靠前", "自己的简写常用句靠前")
            .forEach { (ProblemGuide.resolve(it) == GuideTask.REPLIES) shouldBe false }
    }
    "Xiaohe never shows a full Pinyin shortcut regardless of ordering or layout" {
        for (mode in listOf(EverydayMode.BOOK, EverydayMode.BOTH)) {
            val step = TypingTips.replyStep(mode, 0, true, 7, true)
            for (full in listOf(false, true)) for (preference in listOf<Boolean?>(null, true, false)) {
                val examples = TypingTips.examples(full, preference)
                val sample = TypingTips.replyHint(step, examples)
                for (front in listOf(true, false)) {
                    val order = TypingTips.replyOrderTip(front, examples, step)
                    listOf(sample.first, sample.second).forEach {
                        it.contains("wjdmzdlmxi") shouldBe examples
                        it.contains("wdzlx") shouldBe false
                    }
                    listOf(order.first, order.second).forEach {
                        it.contains("mtzsjiudj") shouldBe false
                        it.contains("wdzlx") shouldBe false
                    }
                    order.second.contains("first choice") shouldBe true
                }
            }
        }
    }
    "Full Pinyin shows the time spelling only with examples and early replies" {
        for (step in listOf(TypingTips.ReplyStep.TYPE, TypingTips.ReplyStep.BOOK, TypingTips.ReplyStep.STREETS))
            for (front in listOf(true, false)) for (examples in listOf(true, false)) {
                val pair = TypingTips.replyOrderTip(front, examples, step)
                listOf(pair.first, pair.second).forEach {
                    it.contains("mtzsjiudj") shouldBe (front && examples)
                    it.contains("wjdmzdlmxi") shouldBe false
                }
            }
    }
})
