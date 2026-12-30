// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class SpokenModelsTest : StringSpec({
    listOf(
        "连接 U S B - C 接口。" to "连接 USB-C 接口。",
        "Use a U S B-C cable." to "Use a USB-C cable.",
        "先连 W i - F i 6，再接 U S B－C" to "先连 Wi-Fi 6，再接 USB-C",
        "试一下 Wi - Fi。" to "试一下 Wi-Fi。",
        "打开 Chat G P T - 4 o。" to "打开 ChatGPT-4o。",
        "比较 G P T-4 . 1 和 GPT-4 o" to "比较 GPT-4.1 和 GPT-4o",
        "GPT-4 o" to "GPT-4o",
        "使用 G P T 4 o 模型" to "使用 GPT 4o 模型",
        "测试 R T X 4 0 9 0 和 GTX 10 60" to "测试 RTX 4090 和 GTX 1060",
        "换成 RTX4 0 8 0。" to "换成 RTX 4080。",
        "升级 D D R 5 内存" to "升级 DDR5 内存",
        "这台是红米 K 8 0 Pro" to "这台是红米 K80 Pro",
        "K 80 pro 手机" to "K80 Pro 手机",
        "测试 A，P I 和 U S、B" to "测试 API 和 USB",
        "用 G i t，H u b 查看 P D, F。" to "用 GitHub 查看 PDF。",
        "先查 A P、I 文档，再看 G P U" to "先查 API 文档，再看 GPU",
        "Open A，I 和 Chat G、P T" to "OpenAI 和 ChatGPT",
        "use a P C" to "use a PC",
        "G P T，U S B，A P I" to "GPT，USB，API",
    ).forEachIndexed { i, (raw, expected) ->
        "technical spelling retains the spoken letters and digits $i" {
            val actual = SpokenLetters.join(raw)
            actual shouldBe expected
            SpokenLetters.join(actual) shouldBe expected
            actual.filter(Char::isLetterOrDigit).lowercase() shouldBe raw.filter(Char::isLetterOrDigit).lowercase()
        }
    }
    listOf(
        "USB-C", "Wi-Fi 6", "K80 Pro", "ChatGPT-4o", "A P I-1", "H 2 O", "K 8 0",
        "变量是 K 8 0 Pro", "验证码 K 8 0 Pro", "keep spaces U S B - C", "原样 Wi - Fi",
        "文件名是 U S B - C", "密码是 G P T - 4 o", "小写 Wi - Fi", "“K 8 0 Pro”",
        "https://U S B-C.com", "U S B-C@example.org", "RTX 4 0 9 0.txt", "name_K 8 0 Pro",
        "K 8 0 ProMax", "RTX 4 0 9 0 1", "GTX 1 0 6", "K\n8 0 Pro", "RTX 1 2 3 4 = 3",
        "A, B C", "I am a student", "use a P", "A P、I@example.com", "选项 A、P I",
        "GPT 4 o'clock", "GPT 4 only", "G P T-4 o.md", "A P、I/README",
    ).forEachIndexed { i, raw ->
        "avoid speculative or partial technical joins $i" { SpokenLetters.join(raw) shouldBe raw }
    }
    "personal spellings retain priority" {
        SpokenLetters.join("试用 K 8 0 Pro", "K 8 0 Pro=手机") shouldBe "试用 K 8 0 Pro"
        SpokenLetters.join("试用 K 8 0 Pro", "K80 Pro=手机") shouldBe "试用 K 8 0 Pro"
        SpokenLetters.join("试用 K 8 0 Pro", "invalid") shouldBe "试用 K 8 0 Pro"
    }
})
