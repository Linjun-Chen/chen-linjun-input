// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class DictationSpacingTest : StringSpec({
    fun draft(s: String, tidy: Boolean = true, spacing: Boolean = true) =
        DictationEditor.draft(s, VoicePhraseHints.suggest(s, ""), "", tidy, false, spacing)

    "A pause inside Chinese prose does not add a word break" {
        val source = "快到了， 我在车上。  今天冷吗？ 记得带伞 ！"
        val result = draft(source)
        result.raw shouldBe source
        result.formatted shouldBe "快到了，我在车上。今天冷吗？记得带伞！"
        draft(result.formatted).formatted shouldBe result.formatted
        draft(source, tidy = false).formatted shouldBe source
        draft(source, spacing = false).formatted shouldBe source
    }
    "Preserve English, formatting and deliberate breaks" {
        listOf(
            "Hello, world! Thanks.",
            "订好了， see you tomorrow!",
            "报价： 12.50 元。", "明天，\n  早点。", "列表：\t第一组。",
            "一、 文件夹。", "北京 上海。", "https://example.org/path?a=b",
            "保留原文， 不动。", "她说“快到了， 等我”。", "标签是 `a, b`， 不改。",
        ).forEach { draft(it).formatted shouldBe it }
    }
})
