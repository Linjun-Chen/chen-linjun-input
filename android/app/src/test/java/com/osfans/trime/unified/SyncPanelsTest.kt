// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class SyncPanelsTest : StringSpec({
    val topics = SyncPanels.Area.entries
    val zh = SyncOverview(false)
    val en = SyncOverview(true)
    val flags = listOf(false, true)
    "new settings start collapsed" {
        for (full in flags) SyncPanels()[full] shouldBe null
    }
    "search opens only its topic in either mode and repeating a search leaves it open" {
        for (full in flags) for (a in topics) for (b in topics) {
            val s = SyncPanels()
            s.open(full, a.name) shouldBe true
            repeat(2) { s.open(full, b.name) shouldBe true }
            s[full] shouldBe b
            s[!full] shouldBe null
        }
    }
    "restore handles removed sections without changing the other mode" {
        for (k in listOf("OLD", "drive", "", null)) {
            val p = SyncPanels(k, "USB")
            p[false] shouldBe null
            p[true] shouldBe SyncPanels.Area.USB
            p.open(true, "OTHER") shouldBe false
            p[true] shouldBe SyncPanels.Area.USB
        }
    }
    "back first collapses the expanded topic and then exits" {
        for (full in flags) for (a in topics) {
            val s = SyncPanels("USB", "USB")
            s.open(full, a.name)
            s.collapse(full) shouldBe a
            s.collapse(full) shouldBe null
            s[!full] shouldBe SyncPanels.Area.USB
        }
    }
    "tapping an expanded heading collapses it" {
        for (a in topics) for (full in flags) {
            val s = SyncPanels()
            s.open(full, a.name, true)
            s[full] shouldBe a
            s.open(full, a.name, true)
            s[full] shouldBe null
        }
    }
    "mode state survives recreation for every pair of topics" {
        for (a in topics) for (b in topics) {
            val s = SyncPanels(a.name, b.name)
            s[false] shouldBe a
            s[true] shouldBe b
        }
    }
    "six topics are reachable regardless of connections or layout" {
        for (f in flags) for (d in flags) for (u in flags) {
            val order = SyncPanels().order(f, d, u)
            order.size shouldBe 6
            order.toSet() shouldBe topics.toSet()
        }
    }
    "simple puts personal words first and full shows the active route first" {
        for (d in flags) for (u in flags) {
            val first = if (u && !d) SyncPanels.Area.USB else SyncPanels.Area.DRIVE
            SyncPanels().order(false, d, u).first() shouldBe SyncPanels.Area.DICTIONARY
            SyncPanels().order(true, d, u).first() shouldBe first
        }
    }
    "unavailable drive is not a running sync" {
        for (p in flags) {
            zh.drive(false, false, p).contains("暂未找到") shouldBe true
            en.drive(false, false, p).contains("unavailable") shouldBe true
        }
    }
    "installation is not a connection" {
        zh.drive(false, true, false).contains("未连接") shouldBe true
        en.drive(false, true, false).contains("Not connected") shouldBe true
    }
    "no selected USB folder means no automatic checks yet" {
        for (on in flags) for (p in flags) {
            zh.usb(false, on, p).contains("还没选") shouldBe true
            en.usb(false, on, p).contains("No folder") shouldBe true
        }
    }
    "privacy hides automatic timing while paused" {
        for (on in flags) {
            en.drive(true, true, true).contains("Paused") shouldBe true
            zh.usb(true, on, true).contains("已暂停") shouldBe true
            en.usb(true, on, true).contains("15") shouldBe false
        }
    }
    "manual USB differs from timed USB and Drive" {
        en.usb(true, false, false).contains("Manual") shouldBe true
        zh.usb(true, true, false).contains("15") shouldBe true
        en.drive(true, true, false).contains("hourly") shouldBe true
    }
    "all merge rules have separate names and explanations" {
        for (l in listOf(en, zh)) {
            val keys = listOf("RECENT","COUNT","MAXIMUM","unknown")
            keys.map(l::rule).distinct().size shouldBe 4
            keys.map(l::explain).distinct().size shouldBe 4
        }
        zh.rule("COUNT").contains("默认") shouldBe false
        en.rule("RECENT").contains("default") shouldBe true
    }
    "queries match the right topic in either display language" {
        val cases = mapOf(
            "DRIVE" to listOf("Drive", "谷歌硬盘", "wireless sync", "云盘"),
            "USB" to listOf("USB", "交换目录", "cable sync", "数据线"),
            "BACKUP" to listOf("ZIP", "备份", "换手机", "restore backup"),
            "HISTORY" to listOf("同步记录", "交换记录", "last sync"),
            "DICTIONARY" to listOf("自定义短语", "词典", "my phrases"),
            "MERGE" to listOf("选词次数", "合并", "merge rule"),
        )
        for ((name, queries) in cases) for (query in queries) {
            val keys = SyncPanels.Area.valueOf(name).keywords.lowercase()
            query.lowercase().split(" ").all(keys::contains) shouldBe true
        }
    }
    "Drive and USB are separate destinations" {
        SyncPanels.Area.USB.keywords.contains("Drive", true) shouldBe false
        SyncPanels.Area.DRIVE.keywords.contains("USB", true) shouldBe false
    }
})
