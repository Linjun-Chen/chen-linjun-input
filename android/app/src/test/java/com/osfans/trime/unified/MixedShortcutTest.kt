// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class MixedShortcutTest : StringSpec({
    val first = mapOf('接' to 'j', '口' to 'k', '请' to 'q', '回' to 'h', '用' to 'y', '发' to 'f',
        '乐' to 'l', '器' to 'q', '文' to 'w', '档' to 'd', '路' to 'l', '号' to 'h')
    val mixed = MixedShortcut(emptySet())
    fun option(value: String, code: String = "") = mixed.keepEnglish(value, code, first, true, false)

    "Name starts with product letters" { option("USB 接口") shouldBe "usbjk" }
    "Code at the end" { option("请发 PDF") shouldBe "qfpdf" }
    "Letter sequence in the middle" { option("用 API 文档") shouldBe "yapiwd" }
    "Brand capitals survive in the word and lowercase in the shortcut" { option("GitHub 文档") shouldBe "githubwd" }
    "Multiple English runs" { option("请用 Google Drive") shouldBe "qygoogledrive" }
    "Use Chinese readings in context" { option("乐器 App") shouldBe "yqapp" }
    "Connector does not need a symbol key" { option("USB-C 接口") shouldBe "usbcjk" }
    "Conversational punctuation" { option("  请回 OK！ ") shouldBe "qhok" }
    "One letter gives no second button" { option("C接口") shouldBe null }
    "No extra choice without Chinese" { option("USB Drive") shouldBe null }
    "No extra choice without English" { option("接口") shouldBe null }
    "Typed input wins, including uppercase" { option("USB接口", "Thing") shouldBe null }
    "Cannot reuse a letter group that differs only by case" {
        MixedShortcut(setOf("USBjk")).keepEnglish("USB接口", "", first, true, false) shouldBe null
    }
    "Different codes remain available" {
        MixedShortcut(setOf("ujk")).keepEnglish("USB接口", "", first, true, false) shouldBe "usbjk"
    }
    "Do not infer while loading" { mixed.keepEnglish("USB接口", "", first, false, false) shouldBe null }
    "Private state blocks the suggestion even with a loaded table" {
        mixed.keepEnglish("USB接口", "", first, true, true) shouldBe null
    }
    "No code if character is unknown" { option("USB接头") shouldBe null }
    "Do not discard a model number" { option("USB3接口") shouldBe null }
    "No silent removal of emoji" { option("USB接口🔌") shouldBe null }
    "No URL" { option("请用 https://example.com") shouldBe null }
    "No email" { option("请回 a@example.com") shouldBe null }
    "No unsupported script" { option("请回 OKé") shouldBe null }
    "No pasted field separator" { option("USB\t接口") shouldBe null }
    "No hidden formatting" { option("USB\u200b接口") shouldBe null }
    "Length boundary" { option("abcdefghijklmn接口") shouldBe "abcdefghijklmnjk" }
    "No truncation" { option("abcdefghijklmno接口") shouldBe null }
    "Old recommendation still works" {
        val draft = WordPreview(emptyList())
        draft.letters("USB接口", "", first, true, false) shouldBe "ujk"
        draft.letters("USB接口", option("USB接口")!!, first, true, false) shouldBe "usbjk"
        draft.letters("USB接口", "", first, true, false) shouldBe "ujk"
    }
    "Default remains tap only when adding a reply" {
        PhraseTools.shortcut("", null) shouldBe ""
        val key = option("USB接口")!!
        PhraseTools.problem("USB接口", key, 10, null, emptyList()) shouldBe null
        val row = PersonalPhrases.Entry("USB接口", key, 10)
        ReplyPractice.lookup(listOf(row), "USBJK").lines shouldBe listOf("USB接口")
    }
})
