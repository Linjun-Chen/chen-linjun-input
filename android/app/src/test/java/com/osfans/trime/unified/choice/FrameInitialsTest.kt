// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified.choice

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class FrameInitialsTest : StringSpec({
    val rime = sequenceOf("src/main/assets/rime", "app/src/main/assets/rime")
        .map(::File).first { it.isDirectory }
    val table = "suishen_frame_initials"
    val pairs by lazy {
        File(rime, "$table.txt").readLines().filterNot { it.startsWith("#") }.map { it.split('\t') }
    }

    "the extra phrase lookup is isolated to the end of the Mandarin menu" {
        val schema = File(rime, "rime_ice.custom.yaml").readText()
        val id = "lua_filter@*$table"
        schema.contains("lua_filter@*suishen_local_choice\n    - $id\n") shouldBe true
        schema.contains("user_dict: $table\n    db_class: stabledb\n    enable_completion: false\n    enable_sentence: false") shouldBe true
        for (name in listOf("double_pinyin_flypy.custom.yaml", "melt_eng.schema.yaml")) {
            File(rime, name).readText().contains(table) shouldBe false
        }
    }

    "every code is unique, complete and supported by dictionary readings" {
        val readings = mutableMapOf<Char, MutableSet<Char>>()
        File(rime, "cn_dicts/8105.dict.yaml").forEachLine { line ->
            val parts = line.split('\t')
            if (parts.size >= 2 && parts[0].length == 1 && parts[1].isNotEmpty()) {
                readings.getOrPut(parts[0][0]) { mutableSetOf() }.add(parts[1][0])
            }
        }
        val format = Regex("[bcdfghjklmnpqrstvwxyz]{5,8}")
        pairs.size shouldBe 51228
        val codes = hashSetOf<String>()
        pairs.all { parts ->
            val (w, k, weight) = parts
            weight == "1" && format.matches(k) && w.length == k.length && codes.add(k) &&
                w.indices.all { readings[w[it]]?.contains(k[it]) == true }
        } shouldBe true
    }

    "previous registered initials are reserved" {
        val codes = pairs.mapTo(hashSetOf()) { it[1] }
        val other = rime.listFiles()!!.filter { it.name.endsWith("initials.txt") && it.name != "$table.txt" }
        other.isNotEmpty() shouldBe true
        other.all { file -> file.useLines { lines ->
            lines.none { it.split('\t').getOrNull(1) in codes }
        } } shouldBe true
        val publicIndex = File(rime, "lua/suishen_public_initials_index.lua").readText()
        Regex("[|]([a-z]{4,8})=").findAll(publicIndex).none { it.groupValues[1] in codes } shouldBe true
    }
})
