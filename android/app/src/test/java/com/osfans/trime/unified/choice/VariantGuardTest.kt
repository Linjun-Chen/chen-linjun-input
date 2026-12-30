// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified.choice

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class VariantGuardTest : StringSpec({
    val rime = sequenceOf("src/main/assets/rime", "app/src/main/assets/rime")
        .map(::File).first { it.isDirectory }
    val lua = File(rime, "lua/suishen_frame_initials.lua").readText()

    "alternate spellings are checked only in high-priority dialogue additions" {
        val flags = Regex("""\["([a-z]+)"\]=true""")
            .findAll(File(rime, "lua/suishen_dialogue_heads.lua").readText())
            .map { it.groupValues[1] }.toSet()
        val affected = File(rime, "suishen_frame_initials.txt").readLines()
            .filterNot { it.startsWith("#") }.map { it.split('\t') }
            .filter { it[1] in flags && ("其它" in it[0] || "其他" in it[0]) }
            .map { it[1] }.toSet()
        affected shouldBe setOf("myqtdwtl", "myqtsql", "wmyqtwtl")
    }

    "exact text comparison leaves original commits and other words unmodified" {
        val repeat = lua.substringAfter("local function repeated(").substringBefore("function M.func(")
        repeat.contains("item.text == alternate") shouldBe true
        repeat.contains("extra.text:gsub(\"其它\", \"其他\")") shouldBe true
        repeat.contains("extra.text:gsub(\"其他\", \"其它\")") shouldBe true
        Regex("""(?:extra|item)\.text\s*=(?!=)""").containsMatchIn(repeat) shouldBe false
        repeat.contains("yield(item)") shouldBe true
        repeat.contains("yield(alternate)") shouldBe false
    }
})
