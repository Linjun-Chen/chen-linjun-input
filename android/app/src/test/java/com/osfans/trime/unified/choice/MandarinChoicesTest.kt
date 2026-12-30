// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified.choice

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class MandarinChoicesTest : StringSpec({
    val table by lazy {
        val path = sequenceOf("src/main/assets", "app/src/main/assets").map { File(it, "choice/spellings.bin") }.first { it.isFile }
        MandarinChoices(path.inputStream())
    }
    fun sample() = table.prepare("rime_ice", "woxianghebeihongcha",
        arrayOf("我想和被红茶", "我想", "我想喝杯红茶", "我想喝杯红茶"))!!
    "map model slots back to real menu positions" {
        sample().choose(floatArrayOf(-1f, 4f)) shouldBe 3
    }
    "keep weak or nonfinite responses and malformed result shapes out" {
        for (q in listOf(floatArrayOf(1f, 1.2f), floatArrayOf(0f, Float.NaN), floatArrayOf(Float.POSITIVE_INFINITY, 10f), floatArrayOf(0f))) {
            sample().choose(q) shouldBe 0
        }
    }
    "preserve the distinction between a statement and a question" {
        table.prepare("rime_ice", "yifuzainali", arrayOf("衣服在那里","衣服在哪里")) shouldBe null
    }
    "retain a personal or ambiguous pronoun" {
        table.prepare("rime_ice", "takailemen", arrayOf("他开了门","她开了门")) shouldBe null
    }
    "partial spelling and direct English are never scored" {
        for (keys in listOf("wxhbhc","woxianghebeihongch","woxianghebei'hongcha","woxianghebeihongcha2","WxHbhc")) {
            table.prepare("rime_ice", keys, arrayOf("我想和被红茶","我想喝杯红茶")) shouldBe null
        }
        table.prepare("melt_eng", "woxianghebeihongcha", arrayOf("我想和被红茶","我想喝杯红茶")) shouldBe null
    }
    "the fourth item needs stronger evidence and deeper matches never displace the first" {
        val menu = table.prepare("rime_ice", "woxianghebeihongcha",
            arrayOf("我想和被红茶", "我想", "我", "我想喝杯红茶"))!!
        menu.choose(floatArrayOf(-2.5f, -2.1f)) shouldBe 0
        menu.choose(floatArrayOf(-2.5f, -1.9f)) shouldBe 4
        table.prepare("rime_ice", "woxianghebeihongcha",
            arrayOf("我想和被红茶", "我想", "我", "我想和", "我想喝杯红茶")) shouldBe null
    }
    "replacing more than one character must not change pronouns" {
        table.prepare("rime_ice", "tacongzaogandaowan",
            arrayOf("他从早感到完", "她从早干到晚")) shouldBe null
    }
    "an ambiguous conjunction stays put even with alternate readings" {
        table.prepare("rime_ice", "nixuanzehuowo",
            arrayOf("你选择或我", "你选择和我")) shouldBe null
    }
    "Flypy requires an even number of letters" {
        MandarinChoices.valid("double_pinyin_flypy", "abcdefghij") shouldBe true
        MandarinChoices.valid("double_pinyin_flypy", "abcdefghi") shouldBe false
    }
    "do not reorder mathematical expressions" {
        table.prepare("rime_ice", "woyaopingfang", arrayOf("我要平房","我咬平方")) shouldBe null
    }
    "require a clear margin over the runner up" {
        val m = MandarinChoices.Menu(emptyArray())
        m.add(1,"原一",false,false)
        m.add(3,"原二",true,false)
        m.add(5,"原三",true,false)
        m.choose(floatArrayOf(0f, 0.41f, 0.48f)) shouldBe 0
        m.choose(floatArrayOf(0f, 0.3f, 0.48f)) shouldBe 5
    }
})
