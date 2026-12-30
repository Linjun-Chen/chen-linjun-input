// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class ReadingTipTest : StringSpec({
    val main = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
    val lua = main.resolve("assets/rime/lua")
    val book = lua.resolve("suishen_whole_keys.lua").useLines { ChineseTermBook.read(it) }
    val hints = lua.resolve("suishen_one_syllable.lua").useLines { ReadingTip.read(it) }
    fun tip(key: String, text: String) = hints.tip(book.search(key).first { it.text == text }, book)

    "Names sharing four initials get their own letter sequences" {
        tip("zkyz", "折扣原则") shouldBe ReadingTip.Choice("zkyze", 3, "ze", "zhe kou yuan ze")
        tip("zkyz", "折扣因子") shouldBe ReadingTip.Choice("zkyzi", 3, "zi", "zhe kou yin zi")
        tip("zkyz", "真空压铸") shouldBe ReadingTip.Choice("zkyaz", 2, "ya", "zhen kong ya zhu")
    }
    "Spell out a middle character" {
        tip("yssd", "运输速度") shouldBe ReadingTip.Choice("yshusd", 1, "shu", "yun shu su du")
        tip("dcsj", "单程时间") shouldBe ReadingTip.Choice("dchengsj", 1, "cheng", "dan cheng shi jian")
    }
    "Keep sh when a single s would be ambiguous" {
        tip("abbs", "哀兵必胜") shouldBe ReadingTip.Choice("aibbsh", 0, "ai", "ai bing bi sheng")
    }
    "No tip for an unknown term with familiar letters" {
        hints.tip(MixedWordBook.Row("自己造词", "zkyz", "", ""), book) shouldBe null
    }
    "Unrelated English, three letter and mixed words keep the old instructions" {
        hints.tip(MixedWordBook.Row("Hello", "hello", "", ""), book) shouldBe null
        hints.tip(book.search("kdg").first(), book) shouldBe null
        hints.tip(MixedWordBook.Row("USB接口", "usbjk", "", ""), book) shouldBe null
    }
    "Skip incomplete or ambiguous data, including offsets into the separate idiom list" {
        val row = book.search("zkyz").first()
        for (record in listOf("aaaa10", "aaaaA3", "aaaa19", "aaa", "abaa11")) {
            val data = sequenceOf("tails={[\"e\"]=\"a\"},", "[\"zk\"]=\"|yz=$record|\",")
            ReadingTip.read(data).tip(row, book) shouldBe null
        }
    }
    "Finder uses the same settings gate and does not load the table on the UI thread" {
        val ui = main.resolve("java/com/osfans/trime/unified/UnifiedSettingsActivity.kt").readText()
            .substringAfter("fun findMixedWord()")
        ui.contains("val readyForWord = TypingTips.wordStep(") shouldBe true
        ui.contains("val canShowReading = expandedTips && readyForWord") shouldBe true
        ui.contains("val canPracticeHere = readyForWord &&") shouldBe true
        ui.contains("if ((canShowReading || (canPracticeHere && !PrivacyControls.enabled)) && han != null)") shouldBe true
        ui.substringBefore("ReadingTip.read(it)").substringAfterLast("val table = try")
            .contains("withContext(Dispatchers.IO)") shouldBe true
        ui.contains("if (split == 0 && note != null)") shouldBe true
    }

    "Three-character names distinguish the middle syllable" {
        tip("bjx", "边境线") shouldBe ReadingTip.Choice("bjingx", 1, "jing", "bian jing xian")
        tip("bjx", "边界线") shouldBe ReadingTip.Choice("bjiex", 1, "jie", "bian jie xian")
    }
    "The first and last characters can be expanded" {
        tip("shb", "审核表") shouldBe ReadingTip.Choice("shenhb", 0, "shen", "shen he biao")
        tip("yyl", "拥有量") shouldBe ReadingTip.Choice("yyliang", 2, "liang", "yong you liang")
    }
    "All new spelling tips resolve to a single three-character name" {
        val seen = mutableSetOf<String>()
        val keys = lua.resolve("suishen_whole_keys.lua").readLines().filter { it.startsWith("[\"") }
        for (line in keys) {
            for (suffix in Regex("""\|([a-z])=""").findAll(line)) {
                val key = line.substring(2, 4) + suffix.groupValues[1]
                for (entry in book.search(key)) {
                    val choice = hints.tip(entry, book) ?: continue
                    val sounds = choice.full.split(' ')
                    check(sounds.size == 3 && choice.index in 0..2 && entry.text.length == 3)
                    check(sounds.map { it.first() }.joinToString("") == key && choice.syllable == sounds[choice.index])
                    check(choice.keys == key.replaceRange(choice.index, choice.index + 1, choice.syllable))
                    check(seen.add(choice.keys))
                }
            }
        }
        seen.size shouldBe 9433
    }
    "Three syllables cannot accept four-character hints or a foreign word" {
        val row = book.search("bjx").first { it.text == "边境线" }
        for (record in listOf("aaa!34", "aaa!30", "aaaa32", "aaa!3", "axz!32")) {
            val data = sequenceOf("tails={[\"ian\"]=\"a\"},", "[\"bj\"]=\"|x=$record|\",")
            ReadingTip.read(data).tip(row, book) shouldBe null
        }
        hints.tip(MixedWordBook.Row("保健卡", "bjx", "", ""), book) shouldBe null
    }
})
