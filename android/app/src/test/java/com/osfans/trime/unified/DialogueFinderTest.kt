// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class DialogueFinderTest : StringSpec({
    val src = sequenceOf("src/main","app/src/main").map(::File).first { it.isDirectory }.resolve("assets/rime")
    fun read(key: String) = src.resolve("lua/suishen_" + key + ".lua").bufferedReader().useLines { ChineseTermBook.read(it) }
    val messages = read("replies_keys")
    val words = read("whole_keys")
    val mixed = MixedWordBook.read(src.resolve("suishen_mixed_examples.tsv").readLines().asSequence())
    fun results(q: String) = mixed.search(q).withTerms(words.search(q) + messages.search(q), q)
    "A complete sentence is ahead of its longer variants" {
        results("晚点再联系").page(0).first().keys shouldBe "wdzlx"
    }
    "Recognize uppercase and letters separated by spaces" {
        messages.search("W Ｄ z L x").single().text shouldBe "晚点再联系"
    }
    "Explain abbreviations with each letter beside the Chinese character" {
        messages.search("wdzlx").single().steps() shouldBe "晚 w   点 d   再 z   联 l   系 x"
    }
    "Starting with two characters finds optional replies" {
        messages.search("晚点").any { it.text == "晚点再联系" } shouldBe true
    }
    "Searching the middle of a phrase works with multiple pages" {
        val items = results("联系")
        (items.pages > 1) shouldBe true
        val all = (0 until items.pages).flatMap { items.page(it) }
        all.size shouldBe items.total
        all.distinct() shouldBe all
        all.count { it.text == "晚点再联系" } shouldBe 1
    }
    "Dictionary terms remain available" {
        results("kdg").page(0).first().text shouldBe "快递柜"
    }
    "Mixed names remain available" {
        results("usbjk").page(0).any { it.text == "USB接口" } shouldBe true
    }
    "Numeric and partial codes never expand into replies" {
        listOf("12345","wdzl","wdzlx3","wd-zlx","w d z l x?","晚").forEach { messages.search(it).isEmpty() shouldBe true }
    }
    "A query matching several sources only lists a pair once" {
        val row = messages.search("wdzlx").single()
        mixed.search("wdzlx").withTerms(listOf(row,row),"wdzlx").page(0).count { it == row } shouldBe 1
    }
})
