// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class FragmentSearchTest : StringSpec({
    val dir = sequenceOf("src/main","app/src/main").map(::File).first { it.isDirectory }.resolve("assets/rime")
    fun book(kind: String) = dir.resolve("lua/suishen_" + kind + "_keys.lua").bufferedReader().useLines { ChineseTermBook.read(it) }
    val messages = book("replies")
    val words = book("whole")
    val mix = MixedWordBook.read(dir.resolve("suishen_mixed_examples.tsv").readLines().asSequence())
    fun find(q: String) = mix.search(q).withTerms(words.search(q) + messages.search(q), q)
    val sample = "晚点再联系"
    "A partial sentence is reachable without paging" {
        find("晚点 联系").page(0).any { it.text == sample && it.keys == "wdzlx" } shouldBe true
    }
    "Regular, repeated, wide spaces and tabs work" {
        for (q in listOf(" 晚点  联系  ", "晚点　联系", "晚点\t联系"))
            messages.search(q) shouldBe messages.search("晚点 联系")
    }
    "Fragments must be in order" {
        messages.search("联系 晚点").none { it.text == sample } shouldBe true
    }
    "Fragments cannot reuse characters" {
        messages.search("晚点 点联系").none { it.text == sample } shouldBe true
    }
    "Contiguous words keep exact priority" {
        find("快 递 柜").page(0).first().text shouldBe "快递柜"
        find("晚点 再联系").page(0).first().text shouldBe sample
    }
    "Three fragments with a skipped character work" {
        messages.search("晚 点 系").count { it.text == sample } shouldBe 1
    }
    "Initials with spaces keep their original meaning" {
        messages.search("Ｗ d z L x") shouldBe messages.search("wdzlx")
        messages.search("w d z") shouldBe emptyList()
    }
    "Two individual characters alone remain a literal query" {
        messages.search("晚 系") shouldBe messages.search("晚系")
    }
    "Never combine across terms in one bucket" {
        val tiny = ChineseTermBook.read(sequenceOf("""["ab"]="|cd=甲乙丙丁~甲乙戊己|","""))
        tiny.search("丙丁 戊己") shouldBe emptyList()
        tiny.search("甲乙 己").single().text shouldBe "甲乙戊己"
    }
    "Mixed and malformed input never turn into unrelated replies" {
        for (q in listOf("晚点 *联系", "晚点1 联系", "晚点 a", "晚点 联系 联系 联系 联系 联系", "  "))
            messages.search(q) shouldBe emptyList()
        find("地图 Google").page(0).any { it.text.contains("Google") } shouldBe true
    }
})
