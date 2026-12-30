// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class LongSpellingTest : StringSpec({
    val root = sequenceOf("src/main/assets/rime", "app/src/main/assets/rime")
        .map(::File).first { it.isDirectory }
    fun text(name: String) = File(root, "lua/suishen_$name.lua").readText()
    val spelling = text("long_spelling")
    val filter = text("spelling")
    val composer = text("compose")

    "the pronunciation table permits counting complete sounds by vowel runs" {
        val all = Regex("""\["([a-z]+)"\]=""").findAll(text("readings")).map { it.groupValues[1] }.toList()
        all.size shouldBe 398
        all.forEach {
            Regex("[aeiou]+").findAll(it).count() shouldBe 1
            it.matches(Regex("[bcdfghjklmnpqrstvwxyz][a-z]{1,5}")) shouldBe true
        }
    }

    "isolated long spelling only adds candidates to the guarded filter" {
        val parts = spelling + filter + composer
        listOf("commit_text(", "push_input(", "set_option(", "update_userdict(", "io.open(", "os.execute(",
            "getContext(", "os.getenv(").none { it in parts } shouldBe true
        (filter.indexOf("yield(first)") in 1 until filter.indexOf("suishen_long_spelling")) shouldBe true
        filter.contains("if not safe(item, #raw)") shouldBe true
        filter.contains("page[7].type == \"phrase\"") shouldBe true
        listOf("double_pinyin_flypy.custom.yaml", "melt_eng.schema.yaml").forEach {
            File(root, it).readText().contains("long_spelling") shouldBe false
        }
    }

    "ambiguous parses and unmeasured mixed margins cannot be promoted" {
        listOf("paths(1, size) ~= 1", "runs < 3 or runs > 8", "expected > 8",
            "matches(guess, code, pin)", "gap and gap >= 240", "nil, full)").all { it in spelling } shouldBe true
        composer.contains("if single and allowed then") shouldBe true
        composer.contains("if paths[1].weak then return end") shouldBe true
        text("constrained").contains("model.rank(code, nil, checkpoint)") shouldBe true
    }
})
