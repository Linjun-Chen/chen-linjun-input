// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class SettingsSearchTest : StringSpec({
    var taps = 0
    val flags = listOf(true, false)
    val panels = SyncPanels.Area.entries
    fun index(en: Boolean) = List(30) {
        Setting("USB $it", "Drive", "换手机 同步失败 谷歌硬盘 恢复 下载 ZIP new phone sync drive") { taps++ }
    } + listOf(
        Setting("恢复", "重置") { taps++ },
        Setting("Wrong USB", "Voice", help = HelpTopic.HEIGHT) { taps++ },
        Setting("English", "Typing", "Google Drive", shortcut = "ENGLISH") { taps++ },
    ) + listOf(HelpTopic.BOOK, HelpTopic.PHRASE, HelpTopic.ADD).map {
        Setting(it.name, "Books", help = it) { taps++ }
    } + panels.map {
        Setting(if (en) it.en else it.zh, "Sync", it.keywords, shortcut = it.name) { taps++ }
    }
    fun check(query: String, id: String) {
        for (en in flags) {
            val m = SettingsSearch.find(index(en), query)
            m.direct?.key shouldBe id
            m.items.first().key shouldBe id
            m.problem shouldBe null
            (m.items.size <= 16) shouldBe true
        }
    }
    "put the direct action before the limit and keyword collisions" {
        for (q in listOf("Drive", "Google Drive", "云盘", "无线同步", "不插线", "google   drive", "如何自动同步？")) check(q, "DRIVE")
        for (q in listOf("USB", "usb 同步", "数据线", "没网", "没有谷歌账号", "用数据线同步")) check(q, "USB")
        SettingsSearch.find(index(false), "USB").items.size shouldBe 16
    }
    "move everything separately from exporting replies" {
        for (q in listOf("换手机", "怎么换手机", "换新手机", "restore", "恢复", "导入备份", "new phone")) check(q, "BACKUP")
        SettingsSearch.find(index(false), "导出常用语").problem shouldBe GuideTask.BACKUP
        SettingsSearch.find(index(false), "备份常用语").direct shouldBe null
    }
    "show the last failure before connection settings" {
        for (q in listOf("同步失败", "上次同步", "为什么没有同步", "又同步失败了", "Sync failed?")) check(q, "HISTORY")
        for (q in listOf("时间优先", "两边不一样", "按时间合并", "merge rules")) check(q, "MERGE")
    }
    "open the shortest path to adding a personal word" {
        check("我的词典", "BOOK")
        check("自定义短语", "PHRASE")
        check("添加新词", "ADD")
        check("词典与常用语", "DICTIONARY")
        check("英文下一句", "ENGLISH")
    }
    "search is inert and leaves unrelated tasks available" {
        for (q in listOf("USB接口", "拼音", "恢复默认输入设置", "键盘高度", "Google Drive 品牌", "未添加", "x".repeat(100))) {
            SettingsSearch.find(index(false), q).direct shouldBe null
        }
        SettingsSearch.find(index(true), "  ").items shouldBe emptyList()
        taps shouldBe 0
    }
    "title matching and de-duplication still work for ordinary settings" {
        val i = listOf(Setting("Long name", "Other") {}, Setting("Other", "Misc") {}, Setting("Other", "More") {})
        SettingsSearch.find(i, "other").items.map { it.title } shouldBe listOf("Other", "Long name")
    }
    "a visit restores the search and its original page without affecting the other mode" {
        for (full in flags) for (a in panels) for (b in panels) {
            val state = SyncPanels()
            state.open(full, a.name)
            state.open(!full, b.name)
            val visit = SearchVisit<String>()
            visit.enter("SYNC", full, state, "换手机", 83, 28)
            state.open(full, b.name)
            visit.active shouldBe true
            visit.back(state) shouldBe SearchVisit.Origin("SYNC", full, a, "换手机", 83, 28)
            state[full] shouldBe a
            state[!full] shouldBe b
            visit.active shouldBe false
            visit.back(state) shouldBe null
        }
    }
    "leaving via a tab cancels the visit" {
        val state = SyncPanels()
        val visit = SearchVisit<String>()
        visit.enter("KEYBOARD", false, state, "Drive", -1, -20)
        state.open(false, "DRIVE")
        visit.clear()
        visit.back(state) shouldBe null
        state[false] shouldBe SyncPanels.Area.DRIVE
    }
    "when no panel was open, returning restores a collapsed page" {
        val state = SyncPanels()
        val visit = SearchVisit<String>()
        visit.enter("VOICE", true, state, "USB", -5, -9)
        state.open(true, "USB")
        visit.back(state) shouldBe SearchVisit.Origin("VOICE", true, null, "USB", 0, 0)
        state[true] shouldBe null
    }
})
