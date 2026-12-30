// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import com.osfans.trime.core.CandidateProto
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class PartialChoiceTest : StringSpec({
    val initials = mapOf('日' to 'r', '期' to 'q', '时' to 's', '间' to 'j', '地' to 'd', '铁' to 't', '星' to 'x', '手' to 's', '机' to 'j')
    val empty = emptyList<PersonalPhrases.Entry>()
    val retired = PersonalPhrases.Entry("日期", "rqa", 10)
    val first = CandidateProto("日期", "\u001fuser:10", "1")
    val partial = CandidateProto("日期", "\u001emore\u001e［ri qi］\u001fdictionary", "5")

    "Only the incomplete match needs a second pick" {
        first.needsAnotherPick shouldBe false
        partial.needsAnotherPick shouldBe true
        first.text shouldBe partial.text
        first.displayComment shouldBe ""
        partial.displayComment shouldBe "…"
    }
    "A decoration never changes the committed text, origin or key number" {
        partial.sourceLabel shouldBe "基础词库"
        partial.text shouldBe "日期"
        partial.label shouldBe "5"
        first.sourceLabel shouldBe "用户词 · 选过 10 次"
    }
    "A normal annotation and an ordinary ellipsis are not hidden cues" {
        for (note in listOf("", "…", "［ri qi］", "more", "\u001emore", "a\u001emore\u001e")) {
            val item = CandidateProto("词", note + "\u001fsentence", "2")
            item.needsAnotherPick shouldBe false
            item.displayComment shouldBe note
            item.sourceLabel shouldBe "组句模型"
        }
    }
    "The prompt works with source hints off" {
        val item = CandidateProto("你好", "\u001emore\u001e", "")
        item.needsAnotherPick shouldBe true
        item.displayComment shouldBe "…"
        item.sourceLabel shouldBe null
    }
    "All three entry points agree on reserved stems" {
        for ((text, code) in mapOf("日期" to "wrq", "时间" to "wsj", "手机" to "wsj", "地铁" to "wdt", "星期" to "wxq")) {
            PhraseTools.suggest(text, initials, emptySet()) shouldBe code
            WordPreview(empty).letters(text, "", initials, true, false) shouldBe code
            DraftShortcuts.prepare(text, empty, initials, false) shouldBe "$code $text"
        }
    }
    "Never take the letters of another saved shortcut" {
        val entries = listOf(PersonalPhrases.Entry("旧句", "WRQ", 10), PersonalPhrases.Entry("旧句二", "wrqa", 10))
        WordPreview(entries).letters("日期", "", initials, true, false) shouldBe "wrqb"
        DraftShortcuts.prepare("日期", entries, initials, false) shouldBe "wrqb 日期"
        entries.first().code shouldBe "WRQ"
    }
    "Importing an older keyboard backup never migrates a saved code" {
        val plain = "日期\trqa\t10\n"
        val restored = PersonalPhrases.parse(plain)
        WordPreview(restored).letters("日期","",initials,true,false) shouldBe "rqa"
        PersonalPhrases.formatted(restored) shouldBe plain
        PhraseTools.needsReview(restored.single(), emptySet()) shouldBe true
    }
    "Manual letters including historical spellings are respected" {
        val word = WordPreview(empty)
        for (code in listOf("rqa","wdt","mycode","rq")) word.letters("日期",code,initials,true,false) shouldBe code
        word.letters("日期","rqa",initials,true,true) shouldBe ""
    }
    "The review list distinguishes real abbreviations from old proposals" {
        PhraseTools.possibleTail("RQA","日期") shouldBe true
        PhraseTools.possibleTail("sja","手机") shouldBe true
        PhraseTools.possibleTail("tsa","TypeScript") shouldBe true
        for (key in listOf("SJA", "RQA", "DTA", "NLA")) PhraseTools.possibleTail(key.lowercase(),key) shouldBe false
        for (key in listOf("sjh", "rq", "myrq", "dtab", "wrq", "")) PhraseTools.possibleTail(key,"日期") shouldBe false
    }
    "The check is optional and does not touch custom groups" {
        PhraseTools.needsReview(retired, emptySet()) shouldBe true
        PhraseTools.needsReview(retired.copy(code="wrq"), emptySet()) shouldBe false
        PhraseTools.needsReview(retired.copy(code="wrq"), setOf("wrq")) shouldBe true
        DraftShortcuts.prepareWithStart("日期", empty, initials, false,"go") shouldBe "gorq 日期"
        DraftShortcuts.prepareWithStart("日期", empty, initials, true,"go") shouldBe null
    }
    "Changing one recommendation keeps a hand-chosen code and earlier replies available" {
        val set = setOf("rqa","wrq","wrqa")
        PhraseTools.suggest("日期",initials,set) shouldBe "wrqb"
        WordPreview(listOf(retired)).letters("日期","RQX",initials,true,false) shouldBe "rqx"
        retired.code shouldBe "rqa"
    }
    "Every reserved entry gets the same safe prefix but other initials are untouched" {
        for (code in listOf("rq","sj","dt","nl","xq","ts","rqzh","rqen")) {
            PhraseTools.suggestedStem(code) shouldBe "w$code"
        }
        listOf("rqx","rqa","sja","gdt","nm","abc").forEach { PhraseTools.suggestedStem(it) shouldBe it }
    }
})
