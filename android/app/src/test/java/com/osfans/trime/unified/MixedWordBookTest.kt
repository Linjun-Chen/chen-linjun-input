// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class MixedWordBookTest : StringSpec({
    val main = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
    val rime = main.resolve("assets/rime")
    val lines = rime.resolve("suishen_mixed_examples.tsv").readLines()
    val book = MixedWordBook.read(lines.asSequence())
    val words = PackedMixedFixture.all.filter { it.names.size == 1 }
        .groupBy({ it.key }, { it.names.single() })
    "No shared spelling can disagree" { words.values.all { it.toSet().size == 1 } shouldBe true }
    "Examples are present in the engine asset" {
        lines.all { row ->
            val fields = row.split('\t')
            fields.drop(1).all { it.isEmpty() || fields.first() in words[it].orEmpty() }
        } shouldBe true
    }
    "Quick examples do not overwhelm" { book.find("").map { it.text } shouldBe listOf("AI客服", "Google地图", "USB接口") }
    "Exact short code wins over prefixes" { book.find("AIkF").first().text shouldBe "AI客服" }
    "Accept pasted keyword with spaces" { book.find("  Google 地图 ").first().keys shouldBe "googledt" }
    "Accept hyphenated Wi-Fi" { book.find("Wi-Fi密码").first().keys shouldBe "wifimm" }
    "A reading can be searched too" { book.find("WWXBPCBJ").first().text shouldBe "微信PC版" }
    "Shared acronyms remain available in both Chinese modes" {
        listOf("rime_ice","double_pinyin_flypy").all { layout ->
            rime.resolve(layout + ".custom.yaml").readLines().count { it.trim() == "- lua_filter@*suishen_abbreviation" } == 1
        } shouldBe true
    }
    "Do not pretend to know an absent word" { book.find("不存在的混合例词").isEmpty() shouldBe true }
    "Xiaohe uses its own reading for USB" { book.find("USB接口").first().keysFor(true) shouldBe "usbjpkz" }
    "Both common ways of typing a template" { listOf("pptmub","pptmob","pptmuban","pptmobj").all { "PPT模板" in words[it].orEmpty() } shouldBe true }
    "Hundreds of products are not shown at once" { book.find("AI").size shouldBe 4 }
    "Fall back to letters when no full spelling is shown" { book.find("AI助手").first().keysFor(false) shouldBe "aizs" }
    "Do not silently accept duplicate keys" { runCatching { MixedWordBook.read(sequenceOf(lines[0],lines[0])) }.isFailure shouldBe true }
    "Do not accept a truncated row" { runCatching { MixedWordBook.read(sequenceOf("AI客服\taikf")) }.isFailure shouldBe true }
    "Only fixed letters are suitable for a hint" { runCatching { MixedWordBook.read(sequenceOf("AI客服\ta!\t\t")) }.isFailure shouldBe true }
    "No suggestions for just punctuation" { book.find("--").isEmpty() shouldBe true }
    "Stored shortcuts are protected from the acronym filter" {
        rime.resolve("lua/suishen_abbreviation.lua").readText().contains("suishen_shortcut") shouldBe true
    }

    val sample = "数据分析\tshu ju fen xi\t55\n重庆银行\tchong qing yin hang\t1\n银行\tyin hang\t2\n"
    fun lookup(query: String, rows: String = sample) = MoreWords.lookup(query, { true }) { rows.byteInputStream() }
    "See the reading without a second copy from the extension" {
        val match = lookup("数据 分析").words.single()
        match.spelling shouldBe "shu ju fen xi"
        match.row.full shouldBe "shujufenxi"
        match.row.keys shouldBe "sjfx"
        match.row.hanOnly shouldBe true
    }
    "Combine full syllables and initials in any position" {
        listOf("sjfx", "shujufx", "ＳＨＵ jfx", "shujfenx", "sjufenxi", "shujufenxi").all {
            lookup(it).words.single().row.text == "数据分析"
        } shouldBe true
    }
    "Do not complete a fragment or an extra syllable" {
        listOf("shujuf", "shujufex", "shujufxx", "数据", "shujfix", "shuju", "shujufenxx").all {
            lookup(it).words.isEmpty()
        } shouldBe true
    }
    "Use the pronunciation of the actual word" {
        lookup("chongqyhang").words.single().row.text shouldBe "重庆银行"
        lookup("zhongqyhang").words.isEmpty() shouldBe true
        lookup("yinhan").words.isEmpty() shouldBe true
        lookup("银行").words.single().row.keys shouldBe "yh"
        lookup("银行", "银行\tyin hang\n银行\tyin xing\n").words.map { it.spelling } shouldBe listOf("yin hang", "yin xing")
    }
    "Skip incomplete rows and invalid spellings" {
        val bad = "数据分析\tshu ju fen xi2\n数据分析\tshu  fen xi\n数据分析\tshu ju\n数据分析\tshu ju fen x-i\n数据分析\t\n"
        lookup("数据分析", bad).words.isEmpty() shouldBe true
        lookup("sjfx", bad).words.isEmpty() shouldBe true
        lookup("sjfx", bad + sample).words.size shouldBe 1
    }
    "Unusable queries never open an asset" {
        listOf("", "银", "yh", "银行abc", "foo@example.com", "https://example.org", "a\nbc", "abc7", "a".repeat(41),
            " ".repeat(129) + "sjfx", "辞".repeat(13)).forEach { query ->
            MoreWords.lookup(query, { true }) { error("unexpected open") }.words.isEmpty() shouldBe true
        }
    }
    "Release the stream when the query is replaced" {
        var checks = 0
        var closed = false
        val input = object : java.io.ByteArrayInputStream(sample.repeat(1024).toByteArray()) {
            override fun close() { closed = true; super.close() }
        }
        val cancelled = runCatching { MoreWords.lookup("sjfx", { ++checks < 3 }) { input } }.exceptionOrNull()
        (cancelled is java.util.concurrent.CancellationException) shouldBe true
        closed shouldBe true
    }
    "Only offer another page if it exists" {
        fun rows(n: Int) = (0 until n).joinToString("\n") { "测试" + ('一' + it) + "\tce shi yi\t1" }
        lookup("csy", rows(24)).truncated shouldBe false
        val crowd = lookup("csy", rows(25))
        crowd.truncated shouldBe true
        crowd.words.size shouldBe 24
        MixedWordBook.Results(crowd.words.map { it.row }).page(5).size shouldBe 4
        MixedWordBook.Results(crowd.words.map { it.row }).page(6).isEmpty() shouldBe true
    }
    "Compare the existing search and explicit lookup using bundled words" {
        fun terms(name: String) = rime.resolve("lua/suishen_" + name + "_keys.lua").bufferedReader().useLines { ChineseTermBook.read(it) }
        val han = terms("whole")
        val replies = terms("replies")
        val fixtures = listOf("数据分析 shu ju fen xi", "购物中心 gou wu zhong xin", "医疗保险 yi liao bao xian",
            "机场大巴 ji chang da ba", "食品安全 shi pin an quan", "量子力学 liang zi li xue",
            "办公用品 ban gong yong pin", "高速公路 gao su gong lu", "水到渠成 shui dao qu cheng",
            "物理实验 wu li shi yan", "天气预报 tian qi yu bao", "参考资料 can kao zi liao")
        val before = IntArray(4)
        val after = IntArray(4)
        val both = IntArray(4)
        for (example in fixtures) {
            val target = example.substringBefore(' ')
            val units = example.substringAfter(' ').split(' ')
            val initials = units.joinToString("") { it.take(1) }
            val mixed = units.take(2).joinToString("") + initials.takeLast(2)
            listOf(target, initials, mixed, units.joinToString("")).forEachIndexed { index, query ->
                val original = book.search(query).withTerms(han.search(query) + replies.search(query), query)
                val first = original.page(0).any { it.text == target }
                val deep = MoreWords.lookup(query, { true }) { main.resolve("assets").resolve(it).inputStream() }
                val next = deep.words.take(4).any { it.row.text == target && it.spelling == example.substringAfter(' ') }
                if (first) before[index]++
                if (next) after[index]++
                if (first || next) both[index]++
                if (index != 1) next shouldBe true
            }
        }
        println("FINDER first=" + before.joinToString(",") + " extended=" + after.joinToString(",") + " either=" + both.joinToString(","))
        (both.sum() > before.sum()) shouldBe true
    }
    "Consult all bundled term books with readings once, everyday words first" {
        val opened = mutableListOf<String>()
        MoreWords.lookup("查找", { true }) { path ->
            opened += path
            "".byteInputStream()
        }
        val bundled = rime.resolve("cn_dicts").listFiles()!!.filter {
            it.name.startsWith("suishen_") && it.name.endsWith(".dict.yaml")
        }.map { it.name }.sorted()
        opened shouldBe (listOf("base.dict.yaml", "ext.dict.yaml") + bundled).map { "rime/cn_dicts/" + it }
        opened.distinct().size shouldBe 71
    }
    "Search late sources without hiding an earlier answer or duplicating its reading" {
        var reads = 0
        val answers = MoreWords.lookup("yinhang", { true }) {
            reads++
            (if (reads == 71) "银行\tyin hang\t1\n银航\tyin hang\t1\n" else "银行\tyin hang\t2\n").byteInputStream()
        }
        answers.words.map { it.row.text } shouldBe listOf("银行", "银航")
        reads shouldBe 71
    }
    "Cancel between dictionaries without opening the next one" {
        var reads = 0
        val outcome = runCatching {
            MoreWords.lookup("查找", { reads < 3 }) {
                reads++
                "".byteInputStream()
            }
        }
        (outcome.exceptionOrNull() is java.util.concurrent.CancellationException) shouldBe true
        reads shouldBe 3
    }
    fun consult(raw: String, rows: String = sample): List<MoreWords.Hit> =
        MoreWords.explore(raw, { true }) { rows.byteInputStream() }.words
    val segments = "照片\tzhao pian\t1\n备份\tbei fen\t1\n"
    "Known characters and initials work at either end or in the middle" {
        listOf("数据fx", "sj分析", "s据f析", "数j分x", "S J 分析", "数　据Ｆｘ").forEach {
            consult(it).single().row.text shouldBe "数据分析"
        }
    }
    "Preserve the supplied character even with homophones" {
        val rows = sample + "树据分析\tshu ju fen xi\t1\n"
        consult("数据fx", rows).single().row.text shouldBe "数据分析"
        consult("书据fx", rows).isEmpty() shouldBe true
    }
    "Honor the dictionary pronunciation in a partial name" {
        consult("c庆yh").single().spelling shouldBe "chong qing yin hang"
        consult("z庆yh").isEmpty() shouldBe true
        consult("重庆yx").isEmpty() shouldBe true
    }
    "No partial syllable or stray letter inside the initials pattern" {
        // fen is a complete syllable. fe is not a complete reading for 分.
        consult("数据fenx").single().row.text shouldBe "数据分析"
        listOf("数据fex", "数jfxs", "s据", "数据f", "sjf分").forEach { consult(it).isEmpty() shouldBe true }
    }
    "Closed and invalid input never opens a dictionary" {
        listOf("数", "数x", "数据@fx", "数fx1", "数据\nfx", "数" + "f".repeat(12), " ".repeat(129) + "数据fx").forEach {
            MoreWords.canExplore(it) shouldBe false
            MoreWords.explore(it, { true }) { error("opened") }.words.isEmpty() shouldBe true
        }
        runCatching { MoreWords.explore("数据fx", { false }) { error("opened") } }
            .exceptionOrNull().let { it is java.util.concurrent.CancellationException } shouldBe true
    }
    "Separate a new term into two exact entries and preserve both readings" {
        val result = consult("照片备份", segments).single()
        result.split shouldBe 2
        result.row.keys shouldBe "zpbf"
        result.row.full shouldBe "zhaopianbeifen"
        result.spelling shouldBe "zhao pian bei fen"
        lookup("照片备份", segments).words.isEmpty() shouldBe true
    }
    "Prefer a whole word even when found late" {
        var n = 0
        val result = MoreWords.explore("照片备份", { true }) {
            (if (++n == 71) "照片备份\tzhao pian bei fen\t1\n" else segments).byteInputStream()
        }
        result.words.single().split shouldBe 0
        n shouldBe 71
    }
    "Never combine an ambiguous piece" {
        consult("照片备份", segments + "照片\tzhao pian\n").single().split shouldBe 2
        consult("照片备份", segments + "照片\tzhao pin\n").isEmpty() shouldBe true
    }
    "Reject single characters, unknown pieces and inferred initials" {
        consult("照片备份", "照\tzhao\n片备份\tpian bei fen\n").isEmpty() shouldBe true
        consult("照片备份", "照片\tzhao pian\n").isEmpty() shouldBe true
        consult("照片bf", segments).isEmpty() shouldBe true
        consult("zpbf", segments).isEmpty() shouldBe true
    }
    "Two possible cuts must give the same reading" {
        val words = "旅行\tlv xing\n旅行社\tlv xing she\n社服务\tshe fu wu\n服务\tfu wu\n"
        consult("旅行社服务", words).single().spelling shouldBe "lv xing she fu wu"
        consult("旅行社服务", words.replace("lv xing she", "lv hang she")).isEmpty() shouldBe true
    }
    "Do not confuse malformed or mixed words with valid readings" {
        val bad = "数据分析\tshu  fen xi\n数据分析\tshu ju fen\n数据分析\tshu ju fen xi3\n数据分析\tshu ju fen xi wu\n数据FX\tshu ju fen xi\n"
        consult("数据fx", bad).isEmpty() shouldBe true
        consult("照片备份", segments.replace("bei fen", "bei fe2")).isEmpty() shouldBe true
    }
    "Do not join two pieces across a gap" {
        consult("照片正在备份", segments).isEmpty() shouldBe true
        consult("照片照片", segments).single().split shouldBe 2
    }
    "Retain the original order for ordinary queries" {
        listOf("银行", "重庆银行", "sjfx", "shujufx", "shujufenxi", "数据分析").forEach {
            consult(it) shouldBe lookup(it).words
        }
    }
    "Stop a partial search at the page budget and release the stream" {
        var closed = false
        val lines483 = (0..24).joinToString("\n") { "数据" + ('一' + it) + "\tshu ju an\t1" }
        val source483 = object : java.io.ByteArrayInputStream(lines483.toByteArray()) {
            override fun close() { closed = true; super.close() }
        }
        val result = MoreWords.explore("数据a", { true }) { source483 }
        closed shouldBe true
        result.truncated shouldBe true
        result.words.size shouldBe 24
    }
})
