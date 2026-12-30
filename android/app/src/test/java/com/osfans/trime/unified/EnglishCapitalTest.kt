// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import java.security.MessageDigest

class EnglishCapitalTest : StringSpec({
    val file = sequenceOf("src/main/assets/rime", "app/src/main/assets/rime")
        .map(::File).first { it.isDirectory }.resolve("lua/suishen_english_spelling.lua")
    val filter = file.readText()

    "ship the audited capital filter" {
        MessageDigest.getInstance("SHA-256").digest(file.readBytes())
            .joinToString("") { "%02x".format(it) } shouldBe "f2a9304f54677b5e14783978079c00e0d18d4415af2be584f163e5e9e9b2319f"
    }

    "explicit capitals keep the real candidate for learning" {
        val block = filter.substringAfter("local function emit_capital").substringBefore("local function rank_capitals")
        block.contains("not learned(candidate)") shouldBe true
        block.contains("ShadowCandidate(candidate, candidate.type, label, candidate.comment)") shouldBe true
        block.contains("candidate._end == #raw") shouldBe true
        block.contains("commit_text") shouldBe false
    }

    "only ordinary letter prefixes can activate this behavior" {
        val rule = filter.substringAfter("if standalone and not correct and not prefixes").substringBefore("publish_initial_capital(input, raw, env)")
        rule.contains("not preferred") shouldBe true
        rule.contains("^[A-Z][a-z][a-z]+$") shouldBe true
        rule.contains("not ctx:get_option(\"_suishen_disable_english_completion\")") shouldBe true
    }

    "all bundled English tables are ordered for binary lookup" {
        val tables = mapOf(
            "english_spelling.tsv" to 164004,
            "english_prefix.tsv" to 13524,
            "english_ambiguous_exact.tsv" to 13,
        )
        val valid = Regex("[a-z]+")
        for ((name, expected) in tables) {
            var last = ""
            var count = 0
            requireNotNull(file.parentFile).resolve(name).forEachLine { line ->
                if (line.startsWith("#")) {
                    require(count == 0)
                } else {
                    val key = line.substringBefore('\t')
                    require(key.matches(valid) && key > last && line.substringAfter('\t', "").isNotEmpty())
                    last = key
                    count++
                }
            }
            count shouldBe expected
        }
    }

    "rank only existing alternatives beyond the first candidate" {
        val rank = filter.substringAfter("local function rank_capitals").substringBefore("local function publish_initial_capital")
        rank.contains("for i = 2, #rows do") shouldBe true
        rank.contains("candidate.start == 0 and candidate._end == #raw and not learned(candidate)") shouldBe true
        rank.contains("Candidate(") shouldBe false
        rank.contains("commit_text") shouldBe false
    }

    "corrections retain literals and title case only for longer supported words" {
        val scope = filter.substringAfter("local protected = ").substringBefore("return M")
        scope.contains("correct == raw or env.prefixes[raw:lower()]") shouldBe true
        scope.contains("not ctx:get_option(\"_suishen_disable_english_completion\")") shouldBe true
        scope.contains("publish_correction(raw, correct, candidate.text)") shouldBe true
        scope.contains("emit_capital(candidate, raw, prefix, seen, #candidate.text <= #raw)") shouldBe true
    }
})
