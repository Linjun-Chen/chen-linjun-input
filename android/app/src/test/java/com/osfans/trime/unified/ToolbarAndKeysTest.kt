// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import java.security.MessageDigest
import java.math.BigInteger

// Test-only reader. The fingerprints are from the previous executable Lua
// dictionaries, including the order of alternatives and promotion eligibility.
internal object PackedMixedFixture {
    data class Row(val key: String, val names: List<String>, val promote: Boolean)
    val names = listOf("rime_ice", "double_pinyin_flypy")
    private val src = sequenceOf("src", "app/src").map(::File).first { it.resolve("main/assets").isDirectory }
    private val source = src.resolve("main/assets/rime/lua/suishen_bilingual_keys.lua").readText()
    private val labels = Regex("\"([^\"]+)\"").findAll(
        source.substringAfter("local labels = {\n").substringBefore("\n}")
    ).map { it.groupValues[1] }.toList().also { require(it.size == 5715 && it.distinct().size == it.size) }

    private fun unpack(layout: String): Map<String, Row> {
        val map = linkedMapOf<String, Row>()
        val text = source.substringAfter("    $layout = {\n").substringBefore("\n    },")
        val letters = Regex("[a-z]{4,31}")
        for (line in text.lines()) {
            val prefix = line.substringAfter("[\"").substringBefore("\"]")
            val tokens = line.substringAfter(" = \"").substringBeforeLast("\"")
            require(prefix.length == 3 && tokens.startsWith('|') && tokens.endsWith('|'))
            for (part in tokens.drop(1).dropLast(1).split('|')) {
                val key = prefix + part.substringBefore(':')
                val value = part.substringAfter(':')
                val set = value.removePrefix("+").split(',').map { labels[it.toInt() - 1] }
                require(set.size in 1..2 && letters.matches(key))
                require(map.put(key, Row(key, set, value.startsWith('+'))) == null)
            }
        }
        return map
    }
    val tables = names.associateWith(::unpack)
    val all = tables.values.flatMap { it.values }
    fun legacy(layout: String, common: Boolean = false): List<Pair<String, String>> {
        val id = if (common) "common" else layout
        val keys = src.resolve("test/resources/bilingual_sources.txt").readLines()
            .single { it.startsWith("$id ") }.substringAfter(' ').split(' ')
        return keys.map { it to tables.getValue(layout).getValue(it).names.single() }
    }
    fun hash(layout: String): String {
        val hash = MessageDigest.getInstance("SHA-256")
        for ((k, v) in tables.getValue(layout).toSortedMap()) {
            val line = k + "\t" + (if (v.promote) "+" else "") + v.names.joinToString("|") + "\n"
            hash.update(line.toByteArray(Charsets.UTF_8))
        }
        return BigInteger(1, hash.digest()).toString(16).padStart(64, '0')
    }
}

class ToolbarAndKeysTest : StringSpec({
    "All mixed codes match the original full Pinyin table" {
        PackedMixedFixture.tables.getValue("rime_ice").size shouldBe 43624
        PackedMixedFixture.hash("rime_ice") shouldBe "6a474774305ec95c847cdfcecdec3c6890b2c0360c73d3a482c6b3e60f1c1ae4"
    }
    "All mixed codes match the original Xiaohe table" {
        PackedMixedFixture.tables.getValue("double_pinyin_flypy").size shouldBe 54033
        PackedMixedFixture.hash("double_pinyin_flypy") shouldBe "94366f378e193e8b4e00bf715ba4c35d18bb10d4ca9c1c9bca9e006c8bed6d4a"
        PackedMixedFixture.legacy("double_pinyin_flypy", true) shouldBe PackedMixedFixture.legacy("rime_ice", true)
    }
    "All toolbar orders keep selected rows above the remaining options" {
        val ids = ToolbarChoices.options.drop(1)
        fun visit(prefix: List<String>): Int {
            val draft = ToolbarDraft(prefix)
            draft.rows() shouldBe prefix + (ids - prefix.toSet())
            ToolbarChoices.restore(ToolbarChoices.encode(prefix), null) shouldBe prefix
            for (id in ids) for (step in -1..1) {
                val from = prefix.indexOf(id)
                val move = from >= 0 && step != 0 && (from + step) in prefix.indices
                draft.shift(id, step)
                draft.canUndo() shouldBe move
                if (move) {
                    draft.order shouldBe prefix.toMutableList().also { it.add(from + step, it.removeAt(from)) }
                    draft.rows().take(prefix.size) shouldBe draft.order
                    draft.undo()
                }
                draft.order shouldBe prefix
                draft.canUndo() shouldBe false
            }
            return 1 + (ids - prefix.toSet()).sumOf { visit(prefix + it) }
        }
        visit(emptyList()) shouldBe 65
    }
    "Clearing or moving one row never loses a previous selection" {
        val original = ToolbarChoices.standard
        val draft = ToolbarDraft(original)
        draft.shift(original.last(), -1)
        val moved = draft.order
        draft.change(emptyList())
        draft.rows() shouldBe ToolbarChoices.options.drop(1)
        draft.shift(original.first(), 1)
        draft.undo()
        draft.order shouldBe moved
        draft.undo()
        draft.order shouldBe original
        draft.shift(original.first(), 2)
        draft.canUndo() shouldBe false
    }
    "Simple mode names an empty slot and keeps its own choice" {
        for (en in listOf(true, false)) {
            val empty = ToolbarChoices.simpleTitle("", en)
            empty shouldBe (if (en) "Leave empty (default)" else "中间留空（默认）")
            ToolbarChoices.simpleTitle("unknown", en) shouldBe empty
            for (id in ToolbarChoices.options.drop(1)) {
                ToolbarChoices.simpleTitle(id, en) shouldBe ToolbarChoices.title(id, en)
                ToolbarChoices.tools(false, id) shouldBe listOf(id)
            }
        }
    }
    "Street help explains spelling the ending only in address mode" {
        for (q in listOf("路名最后一个字打全", "路名补最后一个字", "street ending", "street final syllable")) {
            ProblemGuide.resolve(q) shouldBe GuideTask.STREET
        }
        for (s in listOf(GuideTask.STREET.tipZh, GuideTask.STREET.tipEn)) s.contains("wklu") shouldBe true
        for (m in 0..2) for (s in TypingTips.streets(m).toList()) s.contains("wklu") shouldBe (m != 0)
    }
})
