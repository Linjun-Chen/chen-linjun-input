// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class ExpandedInitialsTest : StringSpec({
    val main = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
    val lua = main.resolve("assets/rime/lua")
    fun readGroups(file: String) = buildMap<String,List<String>> {
        for (line in lua.resolve(file).readLines().filter { it.startsWith("[\"") }) {
            val prefix = line.substring(2,4)
            for (hit in Regex("""\|([a-z])=([^|]+)""").findAll(line)) {
                val key = prefix + hit.groupValues[1]
                containsKey(key) shouldBe false
                put(key,hit.groupValues[2].split("~"))
            }
        }
    }
    val common by lazy { readGroups("suishen_common_heads.lua") }
    val whole by lazy { readGroups("suishen_whole_keys.lua") }
    "Protect only ambiguous three-initial groups" {
        common.keys.all { it.matches(Regex("[bcdfghjklmnpqrstwxyz]{3}")) && whole.getValue(it).size > 1 } shouldBe true
        whole.count { it.key.matches(Regex("[bcdfghjklmnpqrstwxyz]{3}")) && it.value.size > 1 } shouldBe 3404
    }
    "Store frequent words once per protected reading" {
        common.values.sumOf { it.size } shouldBe 9081
        common.all { (k,v) -> v.size in 1..3 && v.distinct() == v && v.none { it in whole.getValue(k) } } shouldBe true
    }
    "Ready text explains how to see more in both modes" {
        for (examples in listOf(true,false)) {
            val (zh,en) = TypingTips.extraWord(TypingTips.WordStep.READY, examples)
            zh.contains("展开") shouldBe true
            en.contains("Expand") shouldBe true
        }
    }
    "Keep example-free help on one line" {
        val (zh,en) = TypingTips.extraWord(TypingTips.WordStep.READY, false)
        listOf(zh,en).all { s -> '\n' !in s && s.none(Char::isDigit) && "kdg" !in s } shouldBe true
    }
    "Keep actionable help specific to the active setting" {
        for (s in TypingTips.WordStep.entries.filterNot { it == TypingTips.WordStep.READY }) {
            val (zh,en) = TypingTips.extraWord(s,true)
            zh.contains("展开") shouldBe false
            en.contains("Expand") shouldBe false
        }
    }
    "Existing help searches still point to the renamed option" {
        val screen = main.resolve("java/com/osfans/trime/unified/UnifiedSettingsActivity.kt").readLines()
        val link = screen.single { "typingLink(" in it && "用首字母找词" in it }
        listOf("打首字母时多给一个词","One more word for initials","展开候选","Find words by initials").all { it in link } shouldBe true
    }
})
