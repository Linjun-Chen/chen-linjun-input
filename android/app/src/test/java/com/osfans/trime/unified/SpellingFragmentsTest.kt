// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.util.BitSet

class SpellingFragmentsTest : StringSpec({
    fun draft(raw: String, terms: String = "", tidy: Boolean = true): DictationEditor.Draft {
        val joined = SpokenLetters.join(raw, terms)
        return DictationEditor.draft(joined, VoicePhraseHints.suggest(joined, ""), terms, tidy, false, true)
    }

    listOf(
        "搜索 g oogle 软件" to "Google",
        "Open n vidia." to "NVIDIA",
        "Find n tfs." to "NTFS",
        "Download y a m aha." to "Yamaha",
        "Look up a dobe." to "Adobe",
        "拼写是 c-a-b-l-e。" to "cable",
        "The word is spelled B-u-t-t-o-n." to "button",
    ).forEachIndexed { index, (raw, name) ->
        "a split name only changes after a tap $index" {
            val plain = draft(raw)
            val review = plain.withLocalSpelling(raw)
            review.spellingSuggestion shouldBe true
            review.caseSuggestion() shouldBe false
            val change = review.suggestions().single()
            change.spelling shouldBe name
            change.before.replace(Regex("[\\p{Zs}\\t-]"), "").lowercase() shouldBe name.lowercase()
            review.direct shouldBe plain.direct
            review.formatted shouldBe plain.formatted
            review.withAcceptedTerms(BitSet()) shouldBe plain.formatted
            review.withAcceptedTerms(BitSet().apply { set(0) }).contains(name) shouldBe true
            review.withLocalSpelling(raw) shouldBe review
            plain.canReviewSpelling(raw, 64000) shouldBe false
        }
    }

    listOf(
        "I phone my friends.", "Open i phone.", "Look up i pad", "Find a long road.",
        "Find a hotel.", "Look up a word.", "Open g it hub.", "Locate n tf.", "n tfs",
        "拼写是 A-B-C-D", "Please keep spaces. Search g oogle", "Word: c-a-b-l-e.",
        "Spell c-a-b-l-e with hyphens", "Keep this as-is. Find n tfs", "原样搜索 g oogle",
        "搜索 g oogle.zip", "搜索 g oogle / 配置", "Open n tfs_2", "Search a dobe.com",
        "搜索 g oogle@host.invalid", "验证码 查找 g oogle", "三角形 拼写是 c-a-b-l-e。",
        "查找 g oogle 和查找 n tfs。", "拼写是 d-e-s-k 和查找 n tfs。", "Open n Tfs",
        "Find n tfs A", "Find n tfs on A", "Look into e pson" + "x".repeat(200),
        "Find n\ntfs", "短语 搜索 g oogle\n第二行", "拼写是 c-a-b-l-e.txt", "帐号密码 搜索 g oogle",
        "打开 g oogle -option", "Open a dobe, version 4", "搜索 g oogle 条目，保留空格",
        "搜索 g oogle。再拼写是 b-u-t-t-o-n。", "搜索 g oogle\u0301", "搜索 g oogleß",
    ).forEachIndexed { index, raw ->
        "reject incomplete, ambiguous or protected spans $index" {
            val plain = draft(raw)
            plain.withLocalSpelling(raw) shouldBe plain
        }
    }

    "do not change a stale draft or terms with a personal spelling" {
        val raw = "Look up a dobe."
        val plain = draft(raw)
        for (other in listOf("Look up a dober.", "Look at a dobe.", "Look up a dobe!", "Locate n tfs.")) {
            plain.withLocalSpelling(other) shouldBe plain
        }
        for (terms in listOf("Adobe=我的工具", "优选=Adobe", "a dobe=我的工具")) {
            val custom = draft(raw, terms)
            custom.withLocalSpelling(raw) shouldBe custom
        }
        val literal = draft(raw, tidy = false)
        literal.withLocalSpelling(raw) shouldBe literal
    }

    "short common words are boundaries even when unsuitable for spelling suggestions" {
        SpokenForms.keepSeparate("pad") shouldBe true
        SpokenForms.keepSeparate("phone") shouldBe true
        SpokenForms.ordinary("pad") shouldBe false
    }
})
