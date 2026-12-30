// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified.choice

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import java.security.MessageDigest

class CharacterComposerTest : StringSpec({
    val root = sequenceOf("src/main/assets", "app/src/main/assets").map(::File).first { it.isDirectory }
    val dir = File(root, "rime/lua")
    val model = File(dir, "suishen_char_context.lua")
    val decoder = File(dir, "suishen_compose.lua")
    val rule = File(dir, "suishen_frame_initials.lua").readText()

    "offline composer ships audited data and credits" {
        val checks = mapOf(
            model to "7384788bc59420d5fa393feab284abd6c83c0ff98a6014a539e5016f32d7dbbe",
            decoder to "406b7dab3cd26b8ffcfc98f39c5009c30f31af430c122b54c72e2a65f4e28123"
        )
        checks.forEach { (file, expected) ->
            MessageDigest.getInstance("SHA-256").digest(file.readBytes())
                .joinToString("") { "%02x".format(it) } shouldBe expected
        }
        val notice = File(root, "licenses/dialogue-composer.txt").readText()
        listOf("CrossWOZ", "RiSAWOZ", "Apache", "creativecommons.org").all { it in notice } shouldBe true
        File(root, "licenses/crosswoz-LICENSE.txt").length() shouldBe 11357L
    }

    "every public transition row has the expected shape and a unique address" {
        val rows = mutableSetOf<String>()
        var edges = 0
        var buckets = 0
        fun accept(word: String, data: String) {
            require(rows.add(word) && word.length in 1..3)
            require(data.length >= 4 && data.take(4).all { it.code in 35..90 })
            require((data.length - 4) % 4 == 0)
            var key = 'a'
            for (i in 4 until data.length step 4) {
                require(data[i] >= key && data[i] in "bcdfghjklmnpqrstvwxyz")
                key = data[i]
                require(data[i + 1] in '一'..'鿿' && data[i + 2].code in 35..90 && data[i + 3].code in 35..90)
                edges++
            }
        }
        model.forEachLine { line ->
            if (line.startsWith("[\"")) {
                accept(line.substring(2, 3), line.substringAfter("]=\"").substringBefore('"'))
            } else if (line.startsWith("\"|")) {
                val block = line.substringAfter('"').substringBefore('"')
                block.split('|').filter { it.isNotEmpty() }.forEach { record ->
                    val key = record.substringBefore('~')
                    val bytes = key.toByteArray().map { it.toInt() and 255 }
                    val hash = bytes[1] * 100003 + bytes[2] * 7919 + bytes[4] * 101 + bytes[5] * 1009 +
                        (bytes.getOrNull(7) ?: 0) * 131 + (bytes.getOrNull(8) ?: 0) * 13
                    require(hash % 8191 == buckets)
                    accept(key, record.substringAfter('~'))
                }
                buckets++
            }
        }
        buckets shouldBe 8191
        rows.size shouldBe 61034
        edges shouldBe 199543
        rows.contains("〇〇〇") shouldBe true
    }

    "rank only at the caret in eligible Mandarin menus with no direct hit" {
        val safe = listOf("ctx.caret_pos ~= #code", "seg.start ~= 0", "ctx:get_option(\"ascii_mode\")",
            "_suishen_private", "_suishen_disable_sentence_alternatives", "traditionalization",
            "code_to_compose", "eligible and #page >= 7", "partial(page[7]", "gap >= 400",
            "if ambiguous(b) then return false end", "if c.text == text then return end")
        safe.all { it in rule } shouldBe true
        val sources = decoder.readText() + rule
        listOf("io.open", "os.execute", "commit_text(", ":set_option(", "os.getenv").none { it in sources } shouldBe true
        listOf("double_pinyin_flypy.custom.yaml", "melt_eng.schema.yaml").forEach {
            File(root, "rime/" + it).readText().contains("suishen_frame_initials") shouldBe false
        }
    }
})
