// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import java.util.concurrent.CancellationException

class WordDialogTest : StringSpec({
    val sample = "知识产权\tzhi shi chan quan\t21\n自私残缺\tzi si can que\t7\n" +
        "画蛇添足\thua she tian zu\t18\n重庆银行\tchong qing yin hang\t30\n" +
        "知识产权\tzhi shi chan quan\t34\n实事求是\tshi shi qiu shi\t82\n"
    fun words(q: String, src: String = sample) =
        MoreWords.explore(q, { true }) { src.byteInputStream() }.words.map { it.row.text }
    "Start a second search only if the first one is empty" {
        for (s in listOf("画shtz", "数据fx", "知识", "zhshchq", "SＨshqsh")) {
            MoreWords.needsFallback(s, 0) shouldBe true
            MoreWords.needsFallback(s, 1) shouldBe false
        }
    }
    "Ignore blanks, incomplete queries and punctuation" {
        for (s in listOf(" ", "　", "a", "xy", "数", "数+", "知-识", "sh".repeat(21))) {
            MoreWords.needsFallback(s, 0) shouldBe false
        }
    }
    "Any initial in a word may retain its h" {
        for (i in 1..7) {
            val q = listOf("zh", "sh", "ch").mapIndexed { j, p ->
                if ((i and (1 shl j)) != 0) p else p.take(1)
            }.joinToString("") + "q"
            words(q) shouldBe listOf("知识产权")
        }
    }
    "Mix whole syllables with remembered Chinese characters" {
        for (s in listOf("知shchq", "zh识chanq", "zhi sh 产 q", "ＺｈＳＨｃｈ权")) {
            words(s) shouldBe listOf("知识产权")
        }
        words("画shtz") shouldBe listOf("画蛇添足")
    }
    "Only accept actual retroflex initials on each position" {
        words("自shcq").isEmpty() shouldBe true
        words("zh私cq").isEmpty() shouldBe true
        words("zhsh残q").isEmpty() shouldBe true
        words("知shhchq").isEmpty() shouldBe true
        words("画shtia足").isEmpty() shouldBe true
        words("ch庆y行") shouldBe listOf("重庆银行")
        words("zh庆y行").isEmpty() shouldBe true
    }
    "Search the last digraph without trimming a real syllable" {
        words("实事qsh") shouldBe listOf("实事求是")
        words("实事qshh").isEmpty() shouldBe true
        words("shshqsh") shouldBe listOf("实事求是")
    }
    "A literal h initial still wins over a second interpretation" {
        val src = "中国\tzhong guo\t1\n展会馆\tzhan hui guan\t2\n"
        words("zhg",src) shouldBe listOf("展会馆", "中国")
        words("z会g",src) shouldBe listOf("展会馆")
    }
    "The ordinary lookup contract remains strict" {
        MoreWords.lookup("zhshchq", { true }) { sample.byteInputStream() }.words.isEmpty() shouldBe true
        words("zscq") shouldBe listOf("知识产权","自私残缺")
        words("zhishichanquan") shouldBe listOf("知识产权")
    }
    "Typing again can cancel the scan" {
        var calls = 0
        val ex = runCatching {
            MoreWords.explore("画shtz", { ++calls < 3 }) { sample.repeat(600).byteInputStream() }
        }.exceptionOrNull()
        (ex is CancellationException) shouldBe true
    }
    "Limit new matches and remove repeated words" {
        val src = (0..29).joinToString("") { "知" + ('一'+it) + "\tzhi dao\t5\n" }
        val hits = MoreWords.explore("zhd", {true}) { src.byteInputStream() }
        hits.truncated shouldBe true
        hits.words.distinct().size shouldBe 24
    }
    "Reject unverified readings and extra syllables" {
        val src = "知行\tzh2 xing\t2\n知行\tzhi xing xu\t3\n知行\tzhi\t3\n"
        words("zh行x",src).isEmpty() shouldBe true
        words("zhx",src).isEmpty() shouldBe true
    }
    "Look up the full mode example using real bundled words" {
        val main = sequenceOf("src/main","app/src/main").map(::File).first { it.isDirectory }
        val result = MoreWords.explore("画shtz", {true}) { main.resolve("assets").resolve(it).inputStream() }
        result.words.any { it.row.text=="画蛇添足" && it.spelling=="hua she tian zu" } shouldBe true
    }
})
