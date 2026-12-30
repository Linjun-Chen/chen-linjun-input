// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class RawDictationSpacingTest : StringSpec({
    fun draft(s: String, prose: Boolean = true, enabled: Boolean = true) =
        DictationEditor.draft(s, null, "", prose, false, enabled)

    "direct output removes only decoder spaces next to Chinese punctuation" {
        val heard = "先试一下 ， 然后， 明天再来。 好吗 ？"
        val result = draft(heard)
        result.direct shouldBe "先试一下，然后，明天再来。好吗？"
        result.raw shouldBe heard
    }
    "English and literal separators remain untouched even between short words" {
        val heard = "Open AI， Google Drive / GitHub, abc 123. 下次  再试；  保留！\n 分行。\t缩进"
        draft(heard).direct shouldBe heard
    }
    "original, quoted, verbatim and non prose text are untouched" {
        val heard = "第一句， 第二句。"
        draft(heard, enabled = false).direct shouldBe heard
        draft(heard, prose = false).direct shouldBe heard
        draft("“$heard”").direct shouldBe "“$heard”"
        draft("`$heard`").direct shouldBe "`$heard`"
    }
    "direct output does not silently revise words, numbers or fillers" {
        val heard = "嗯， 明天三点，不对， 四点去 Google Drive"
        draft(heard).direct shouldBe "嗯，明天三点，不对，四点去 Google Drive"
        draft("甲 乙、 丙； 丁").direct shouldBe "甲 乙、丙；丁"
    }
    "personal aliases affect only Format" {
        val heard = "去， 那里找测试短语"
        val d = DictationEditor.draft(heard, null, "测试短语=替换短语", true, false, true)
        d.direct shouldBe "去，那里找测试短语"
        d.raw shouldBe heard
    }
})
