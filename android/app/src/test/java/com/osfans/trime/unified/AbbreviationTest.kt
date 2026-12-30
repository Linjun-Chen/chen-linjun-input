// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class AbbreviationTest : StringSpec({
    val main = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
    val rime = main.resolve("assets/rime")
    val code = main.resolve("java/com/osfans/trime/unified/UnifiedSettingsActivity.kt").readText()
    val lua = rime.resolve("lua/suishen_abbreviation.lua").readText()
    for (q in listOf(
        "怎么打大写缩写", "英文缩写要切换键盘吗", "打 api 找不到 API", "api怎么打", "怎么打PDF", "小写选大写",
        "怎么输入USB", "英文简称", "API", "英文缩写打不出来", "大写简称", "不切英文打大写",
        "how to type an acronym", "type api in Chinese", "ALL CAPS in Pinyin", "uppercase pdf",
        "how do I type abbreviations", "can’t find USB", "initials in capitals", "type in lowercase and get capitals"
    )) {
        "Everyday question finds the capitals guide for $q" {
            HelpTopic.find(q) shouldBe HelpTopic.CAPS
        }
    }
    for (q in listOf(
        "apiary", "rapid typing", "capital city", "CPU 温度", "battery life", "PDF 阅读器",
        "输入法", "自动大写", "caps lock", "API key permissions", "语音识别英文缩写", "how to save a reply",
        "自定义短语怎么开启", "我想加一个英文缩写", "add my own abbreviation", "输入法语音听不清"
    )) {
        "Unrelated queries and personal entries keep their own route for $q" {
            (HelpTopic.find(q) == HelpTopic.CAPS) shouldBe false
        }
    }
    "Personal abbreviations go to the dictionary" {
        HelpTopic.find("我想加一个英文缩写") shouldBe HelpTopic.ADD
        HelpTopic.find("save an acronym") shouldBe HelpTopic.ADD
    }
    "Exact records only, one spelling per key" {
        val items = lua.substringAfter("([[").substringBefore("]]").trim().split(Regex("\\s+"))
        items.size shouldBe 475
        items.all { it.matches(Regex("[A-Z]{3,6}")) } shouldBe true
        items.distinct().size shouldBe items.size
    }
    "One abbreviation filter per Chinese layout and none in English" {
        for (schema in listOf("rime_ice", "double_pinyin_flypy", "melt_eng")) {
            val yaml = rime.resolve(schema + ".custom.yaml").readLines()
            yaml.count { "lua_filter@*suishen_abbreviation" in it } shouldBe if (schema == "melt_eng") 0 else 1
        }
    }
    "Settings, privacy and the whole composing range are checked" {
        for (guard in listOf("ascii_mode", "traditionalization", "_suishen_disable_lexicon", "_suishen_private",
            "_suishen_disable_latin_rank", "_suishen_disable_mixed_exact", "seg.start ~= 0", "ctx.caret_pos ~= #raw",
            "seg._end ~= #raw", "env.size < 5", "env.size > 9")) lua.contains(guard) shouldBe true
    }
    "Guide leads to practice and personal entries without a new preference" {
        val guide = code.substringAfter("private fun abbreviations()").substringBefore("private fun myDictionary()")
        for (item in listOf("TEST_FIELD", "phrases().wordShortcut()", "setMixedExact", "setLatinPriority", "updateStatus()")) {
            guide.contains(item) shouldBe true
        }
        guide.contains("getSharedPreferences") shouldBe false
        guide.contains("setText(") shouldBe false
    }
})
