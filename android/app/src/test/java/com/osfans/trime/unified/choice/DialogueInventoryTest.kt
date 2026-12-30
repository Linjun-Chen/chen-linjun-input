// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified.choice

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import java.security.MessageDigest

class DialogueInventoryTest : StringSpec({
    val root = sequenceOf("src/main/assets", "app/src/main/assets").map(::File).first { it.isDirectory }
    val rime = File(root, "rime")
    val rule = File(rime, "lua/suishen_frame_initials.lua").readText()
    val flags = Regex("""\["([a-z]+)"\]=true""").findAll(
        File(rime, "lua/suishen_dialogue_heads.lua").readText()).map { it.groupValues[1] }.toList()
    val pairs by lazy { File(rime, "suishen_frame_initials.txt").readLines()
        .filterNot { it.startsWith("#") }.map { it.split('\t') } }

    "only explicitly reviewed new flags may request the second slot" {
        flags.size shouldBe 623
        flags.distinct().size shouldBe flags.size
        val words = pairs.associateBy { it[1] }
        words.size shouldBe 51228
        flags.all { it in words && !Regex("[zcs]h").containsMatchIn(it) } shouldBe true
    }

    "the preconditions retain the default, learned words and ordinary input modes" {
        listOf("position = 2", "if lead(page[1], extra, level, pairs) then position = 1", "slot == position", "page[1].type == \"sentence\"", "partial(page[7], extra._end)",
            "base.type ~= item.type", "base.text ~= item.text", "item.text == extra.text",
            "_suishen_private", "_suishen_disable_sentence_alternatives", "traditionalization", "ascii_mode",
            "ctx.caret_pos ~= #code", "seg.start ~= 0", "pos == 7").all { rule.contains(it) } shouldBe true
        rule.contains("commit_text(") shouldBe false
    }

    "the dialogue assets have pinned checksums and a source notice" {
        val assets = mapOf("suishen_frame_initials.txt" to "6387e1d5a978353c0377a2dc85e7cb9623e2cd6a8ecf7c025c374db7593b7c28",
            "lua/suishen_dialogue_heads.lua" to "96c078c1e1d47d46cdcdf00677a1a78c6f85d78e8b8e557902bed92bfdf72ce3", "lua/suishen_frame_initials.lua" to "351da4b27dac204b840e7d791c6f3ae6d3d3ccb02083a70b123222cf370f63fc")
        for ((path, digest) in assets) {
            MessageDigest.getInstance("SHA-256").digest(File(rime, path).readBytes())
                .joinToString("") { "%02x".format(it) } shouldBe digest
        }
        val text = File(root, "licenses/risawoz.txt").readText()
        listOf("GEM/RiSAWOZ", "creativecommons.org/licenses/by/4.0/", "Quan").all { text.contains(it) } shouldBe true
    }
})
