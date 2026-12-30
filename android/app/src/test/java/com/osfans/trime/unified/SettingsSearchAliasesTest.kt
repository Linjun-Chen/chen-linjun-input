// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class SettingsSearchAliasesTest : StringSpec({
    var taps = 0
    fun index(en: Boolean): List<Setting> {
        fun entry(zh: String, english: String, help: HelpTopic? = null) =
            Setting(if (en) english else zh, "Settings", help = help) { taps++ }
        return List(20) {
            Setting("Example $it", "Advanced", "品牌 Google Drive model 语音 模型 直接写入") { taps++ }
        } + listOf(
            entry("检查短句中的杂音", "Check short clips for noise", HelpTopic.REVIEW),
            entry("直接写入与确认", "Direct insertion and confirmation", HelpTopic.REVIEW),
            entry("在键盘上方显示拼音", "Show Pinyin above the keyboard", HelpTopic.PINYIN),
            entry("长段听写", "Long dictation", HelpTopic.LONG),
            entry("长按空格", "Hold the spacebar", HelpTopic.SHORT),
            entry("剪贴板", "Clipboard", HelpTopic.CLIP),
            entry("识别语言", "Speech language"),
            entry("离线增强包", "Offline packs"),
            entry("找品牌、地名和机场", "Find brands, places and airports"),
            entry("用首字母找词", "Find words by initials"),
        ) + SyncPanels.Area.entries.map {
            Setting(if (en) it.en else it.zh, "Sync", it.keywords, shortcut = it.name) { taps++ }
        }
    }

    "everyday queries and shortcuts use existing rows in either language" {
        val cases = mapOf(
            "在键盘上方显示拼音" to listOf("打字上面那行", "怎么把上面那行拼音关掉？", "ＰＹＬ", "pinyin bar"),
            "长段听写" to listOf("听写", "说一大段", "TX", "tingxie", "dictation"),
            "长按空格" to listOf("长按说话", "按住空格说话", "ＰＴＴ", "push-to-talk", "hold spacebar"),
            "直接写入与确认" to listOf("听写确认", "确认插入", "review dictation"),
            "检查短句中的杂音" to listOf("没检测到人声", "没有听清", "background noise"),
            "识别语言" to listOf("中英混说", "兼容收音", "speech-to-text", "mic"),
            "离线增强包" to listOf("增强", "增强包", "模型", "语音模型", "zqb", "MODEL", "model offline"),
            "找品牌、地名和机场" to listOf("找品牌", "品牌", "机场代码", "pinpai", "brands", "PP"),
            "用首字母找词" to listOf("简拼", "首字母", "jp", "initials"),
            "剪贴板" to listOf("剪切板", "复制历史", "jtb", "clipboard"),
        )
        val zh = index(false)
        for (en in listOf(true, false)) {
            val rows = index(en)
            for ((title, queries) in cases) {
                val expected = rows[zh.indexOfFirst { it.title == title }]
                for (query in queries) {
                    val result = SettingsSearch.find(rows, query)
                    result.direct shouldBe expected
                    result.items.first() shouldBe expected
                    result.problem shouldBe null
                }
            }
        }
        taps shouldBe 0
    }

    "device migration and sync methods stay separate" {
        val rows = index(false)
        for ((route, queries) in mapOf(
            "BACKUP" to listOf("手机搬家", "换手机怎么迁移", "hsj", "move to new phone"),
            "DRIVE" to listOf("跟电脑同步", "换手机同步", "zdtb", "Ｇｏｏｇｌｅ　Ｄｒｉｖｅ", "sync google drive"),
            "USB" to listOf("用数据线同步", "wired sync", "ＵＳＢ－同步"),
            "HISTORY" to listOf("同步日志", "没同步上", "同步状态", "sync status"),
        )) {
            for (query in queries) SettingsSearch.find(rows, query).direct?.key shouldBe route
        }
        SettingsSearch.find(rows, "备份常用语").problem shouldBe GuideTask.BACKUP
        SettingsSearch.find(rows, "Google Drive 品牌").direct shouldBe null
        taps shouldBe 0
    }

    "one spelling edit suggests a row without selecting an action" {
        val rows = index(false)
        for (q in listOf("clipbaord", "clipbord", "clipboaard", "clipboerd")) {
            val result = SettingsSearch.find(rows, q)
            result.items.single().help shouldBe HelpTopic.CLIP
            result.direct shouldBe null
            result.problem shouldBe null
        }
        for (q in listOf("clipxxard", "reseet", "backupp", "usv", "???", "PP".repeat(100))) {
            SettingsSearch.find(rows, q).items shouldBe emptyList()
        }
        val exact = Setting("clipbaord", "Example") { taps++ }
        SettingsSearch.find(rows + exact, "clipbaord").items shouldBe listOf(exact)
        taps shouldBe 0
    }

    "back from search restores the voice detail and typing trail in the original mode only" {
        for (full in listOf(true, false)) for (page in listOf("VOICE", "KEYBOARD", "SYNC", "ADVANCED")) {
            val sync = SyncPanels()
            val voice = VoicePanels()
            val typing = TypingPanels()
            val visit = SearchVisit<String>()
            sync.open(full, "BACKUP")
            voice.open(full, "RECORDING")
            voice.open(!full, "TERMS")
            typing.select(full, TypingArea.WORDS)
            typing.follow(full, TypingArea.MIXED)
            typing.select(!full, TypingArea.STREETS)
            visit.enter(page, full, sync, "增强", 30, 82, voice, typing, 61, 99)
            sync.open(full, "USB")
            voice.open(full, "SHORT")
            typing.select(full, TypingArea.NEXT)
            val saved = requireNotNull(visit.back(sync, voice, typing))
            saved.page shouldBe page
            saved.query shouldBe "增强"
            listOf(saved.settingsY, saved.resultsY, saved.syncY, saved.voiceY) shouldBe listOf(30, 82, 61, 99)
            sync[full] shouldBe SyncPanels.Area.BACKUP
            voice[full] shouldBe VoicePanels.Area.RECORDING
            voice[!full] shouldBe VoicePanels.Area.TERMS
            typing[full] shouldBe TypingArea.MIXED
            typing.previous(full) shouldBe TypingArea.WORDS
            typing[!full] shouldBe TypingArea.STREETS
            visit.back(sync, voice, typing) shouldBe null
        }
    }

    "leaving empty panels returns to overviews without saving a query" {
        val sync = SyncPanels()
        val voice = VoicePanels()
        val typing = TypingPanels()
        val visit = SearchVisit<String>()
        visit.enter("KEYBOARD", true, sync, "", 0, 0, voice, typing)
        voice.open(true, "RECOGNITION")
        typing.select(true, TypingArea.NEXT)
        visit.back(sync, voice, typing)
        voice[true] shouldBe null
        typing[true] shouldBe null
        visit.active shouldBe false
    }

    "a stable key survives relabeling and missing options do not create results" {
        val row = Setting("Downloads", "Advanced", shortcut = "PACKS") { taps++ }
        SettingsSearch.find(listOf(row), "增强包").direct shouldBe row
        SettingsSearch.find(emptyList(), "增强包").items shouldBe emptyList()
        SettingsSearch.find(emptyList(), "增强包").direct shouldBe null
        val unrelated = Setting("模型示例", "Example", "增强包") { taps++ }
        SettingsSearch.find(listOf(unrelated), "增强包").direct shouldBe null
        taps shouldBe 0
    }
})
