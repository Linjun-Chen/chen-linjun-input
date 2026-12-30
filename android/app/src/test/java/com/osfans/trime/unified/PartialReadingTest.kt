// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import java.util.concurrent.CancellationException

class PartialReadingTest : StringSpec({
    val data = "数据分析\tshu ju fen xi\t34\n树据分析\tshu ju fen xi\t12\n重庆银行\tchong qing yin hang\t31\n" +
        "行程安排\txing cheng an pai\t21\n画蛇添足\thua she tian zu\t19\n"
    fun read(input: String, source: String = data) =
        MoreWords.explore(input, { true }) { source.byteInputStream() }
    fun words(input: String) = read(input).words.map { it.row.text }
    "One known character anchors all mixtures of full syllables and initials" {
        val text = "画蛇添足"
        val sy = listOf("hua","she","tian","zu")
        for (mask in 1..79) {
            var rest = mask
            val query = buildString {
                for (i in 0..3) {
                    when (rest % 3) {
                        0 -> append(sy[i][0])
                        1 -> append(text[i])
                        else -> append(sy[i])
                    }
                    rest /= 3
                }
            }
            if (query.any { it in '一'..'鿿' }) words(query) shouldBe listOf(text)
        }
    }
    "The known part is literal even when the readings match" {
        words("数据fenx") shouldBe listOf("数据分析")
        words("树jufenx") shouldBe listOf("树据分析")
        words("书jufenx").isEmpty() shouldBe true
    }
    "The whole word selects the correct reading" {
        words("chong庆yin行") shouldBe listOf("重庆银行")
        words("zhong庆yin行").isEmpty() shouldBe true
        words("重qing银xing").isEmpty() shouldBe true
        words("xing程anp") shouldBe listOf("行程安排")
    }
    "Partial syllables never count as complete" {
        listOf("数据fex","数jufxiq","数ujfx","hu蛇tian足","画shetia足","画shetianzuu","行chenan排").forEach {
            words(it).isEmpty() shouldBe true
        }
    }
    "Spacing and full width English letters are accepted" {
        words("　数 ＪＵ　Ｆeｎ X ") shouldBe listOf("数据分析")
    }
    "Some mixed queries are longer than twelve keys" {
        words("chongqingyin行") shouldBe listOf("重庆银行")
        MoreWords.canExplore("行" + "a".repeat(40)) shouldBe false
    }
    "Strict keyboard lookup remains separate from the manual dictionary" {
        MoreWords.lookup("画shetz",{ true }) { error("strict search opened a dictionary") }.words.isEmpty() shouldBe true
    }
    "A spelling can be both initials and a syllable. Old matches stay first" {
        val sample = "寒城\than cheng\t1\n海鸥城\thai ou cheng\t2\n湖岸南城\thu an nan cheng\t1\n"
        read("han城",sample).words.map { it.row.text } shouldBe listOf("湖岸南城","寒城")
    }
    "Cancel before opening or midway through a long list" {
        var n = 0
        val ex = runCatching {
            MoreWords.explore("画she添z", { ++n <= 2 }) { data.repeat(512).byteInputStream() }
        }
        (ex.exceptionOrNull() is CancellationException) shouldBe true
    }
    "Only well formed Chinese dictionary rows are accepted" {
        val malformed = "画蛇添足\thua she tian\t1\n画蛇添足\thua she tian zu x\t1\n画蛇添足\thua she ti4n zu\t1\n"
        read("画shetz",malformed).words.isEmpty() shouldBe true
    }
    "Count unique matches across sources and cap results" {
        val source = (0..30).joinToString("") { "汉" + ('一'+it) + "\than zi\t1\n" }
        val results = read("汉zi",source)
        results.truncated shouldBe true
        results.words.distinct().size shouldBe 24
    }
    "The real bundled sources resolve a complete syllable next to a Chinese character" {
        val main = sequenceOf("src/main","app/src/main").map(::File).first { it.isDirectory }
        val result = MoreWords.explore("画shetz", {true}) { main.resolve("assets").resolve(it).inputStream() }
        result.words.any { it.row.text=="画蛇添足" && it.spelling=="hua she tian zu" } shouldBe true
    }
})
