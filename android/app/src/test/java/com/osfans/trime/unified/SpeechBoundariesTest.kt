// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.util.BitSet

class SpeechBoundariesTest : StringSpec({
    fun review(raw: String): DictationEditor.Draft {
        val source = SpokenLetters.join(raw)
        return DictationEditor.draft(source, VoicePhraseHints.suggest(source, ""), "", true, true, true)
            .withLocalSpelling(raw)
    }

    listOf(
        "请原样输入， A P I 和wifi。", "下载 C H A T gpt，原样保留。",
        "请保持原样， 嗯， 这个 A P I 的代号。", "拼写是 C A B L E， 请保留所有空格。",
        "请保留中间的空格，wifi和usb", "保留原样， 两个 apple 字母。",
        "Open G P T， keep the original spacing.", "Keep it as-is. Look up G O O G L E.",
        "The brand is spelled A-P-P-L-E, preserve spaces.", "Please keep spaces. A P I.",
    ).forEachIndexed { index, raw ->
        "verbatim spelling at either end protects both views $index" {
            DictationEditor.preserveOriginal(raw) shouldBe true
            val r = review(raw)
            r.raw shouldBe raw
            r.direct shouldBe raw
            r.formatted shouldBe raw
            r.suggestions().size shouldBe 0
        }
    }

    for (cue in listOf("账号", "帐号", "用户名", "口令", "密钥", "verification code", "username",
        "separate letters", "keep all spaces", "user name", "as-is", "one-time code", "don't join")) {
        "preserve literal segments for $cue" {
            for (s in listOf("I Q iyi", "U S B - C", "G P T", "H T M L", "APP LE", "E L E C T R O N",
                "M I crosoft", "A P I", "github", "C H A T gpt")) {
                val original = "$cue $s"
                SpokenLetters.join(original) shouldBe original
                review(original).spellingSuggestion shouldBe false
            }
        }
    }
    listOf("C P access.txt", "F O bar = 2", "A P id@example.org", "C H A T gpt-abc",
        "D N shard/file", "G P user_id", "S Q value + 4", "Q W E suffix-2",
        "A P I", "I Q iyi").forEachIndexed { i, phrase ->
        "preserve split identifiers or explicit boundaries $i" {
            val s = if (i < 8) "Find $phrase" else "Open $phrase with spaces."
            SpokenLetters.join(s) shouldBe s
            review(s).spellingSuggestion shouldBe false
        }
    }

    listOf(
        "品牌 I qiyi" to "iQIYI",
        "Find F iat." to "Fiat",
        "The brand is spelled A-P-P-L-E." to "Apple",
        "The brand is spelled B-E-A-R." to "Bear",
        "Spell A-P-P-L-E." to "apple",
    ).forEachIndexed { i, (raw, spelling) ->
        "use the exact case associated with the cue only after acceptance $i" {
            val r = review(raw)
            r.raw shouldBe raw
            r.direct shouldBe raw
            r.suggestions().single().spelling shouldBe spelling
            r.withAcceptedTerms(BitSet()) shouldBe r.formatted
            r.withAcceptedTerms(BitSet().apply { set(0) }).contains(spelling) shouldBe true
        }
    }

    "resolve only known blocks consistently" {
        for (raw in listOf("查找 C H A T gpt。", "查找 C H A T GPT。", "查找 CHAT GPT。")) {
            val result = SpokenLetters.join(raw)
            result shouldBe "查找 ChatGPT。"
            SpokenLetters.join(result) shouldBe result
        }
        for (raw in listOf("原样保留的文件是什么", "I have the original spacing in the file.",
            "我今天说的是保留空格的作用。")) {
            DictationEditor.preserveOriginal(raw) shouldBe false
        }
    }
})
