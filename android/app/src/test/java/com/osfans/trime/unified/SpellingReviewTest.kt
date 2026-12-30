// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.util.BitSet

class SpellingReviewTest : StringSpec({
    val audioFrames = 4 * 16000
    val raw = "请介绍一下 D E E P S E K 的产品。"
    val heard = "请介绍一下 D E E P S E E K 的产品。"
    val joined = "请介绍一下 DEEPSEK 的产品。"
    fun checkProposal(a: String, b: String) = SpellingReview.compare(a, SpokenLetters.join(a), b)

    "a repeated letter from the audio is proposed but never written without confirmation" {
        val plain = DictationEditor.draft(joined, null, "", true, false, true)
        val checked = plain.withSpellingReview(raw, audioFrames, heard)
        checked.spellingSuggestion shouldBe true
        checked.direct shouldBe plain.direct
        checked.formatted shouldBe plain.formatted
        checked.suggestions().single().label() shouldBe "DEEPSEK → DeepSeek"
        checked.withAcceptedTerms(BitSet()) shouldBe plain.formatted
        checked.withAcceptedTerms(BitSet().apply { set(0) }) shouldBe "请介绍一下 DeepSeek 的产品。"
    }
    "the second reading can repair a single letter even if the first word is valid" {
        for (pair in listOf("R I V E", "D I V E", "D R I V V E", "D R O V E")) {
            val first = "The word is spelled $pair."
            val second = "The word is spelled D R I V E."
            checkProposal(first, second)?.spelling shouldBe "DRIVE"
        }
    }
    "a dictionary name can corroborate an otherwise unknown sequence" {
        checkProposal("搜索 G R T H U B 的最新版本。", "搜索 G I T H U B 的最新版本。")?.spelling shouldBe "GitHub"
        checkProposal("搜索 F I I F O X 的最新版本。", "搜索 F I I E F O X 的最新版本。") shouldBe null
    }
    "keep context, punctuation and unrelated speech exactly the same" {
        for (second in listOf(raw, "", heard.dropLast(1), heard.replace("介绍", "解释"),
            heard.replace("产品", "产品和服务"), heard.replace("E E K", "E B C D"), "DeepSeek",
            "请介绍一下 DeepSeek 的产品。", "请介绍一下 D E E P S E E K 的产品。 A B C D")) {
            checkProposal(raw, second) shouldBe null
        }
        SpellingReview.compare(raw, joined + "!", heard) shouldBe null
    }
    "no review for passwords, explicit casing, paths, numbers or multiple runs" {
        for (prefix in listOf("账号", "密码", "密钥", "路径", "选项", "原样", "保留空格", "字母表",
            "验证码", "三角形", "代码", "Q R S T ", "token ", "password ", "email ", "@", "v3 ", "x/y ")) {
            SpellingReview.eligible(prefix + raw, prefix + joined, audioFrames) shouldBe false
        }
    }
    "do not offer a different spelling when the user has a custom alias" {
        val mine = DictationEditor.draft(joined, null, "DEEPSEK=我的写法", true)
        mine.withSpellingReview(raw, audioFrames, heard).spellingSuggestion shouldBe false
        val other = DictationEditor.draft(joined, null, "DeepSeek=我的写法", true)
        other.withSpellingReview(raw, audioFrames, heard).spellingSuggestion shouldBe false
        DictationEditor.draft(joined, null, "", false).canReviewSpelling(raw, audioFrames) shouldBe false
    }
    "known complete names do not warm a recognizer whose answer would be discarded" {
        for (letters in listOf("G I T H U B", "J S O N", "H T M L", "D E E P S E E K", "G O O G L E")) {
            val speech = "搜索 $letters 的帮助。"
            val joinedName = SpokenLetters.join(speech)
            (joinedName != speech) shouldBe true
            SpellingReview.eligible(speech, joinedName, 64000) shouldBe false
        }
    }
    "an explicit spelling request can still review a complete name" {
        val speech = "The word is spelled G I T H U B."
        SpellingReview.eligible(speech, SpokenLetters.join(speech), 64000) shouldBe true
    }
    "unknown runs can be checked against a second reading" {
        for (letters in listOf("G R T H U B", "D E E P S E K")) {
            val speech = "搜索 $letters 的帮助。"
            SpellingReview.eligible(speech, SpokenLetters.join(speech), 64000) shouldBe true
        }
    }
    "normal prose is never re-decoded, and audio duration is bounded" {
        SpellingReview.eligible("Hello world", "Hello world", 16000) shouldBe false
        SpellingReview.eligible("A P I", "API", 16000) shouldBe false
        SpellingReview.eligible(raw, joined, 0) shouldBe false
        SpellingReview.eligible(raw, joined, 128000) shouldBe true
        SpellingReview.eligible(raw, joined, 128001) shouldBe false
        VoiceEngine.reviewSpelling(null, FloatArray(4)) { true } shouldBe ""
        VoiceEngine.reviewSpelling(java.io.File("missing"), FloatArray(4)) { false } shouldBe ""
    }
})
