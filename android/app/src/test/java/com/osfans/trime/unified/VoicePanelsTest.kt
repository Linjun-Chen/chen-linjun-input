// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.util.BitSet

class VoicePanelsTest : StringSpec({
    "review is always respected even if noise checks are enabled" {
        for (english in listOf(false, true)) {
            val text = VoiceOverview(english)
            text.shortInsert(false, true) shouldBe text.insert(false)
            text.shortInsert(false, false) shouldBe text.insert(false)
            text.shortInsert(true, false) shouldBe text.insert(true)
        }
    }
    "short review exception is visible in both languages" {
        VoiceOverview(false).shortInsert(true, true) shouldBe "听清就写入，没听清先确认"
        VoiceOverview(true).shortInsert(true, true) shouldBe "Insert unless unclear"
    }
    val areas = VoicePanels.Area.entries
    "every voice panel can be opened by search in either mode" {
        for (full in listOf(false, true)) for (first in areas) for (next in areas) {
            val page = VoicePanels()
            page.open(full, first.name) shouldBe true
            page.open(full, next.name) shouldBe true
            page[full] shouldBe next
            page[!full] shouldBe null
            page.collapse(full) shouldBe next
            page.collapse(full) shouldBe null
        }
    }
    "rotating or switching layouts preserves the other location" {
        for (a in areas) for (b in areas) {
            val page = VoicePanels(a.name, b.name)
            page.open(true, b.name, toggle = true)
            page[true] shouldBe null
            page[false] shouldBe a
            val rotated = VoicePanels(page[false]?.name, page[true]?.name)
            rotated[false] shouldBe a
            rotated[true] shouldBe null
        }
    }
    "unknown setting keys are harmless" {
        val page = VoicePanels("gone", "TERMS")
        page[false] shouldBe null
        page.open(true, "GONE") shouldBe false
        page[true] shouldBe VoicePanels.Area.TERMS
    }
    "space guidance reflects hold pause and off" {
        val zh = VoiceOverview(false)
        zh.space("HOLD", 900, true) shouldBe "按住空格说，松手结束 · 直接写入原稿"
        zh.space("PAUSE", 1700, false) shouldBe "长按空格开始 · 停顿 1.7 秒结束 · 先看草稿"
        zh.space("OFF", 900, false) shouldBe zh.space("OFF", 900, true)
        zh.space("OFF", 900, true).contains("关闭") shouldBe true
    }
    "long settings reflect the stop rule and review independently" {
        val zh = VoiceOverview(false)
        zh.long(true, false, 0, 0) shouldBe "点麦克风就能说 · 手动结束 · 不限时 · 先看草稿"
        zh.long(false, true, 3000, 120) shouldBe "点麦克风，再点录音 · 停顿 3 秒结束 · 最长 120 秒 · 直接写入原稿"
        VoiceOverview(true).long(false, true, 900, 60) shouldBe
            "Tap the mic, then Record · Stop after a 0.9 s pause · Up to 60 s · Insert original"
    }
    "both languages label all combinations" {
        for (en in listOf(true, false)) for (i in 0..7) {
            val h = VoiceOverview(en)
            val label = h.output((i and 1) != 0, (i and 2) != 0, (i and 4) != 0)
            label.isBlank() shouldBe false
            label.all { it.code < 256 } shouldBe en
            h.terms(50).contains("50") shouldBe true
            h.terms(0).contains("0") shouldBe false
        }
    }
    fun draft(raw: String, rules: String, tidy: Boolean = true) =
        DictationEditor.draft(raw, null, rules, tidy, false, false)
    val picked = BitSet().apply { set(0) }
    "a split product remains original until the user chooses" {
        val raw = "试试星河 pro max。"
        val d = draft(raw, "星河ProMax=星禾ProMax")
        d.raw shouldBe raw
        d.personalSuggestion shouldBe true
        d.withAcceptedTerms(BitSet()) shouldBe raw
        d.withAcceptedTerms(picked) shouldBe "试试星禾ProMax。"
        d.raw shouldBe raw
        draft(raw, "星河ProMax=星禾ProMax", false).personalSuggestion shouldBe false
    }
    "split digit runs and explicit spaces can be reviewed" {
        draft("用蓝天 note 12 pro。", "蓝天Note12Pro=蓝田Note12Pro").withAcceptedTerms(picked) shouldBe "用蓝田Note12Pro。"
        draft("用airpad小雨。", "Air Pad小雨=Air Pad小宇").withAcceptedTerms(picked) shouldBe "用Air Pad小宇。"
        draft("用蓝天 note 1 2 pro。", "蓝天Note12Pro=蓝田Note12Pro").personalSuggestion shouldBe false
    }
    "personal split guesses do not touch addresses or longer identifiers" {
        for (x in listOf("a@星河 pro max", "http://星河 pro max", "星河 pro max.io", "星河 pro max’s", "星河 pro max2", "星河 pro max_2", "星河 pro max-x", "「星河 pro max」")) {
            draft(x,"星河ProMax=星禾ProMax").personalSuggestion shouldBe false
        }
    }
    "conflicting spellings, chains and free word splits do not create a guess" {
        for (r in listOf("星河ProMax=星禾ProMax\n星河 promax=银河", "星河ProMax=星禾ProMax\n星禾ProMax=银河", "星河promax=星禾ProMax")) {
            draft("星河 pro max",r).personalSuggestion shouldBe false
        }
    }
    "each occurrence is reviewed separately" {
        val d = draft("星河 pro max 和星河 pro max", "星河ProMax=星禾ProMax")
        d.suggestions().size shouldBe 2
        d.withAcceptedTerms(BitSet().apply { set(1) }) shouldBe "星河 pro max 和星禾ProMax"
    }
    "preview uses the same rules and never saves a partial change" {
        val rule = VoiceFixForm.check(emptyMap(), null, "白云Note8", "白芸Note8")
        val p = VoiceFixForm.preview(rule, "白云 note 8。", false, false)
        p.suggestion shouldBe "白芸Note8。"
        p.raw shouldBe p.formatted
        rule.entries.size shouldBe 1
    }
})
