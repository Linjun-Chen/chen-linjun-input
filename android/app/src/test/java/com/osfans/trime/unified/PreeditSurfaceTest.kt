// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class PreeditSurfaceTest : StringSpec({
    val rime = sequenceOf("src/main/assets/rime", "app/src/main/assets/rime")
        .map(::File).first { it.isDirectory }
    val theme = File(rime, "bridge.trime.yaml").readText().replace("\r\n", "\n")
    val preedit = theme.substringAfter("\npreedit:\n").substringBefore("\n\n")

    "the pinyin bubble masks editor text without changing the upstream theme defaults" {
        val alphas = preedit.lines().filter { it.startsWith("  alpha: ") }
        alphas.single().substringAfter(':').trim().toFloat() shouldBe 1f
    }
    "both palettes use the same solid surface for pinyin and the candidate row" {
        val palettes = theme.substringAfter("\npreset_color_schemes:\n")
        for (key in listOf("default", "dark")) {
            val section = palettes.substringAfter("  $key:\n").lineSequence()
                .takeWhile { it.startsWith("    ") }.toList()
            fun value(k: String) = section.single { it.startsWith("    $k: ") }.substringAfter(": ").trim()
            val surface = value("text_back_color")
            surface.matches(Regex("0x[0-9a-fA-F]{6}")) shouldBe true
            value("candidate_background") shouldBe surface
            (value("text_color") != surface) shouldBe true
        }
    }
})
