// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class MixedPriorityTest : StringSpec({
    val root = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
    val rime = root.resolve("assets/rime")
    val lines = rime.resolve("suishen_mixed_examples.tsv").readLines()
    val book = MixedWordBook.read(lines.asSequence())
    val lua = rime.resolve("lua/suishen_bilingual_keys.lua").readText()
    val mixed = PackedMixedFixture.all
    "Three starter terms, no unnecessary pages" {
        book.search("").total shouldBe 3
        book.search("").pages shouldBe 1
    }
    "Search all pages with a visible count" {
        val matches = book.search("google")
        (matches.total > 4) shouldBe true
        val words = (0 until matches.pages).flatMap(matches::page).map { it.text }
        words.size shouldBe matches.total
        words.distinct().size shouldBe matches.total
        words.toSet() shouldBe lines.filter { it.substringBefore('\t').contains("Google") }.map { it.substringBefore('\t') }.toSet()
    }
    "Narrow a long list using Chinese then English" {
        book.find("地图  GooGle").first().text shouldBe "Google地图"
    }
    "Extra spaces and full width letters" {
        book.find(" Ｇｏｏｇｌｅ　地图 ").first().keys shouldBe "googledt"
    }
    "Find the middle of a shortcut as well" {
        val single = MixedWordBook.read(sequenceOf("示例App\twzls\t\t"))
        single.find("zl").single().text shouldBe "示例App"
    }
    "A new search starts from the top" {
        book.search("windows").page(2).isNotEmpty() shouldBe true
        book.search("手机App").page(0).first().text shouldBe "手机App"
    }
    "Missing or invalid pages are empty" {
        val r = book.search("桌面 Linux")
        r.page(-1).isEmpty() shouldBe true
        r.page(Int.MAX_VALUE).isEmpty() shouldBe true
        r.page(r.pages).isEmpty() shouldBe true
        book.search("没有这种混合术语").pages shouldBe 0
    }
    "Complete pages of four do not grow a blank extra page" {
        val eight = MixedWordBook.read((0..7).asSequence().map { "Test" + it + "\ttest" + ('a' + it) + "\t\t" })
        eight.search("test").pages shouldBe 2
        eight.search("test").page(1).size shouldBe 4
    }
    "Full width punctuation alone never shows all examples" {
        book.search("－").total shouldBe 0
    }
    "Preserve an exact key even after a broader search" {
        book.find("USB").size shouldBe 4
        book.find("ＵＳＢｊｋ").first().text shouldBe "USB接口"
    }
    "Device and app terms have a usable shortcut" {
        listOf("手机App", "VR眼镜", "GPU显卡", "MIUI系统", "微信小程序API").all {
            book.find(it).firstOrNull()?.text == it
        } shouldBe true
    }
    "Only ordinary editors with both options can opt in" {
        for (mask in 0..7) {
            val chosen = mask and 1 != 0
            val latin = mask and 2 != 0
            val mixed = mask and 4 != 0
            InputOptions.allowMixedFirst(chosen,latin,mixed) shouldBe (mask == 7)
        }
    }
    "No accidental enablement for the old filter or private fields" {
        listOf("_suishen_mixed_first", "_suishen_private", "_suishen_disable_mixed_exact", "_suishen_disable_latin_rank",
            "_suishen_disable_lexicon", "custom_phrase", "suishen_shortcut", "interchangeable(page[1], n)").all { it in lua } shouldBe true
    }
    "Do not pick one of the two spellings on the user's behalf" {
        mixed.any { it.key == "androidsj" && it.names == listOf("Android升级", "Android手机") } shouldBe true
        mixed.any { it.key == "excelgongzuob" && it.names == listOf("Excel工作簿", "Excel工作表") } shouldBe true
    }
    "IPA and other single tokens cannot trigger brand first" {
        val marks = mixed.filter { it.promote }.map { it.key }.toSet()
        marks.contains("googledt") shouldBe true
        marks.all { it.length >= 7 } shouldBe true
        marks.intersect(setOf("androidsj","excelgongzuob","usbjk","aizs","shoujiapp","github","xiaomishouji")).isEmpty() shouldBe true
    }
    "Whole Chinese part appears before a prefix even with many technical terms" {
        book.find("地图").first().text shouldBe "Google地图"
        book.find("接口").first().text shouldBe "USB接口"
        book.find("客服").first().text shouldBe "AI客服"
    }
    "The exact text still wins" {
        book.find("地图API").first().text shouldBe "地图API"
        book.find("地图API接口").first().text shouldBe "地图API接口"
        book.find("dtapi").first().text shouldBe "地图API"
    }
    "Equivalent names stay in source order, without duplicate hits" {
        val demo = MixedWordBook.read(sequenceOf("地图API接口\tdtapijk\t\t", "Foo地图\tfoodt\t\t", "地图API\tdtapi\t\t"))
        demo.find("地图").map { it.text } shouldBe listOf("Foo地图", "地图API", "地图API接口")
    }
    "Removing letters must not create a match across a gap" {
        val demo = MixedWordBook.read(sequenceOf("地图API接口\tdtapijk\t\t"))
        demo.search("地图接口").total shouldBe 0
        demo.search("地图 接口").total shouldBe 1
    }
    "The first result on the new page always exists" {
        for (key in listOf("地图","api","USB","google","app","系统","手机")) {
            val result = book.search(key)
            for (index in 0 until result.pages) result.page(index).isNotEmpty() shouldBe true
        }
    }
    "Nothing is written automatically" {
        listOf("commit_text", "io.open", "os.execute").none { it in lua } shouldBe true
    }
})
