// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.util.BitSet

class SpellingCaseTest : StringSpec({
    fun proposal(raw: String, terms: String = "", tidy: Boolean = true): DictationEditor.Draft {
        val joined = SpokenLetters.join(raw, terms)
        val draft = DictationEditor.draft(joined, VoicePhraseHints.suggest(joined, ""), terms, tidy)
        val result = draft.withLocalSpelling(raw)
        result.direct shouldBe draft.direct
        result.formatted shouldBe draft.formatted
        result.withAcceptedTerms(BitSet()) shouldBe draft.formatted
        return result
    }

    listOf(
        "中文品牌是 H U A W E I。" to "中文品牌是 Huawei。",
        "搜索 G O P R O 配件" to "搜索 GoPro 配件",
        "The app is D U O L I N G O." to "The app is Duolingo.",
        "看看 N U M P Y 的用法。" to "看看 NumPy 的用法。",
        "看看 D O U Y I N" to "看看 Douyin",
        "查一下 P C I E 接口" to "查一下 PCIe 接口",
        "英文缩写是 G Z I P" to "英文缩写是 GZIP",
        "输入 G O p R O" to "输入 GOpRO",
        "请全大写 G I T H U B" to "请全大写 GITHUB",
        "Keep I P H O N E all caps" to "Keep IPHONE all caps",
        "区分大小写的 G i T H U b" to "区分大小写的 GiTHUb",
        "请保留小写的 a p i" to "请保留小写的 api",
        "不分大小写的 a p i" to "不分大小写的 API",
        "I need a U S B cable" to "I need a USB cable",
        "the word A I D E" to "the word AIDE",
        "The word is A D D R." to "The word is ADDR.",
        "不必改写 GOPRO" to "不必改写 GOPRO",
        "输入 n u m p y" to "输入 numpy",
        "保留空格 D O U Y I N" to "保留空格 D O U Y I N",
    ).forEachIndexed { index, (raw, expected) ->
        "exact letter joins obey spelling and casing $index" {
            val value = SpokenLetters.join(raw)
            value shouldBe expected
            SpokenLetters.join(value) shouldBe value
        }
    }

    listOf(
        "品牌 A P P L E" to "品牌 Apple",
        "The brand is D E L L." to "The brand is Dell.",
        "The brand is L E G O." to "The brand is LEGO.",
        "英文单词 C A B L E。" to "英文单词 cable。",
        "The word S T O R M." to "The word storm.",
        "单词是 B U T T O N" to "单词是 button",
    ).forEachIndexed { index, (raw, result) ->
        "offer an exact spelling as a separate opt in $index" {
            val checked = proposal(raw)
            checked.caseSuggestion() shouldBe true
            val change = checked.suggestions().single()
            change.before.lowercase() shouldBe change.spelling.lowercase()
            checked.withAcceptedTerms(BitSet().apply { set(0) }) shouldBe result
            checked.withAcceptedTerms(BitSet()) shouldBe checked.formatted
            checked.withLocalSpelling(raw) shouldBe checked
        }
    }

    listOf(
        "只听到 A P P L E", "The word E P S O N.", "Find a hotel", "英文单词 H o T e L。",
        "The word is H O T E L and C A B L E.", "请输入字母表 A P P L E。",
        "密码的单词 H O T E L", "token brand A P P L E", "the word S T O R M.exe",
        "验证码 H O T E L", "保持原样 单词是 B U T T O N", "The word is G I T H U B.",
        "Keep the word H O T E L upper case.", "单词 H O T E L 的版本 3", "word: C,A,B,L,E",
        "spell the word W O R D_P", "品牌是 a p p l e", "use APPLE for the brand",
        "单词是 B U T T O N 的缩写", "The word H O T E L. " + "x".repeat(200),
    ).forEachIndexed { index, raw ->
        "skip ambiguous protected and mixed contexts $index" {
            proposal(raw).caseSuggestion() shouldBe false
        }
    }
    listOf("这个词的拼写是 C L O C K。", "The brand is A P P L E.", "The word is spelled C A B L E.",
        "帮我记一下 H O T E L 这个词。").forEachIndexed { index, raw ->
        "an exact local case choice skips the second recognizer before warmup $index" {
            val joined = SpokenLetters.join(raw)
            val draft = DictationEditor.draft(joined, null, "", true, false, true)
            val offer = draft.withLocalSpelling(raw)
            offer.caseSuggestion() shouldBe true
            draft.canReviewSpelling(raw, 64000) shouldBe false
            offer.withAcceptedTerms(BitSet()) shouldBe draft.formatted
            offer.direct shouldBe draft.direct
        }
    }

    "unrecognized or incomplete spellings can still use a separate reading" {
        for (raw in listOf("搜索 G R T H U B 的帮助。", "The word is spelled G I T H U B.", "产品是 D E E P S E K。")) {
            val draft = DictationEditor.draft(SpokenLetters.join(raw), null, "", true, false, true)
            draft.canReviewSpelling(raw, 64000) shouldBe true
            draft.canReviewSpelling(raw, 0) shouldBe false
        }
    }

    "manual terms and disabled cleanup always win" {
        val text = "The brand is D E L L."
        proposal(text, "DELL=custom").caseSuggestion() shouldBe false
        proposal(text, "custom=dell").caseSuggestion() shouldBe false
        proposal(text, tidy = false).caseSuggestion() shouldBe false
        val other = "搜索 G O P R O 配件"
        SpokenLetters.join(other, "GOPRO=自选品牌") shouldBe "搜索 GOPRO 配件"
    }
    "a spelling extracted from another transcript cannot edit this one" {
        val draft = DictationEditor.draft("产品是 APPLE", null, "", true)
        draft.withLocalSpelling("品牌是 A P P L E") shouldBe draft
        draft.withLocalSpelling("产品是 G R A P E") shouldBe draft
    }
    "names use exact ascii membership with no prefix or fuzzy matching" {
        SpokenForms.distinct("apple") shouldBe null
        SpokenForms.brand("apple") shouldBe "Apple"
        SpokenForms.distinct("gopro") shouldBe "GoPro"
        SpokenForms.brand("gopr") shouldBe null
        SpokenForms.brand("GoPro") shouldBe null
        SpokenForms.brand("gopró") shouldBe null
        SpokenForms.ordinary("button") shouldBe true
        SpokenForms.ordinary("") shouldBe false
        SpokenForms.ordinary("button".repeat(4)) shouldBe false
    }
})
