// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class InitialOrderTest : StringSpec({
    val root = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
    val src = root.resolve("java/com/osfans/trime")
    val service = src.resolve("ime/core/TrimeInputMethodService.kt").readText()
    val settings = src.resolve("unified/UnifiedSettingsActivity.kt").readText()
    val options = src.resolve("unified/InputOptions.kt").readText()
    val engine = root.resolve("assets/rime/lua/suishen_refine_initials.lua").readText()
    "Earlier full choices can be kept in either toolbar only when the feature applies" {
        for (m in 0..255) {
            fun bit(n: Int) = m and n != 0
            val step = TypingTips.wordStep(bit(1), if (bit(2)) 0 else 1, bit(4), bit(8),
                if (bit(16)) 7 else 5, bit(32))
            for (full in listOf(false, true)) {
                val v = TypingTips.orderHint(step, bit(64), full, bit(128))
                (v != null) shouldBe (m and 63 == 31 && !bit(128))
            }
        }
    }
    "Instructions for Full cover both the default and retained order" {
        val on = TypingTips.orderHint(TypingTips.WordStep.READY, true, true, false)!!
        val off = TypingTips.orderHint(TypingTips.WordStep.READY, false, true, false)!!
        for (s in listOf(on.first,on.second)) {
            s.contains("14") shouldBe true
            s.contains('\n') shouldBe false
        }
        off.first.contains("最后一个字") shouldBe true
        off.second.contains("last syllable") shouldBe true
    }
    "Simple can switch without being sent to Full" {
        val simple = TypingTips.orderHint(TypingTips.WordStep.READY,true,false,false)!!
        simple.first.contains("14") shouldBe false
        simple.second.contains("14") shouldBe false
        val block = settings.substringAfter("val orderHint = TypingTips.orderHint(").substringBefore("val teachWord")
        block.contains("InputOptions.setDeferInitials(this, it)") shouldBe true
        block.contains("InputOptions.setShowWholeTerms") shouldBe false
        block.contains("if (fullToolbar || later)") shouldBe true
    }
    "Initial order has a single preference shared by both layouts and cleared by reset" {
        options.contains("getBoolean(\"defer_initials\", false)") shouldBe true
        options.contains("putBoolean(\"defer_initials\", later)") shouldBe true
        options.substringAfter("remove(\"whole_terms\")").contains("remove(\"defer_initials\")") shouldBe true
        service.contains("val deferInitials = wholeTerms &&") shouldBe true
        service.contains("setRuntimeOption(\"_suishen_defer_initials\", deferInitials)") shouldBe true
        engine.contains("get_option(\"_suishen_defer_initials\")") shouldBe true
    }
    "A readiness change never turns the feature back on" {
        for (blocked in TypingTips.WordStep.entries.filter { it != TypingTips.WordStep.READY }) {
            for (later in listOf(false,true)) {
                TypingTips.orderHint(blocked,later,true,false) shouldBe null
                TypingTips.orderHint(blocked,later,false,false) shouldBe null
            }
        }
        val section = settings.substringAfter("val later = InputOptions.deferInitials(this)").substringBefore("val teachWord")
        section.contains("if (orderHint != null)") shouldBe true
        section.contains("InputOptions.setDeferInitials(this, false)") shouldBe false
    }
    "Localized order settings are searchable even without lessons" {
        val line = settings.lineSequence().single { it.contains("typingLink(TypingArea.STREETS, \"用首字母找词\"") }
        for (q in listOf("补全词放后面", "恢复原顺序", "show extra matches later", "original order")) {
            line.contains(q) shouldBe true
        }
        settings.contains("t(\"补全词放后面\", \"Show extra matches later\")") shouldBe true
    }
})
