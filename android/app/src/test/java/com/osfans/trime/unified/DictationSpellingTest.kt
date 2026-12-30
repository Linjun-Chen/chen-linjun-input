// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class DictationSpellingTest : StringSpec({
    fun format(raw: String, rules: String = "", tidy: Boolean = true, spaces: Boolean = true) =
        DictationEditor.draft(raw, VoicePhraseHints.suggest(raw, ""), rules, tidy, false, spaces).formatted

    "Normalize familiar technology names in mixed speech" {
        mapOf(
            "请打开wifi再连接usb设备" to "请打开 Wi-Fi 再连接 USB 设备。",
            "把pdf发到我的iphone上" to "把 PDF 发到我的 iPhone 上。",
            "用chat gpt整理， 然后放到google drive。" to "用 ChatGPT 整理，然后放到 Google Drive。",
            "检查cpu、gpu和hdmi， 再试试bluetooth。" to "检查 CPU、GPU 和 HDMI，再试试 Bluetooth。",
            "Open youtube on my macbook. Save as html." to "Open YouTube on my MacBook. Save as HTML.",
            "试试Wi Fi和wi-fi。" to "试试 Wi-Fi 和 Wi-Fi。",
        ).forEach { (input, final) ->
            format(input) shouldBe final
            format(final) shouldBe final
        }
    }
    "Leave literal and ambiguous speech alone" {
        listOf(
            "Transcribe verbatim: wifi with usb.",
            "保留原文，wifi和ipad。",
            "她说“用wi fi”就可以。",
            "说的是 Y F I 和 you tube。",
            "ipadpro usb2 FooPDF host-wifi busBluetooth android ram we chat",
            "https://example.org/目录wifi连接?tag=usb", "user+wifi@github.com",
            "report.pdf", "github.com", "#wifi", "usb_token", "src\\github\\pdf", "ipads",
        ).forEach { format(it) shouldBe it }
        format("用wifi连接", tidy = false) shouldBe "用wifi连接"
        format("用wifi连接", spaces = false) shouldBe "用Wi-Fi连接。"
    }
    "Personal spellings take precedence including words inside the replacement" {
        format("无线网连接", "无线网=Wifi测试") shouldBe "Wifi 测试连接。"
        format("无线网还有usb", "无线网=wi fi") shouldBe "wi fi 还有 USB"
        format("用无线网比较方便。", "无线网=本机wifi") shouldBe "用本机 wifi 比较方便。"
        format("保留原文，无线网。", "无线网=Wi-Fi") shouldBe "保留原文，无线网。"
        format("Use pdf.", "pdf=pDf") shouldBe "Use pDf."
    }
})
