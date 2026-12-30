// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified.choice

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import java.security.MessageDigest

class DialogueEvidenceTest : StringSpec({
    val rime = sequenceOf("src/main/assets/rime", "app/src/main/assets/rime")
        .map(::File).first { it.isDirectory }
    val model = File(rime, "lua/suishen_dialogue_evidence.lua")
    val content = model.readText()
    val rule = File(rime, "lua/suishen_frame_initials.lua").readText()

    "tiers are unique complete keys with no zh ch sh or alternative spelling promotion" {
        val phrases = File(rime, "suishen_frame_initials.txt").readLines()
            .filterNot { it.startsWith("#") }.map { it.split('\t') }.associate { it[1] to it[0] }
        val tiers = mutableMapOf<String, Int>()
        Regex("""\["([a-z]{2})"\] = "\|([a-z1-3|]+)\|",""").findAll(content).forEach { match ->
            match.groupValues[2].split('|').forEach { item ->
                val code = match.groupValues[1] + item.dropLast(1)
                val phrase = checkNotNull(phrases[code])
                (phrase.length == code.length && code.length in 5..8 &&
                    !Regex("[zcs]h").containsMatchIn(code) && "其它" !in phrase && "其他" !in phrase) shouldBe true
                tiers.put(code, item.last().digitToInt()) shouldBe null
            }
        }
        tiers.size shouldBe 10214
        tiers.values.groupingBy { it }.eachCount() shouldBe mapOf(1 to 2719, 2 to 5968, 3 to 1527)
        val excluded = listOf("价格是多少分", "这个时间有点贵", "餐厅有地铁吗", "地铁到达吗")
        phrases.values.none { it in excluded } shouldBe true
    }

    "pair evidence is a checked set of Chinese glyphs with no source records" {
        val pairs = Regex("""\["([一-鿿])"\] = "([一-鿿]+)",""").findAll(content).toList()
        pairs.sumOf { it.groupValues[2].length } shouldBe 22951
        pairs.all { it.groupValues[2].toSet().size == it.groupValues[2].length } shouldBe true
        MessageDigest.getInstance("SHA-256").digest(model.readBytes())
            .joinToString("") { "%02x".format(it) } shouldBe "4fc138204072106fcc5b76c113dce6009a787e39b39d14a037e216c247f4075d"
    }

    "only a weak generated top result can yield to verified longer initials" {
        listOf("level < 2", "extra._end < 6", "a:sub(1, 3) ~= b:sub(1, 3)",
            "gaps == 0", "same >= extra._end - 1", "level == 3 or gaps >= 2",
            "not preserve and partial(page[7]", "safe and page[1].type == \"sentence\"",
            "item.type:find(\"^user_\")", "base.type:find(\"^user_\")",
            "slot == position", "position = 7").all { rule.contains(it) } shouldBe true
        listOf("commit_text", "set_option(", "io.open", "os.execute").none { rule.contains(it) } shouldBe true
    }

    "ambiguous endings dates and pronouns retain the current leading composition" {
        val stop = "if ambiguous(b) then return false end"
        rule.contains(stop) shouldBe true
        (rule.indexOf(stop) < rule.indexOf("if a:sub(1, 3)")) shouldBe true
        listOf("吗", "么", "吧", "呗", "啦", "了", "呀", "哟", "怎样", "咋样", "在哪里", "在哪了",
            "周", "星期", "礼拜", "三", "四", "他", "她", "它").all { rule.contains("\"$it\"") } shouldBe true
        rule.contains("position = 2") shouldBe true
    }
})
