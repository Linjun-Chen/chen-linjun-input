// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class ChineseContinuationTest : StringSpec({
    val file = sequenceOf("src/main/assets", "app/src/main/assets")
        .map { File(it, "chinese_continuation.tsv") }.first { it.isFile }
    val model = ChineseContinuation(file.bufferedReader())
    fun next(input: String, tail: String = "", token: String = input.takeLast(2), replies: List<String> = emptyList(), general: Boolean = true) =
        model.next(input, tail, token, replies, general)

    "the offline file has unique sorted keys and three short choices at most" {
        val lines = file.readLines()
        val keys = lines.map { it.substringBefore('\t') }
        keys.size shouldBe 75254
        keys shouldBe keys.distinct().sorted()
        lines.all { line ->
            val parts = line.split('\t')
            parts.first().length in 2..5 && parts.size in 2..4 &&
                parts.drop(1).all { it.length in 1..6 && it.all { c -> c in '一'..'鿿' } }
        } shouldBe true
    }
    "short suggestions are ordered and never inserted by this lookup" {
        next("生日").first() shouldBe "快乐"
        next("上下文", token = "上下文").first() shouldBe "窗口"
        next("今天晚上").first() shouldBe "有空吗"
    }
    "a personal reply matches a precise prefix including its punctuation" {
        next("我已收到", replies = listOf("收到，谢谢！"), general = false) shouldBe listOf("，谢谢！")
        next("我已收到", replies = emptyList(), general = false) shouldBe emptyList()
    }
    "longer matching replies come first without duplicate endings" {
        next("我已收到", replies = listOf("收到明白", "我已收到好的", "收到好的", "收到谢谢", "收到再见")) shouldBe listOf("好的", "明白", "谢谢")
    }
    "editing the middle or a stale commit never qualifies" {
        next("今天", "！") shouldBe emptyList()
        next("今天", token = "昨天") shouldBe emptyList()
        next("今天", token = "") shouldBe emptyList()
    }
    "digits email codes and long text stay off the strip" {
        next("收到", replies = listOf("收到123", "收到A", "收到邮箱", "收到，谢谢你今天帮忙", "收到！", "收到验证码"), general = false) shouldBe emptyList()
    }
    "one character or pasted mixed content cannot start a personal suggestion" {
        next("收", replies = listOf("收到谢谢")) shouldBe emptyList()
        next("abc收到", token = "abc收到", replies = listOf("收到谢谢")) shouldBe emptyList()
        next("我收！到", token = "到", replies = listOf("收到谢谢")) shouldBe emptyList()
    }
    "editing or deleting a saved reply cannot leave a cached suggestion" {
        next("明天", replies = listOf("明天我去"), general = false) shouldBe listOf("我去")
        next("明天", replies = listOf("明天你去"), general = false) shouldBe listOf("你去")
        next("明天", general = false) shouldBe emptyList()
    }
    "only a bounded known cursor at the end is accepted" {
        ChineseContinuation.window("生日", 2, 2, 17) shouldBe ChineseContinuation.Window("生日", 19)
        ChineseContinuation.window("生日", 0, 2, 0) shouldBe null
        ChineseContinuation.window("生日", 2, 2, -1) shouldBe null
        ChineseContinuation.window("生日好", 2, 2, 0) shouldBe null
        ChineseContinuation.window("一二三四五六七八九", 9, 9, 0) shouldBe null
        ChineseContinuation.window("生日", 2, 2, Int.MAX_VALUE) shouldBe null
    }
    "off means off and punctuation is never a bridge across words" {
        next("生日", general = false) shouldBe emptyList()
        next("我已，收到", replies = listOf("我已收到谢谢"), general = false) shouldBe emptyList()
    }
})
