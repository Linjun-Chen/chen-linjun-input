// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.ime.composition

import com.osfans.trime.core.CompositionProto
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class PreeditDisplayTest : StringSpec({
    fun sample(text: String) = CompositionProto(text.length, text.length, 0, text.length, text, "unselected prediction")
    fun hidden(text: String, schema: String = "rime_ice") = PreeditDisplay.render(sample(text), schema, false)

    "a partial choice keeps converted text but not the pending syllable" {
        for (schema in listOf("rime_ice", "double_pinyin_flypy")) {
            hidden("淘宝首页s", schema) shouldBe CompositionProto(4, 4, 0, 4, "淘宝首页")
        }
    }
    "raw syllables or initials never display the preview" {
        for (s in listOf("n i h a o", "ni hao", "nǐ hǎo", "tbsys", "xi'an", "lü", "x"))
            hidden(s) shouldBe CompositionProto()
    }
    "an empty composition clears the last display" {
        PreeditDisplay.render(CompositionProto(preedit = "旧"), "rime_ice", false) shouldBe CompositionProto()
    }
    "digits punctuation symbol codes and a complete selection stay intact" {
        for (s in listOf("3.14", "，", "、", "/sm", "。", "中文", "10⁻³", "第2", "中文。", "中文/sm")) hidden(s) shouldBe sample(s)
    }
    "mixed selected prefixes keep their original offsets" {
        hidden("USB接口 c s").preedit shouldBe "USB接口"
        hidden("第2页 xia yi").preedit shouldBe "第2页"
        hidden("今天，下午x").preedit shouldBe "今天，下午"
    }
    "supplementary characters survive and the cursor cannot land past the visible prefix" {
        hidden("𠮷野jia") shouldBe CompositionProto(3, 3, 0, 3, "𠮷野")
    }
    "existing cursor positions are retained and engine state is unchanged" {
        val original = sample("移动yi dong").copy(cursorPos = 1)
        val before = original.copy()
        PreeditDisplay.render(original, "rime_ice", false) shouldBe CompositionProto(2, 1, 0, 2, "移动")
        original shouldBe before
    }
    "ASCII mode English and custom layouts keep the exact original data" {
        val v = sample("试打abc")
        (PreeditDisplay.render(v, "rime_ice", true) === v) shouldBe true
        for (schema in listOf("melt_eng", "other", "")) (PreeditDisplay.render(v, schema, false) === v) shouldBe true
    }
})
