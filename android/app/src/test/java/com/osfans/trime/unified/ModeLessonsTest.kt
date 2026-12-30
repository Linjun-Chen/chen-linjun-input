// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class ModeLessonsTest : StringSpec({
    fun lesson(m: Int, fly: Boolean, full: Boolean, tips: Boolean): TypingTips.MixedLesson {
        fun bit(i: Int) = m and i != 0
        return TypingTips.mixedLesson(bit(1), bit(2), bit(4), bit(8), bit(16), bit(32), bit(64),
            bit(128), fly, full, tips)
    }
    fun coach(en: Boolean, full: Boolean, tips: Boolean, on: Boolean, schema: String = "rime_ice") =
        PracticeCoach(schema, en, full, tips, true, on)
    val cable = PracticeCoach.EXPAND
    "Advice offers exactly the prerequisites that this user needs" {
        for (m in 0..255) {
            fun b(i: Int) = m and i != 0
            val p = lesson(m, false, true, false)
            val en = p.needed?.second.orEmpty()
            en.contains("Mixed terms in lowercase") shouldBe (!b(1) && (b(2) || b(8) || b(16)))
            en.contains("Prioritize brands") shouldBe (!b(4) && (b(8) || b(16) || b(32)))
            en.contains("Prioritize common") shouldBe (b(32) && !b(64))
            p.reviewStreet shouldBe (b(8) && b(1) && b(4) && b(128))
            p.reviewEnglish shouldBe (b(32) && !b(64))
            p.practice shouldBe false
            p.samples.isEmpty() shouldBe true
        }
    }
    "No example asks for an inactive feature or the other keyboard layout" {
        for (m in 0..255) for (fly in listOf(false,true)) {
            fun b(i: Int) = m and i != 0
            val p = lesson(m, fly, true, true)
            p.practice shouldBe (b(1) && b(4))
            for (body in listOf(p.samples.joinToString { it.first }, p.samples.joinToString { it.second })) {
                body.contains("USB 接口") shouldBe (b(1) && b(2))
                body.contains("usbjpk") shouldBe (b(1) && fly)
                body.contains("usbjiek") shouldBe (b(1) && !fly)
                body.contains("googledt") shouldBe (p.practice && b(16))
                body.contains("Govee") shouldBe (b(4) && b(32) && b(64))
                body.contains("blends") shouldBe (p.practice && b(8) && !b(128))
            }
        }
    }
    "Compact mode keeps the same recovery buttons but only one example" {
        for (m in 0..255) for (fly in listOf(false,true)) for (tips in listOf(false,true)) {
            val all = lesson(m, fly, true, tips)
            lesson(m, fly, false, tips) shouldBe all.copy(samples = all.samples.take(1))
        }
    }
    "Expansion lesson cannot leak across a change to Xiaohe" {
        for (id in listOf("rime_ice","double_pinyin_flypy","other")) {
            val c = coach(false,true,true,true,id)
            c.restore(cable) shouldBe if (id == "rime_ice") cable else PracticeCoach.FREE
            c.choices().count { it.first == cable } shouldBe if (id == "rime_ice") 1 else 0
        }
    }
    "Only full mode with a supported configuration advertises expanded typing" {
        for (en in listOf(false,true)) for (full in listOf(false,true)) for (tips in listOf(false,true)) for (on in listOf(false,true)) {
            val c = coach(en,full,tips,on)
            val s = c.message(cable, "")
            s.contains("sjxian") shouldBe true
            s.contains("sjxia and") shouldBe (en && full && tips && on)
            s.contains("sjxia，") shouldBe (!en && full && tips && on)
            s.contains("shujuxian") shouldBe (full && tips && !on)
            s.lines().size shouldBe if (full && tips) 2 else 1
        }
    }
    "A correct word replaces the hint only after composition finishes" {
        for (en in listOf(false,true)) {
            val c = coach(en,true,true,true)
            for (s in listOf("sjxia","山脚下","数据线啊","数据")) {
                c.complete(cable,s) shouldBe false
                c.confirm(cable,s,c.next(cable),false) shouldBe true
            }
            c.message(cable,cable,true) shouldBe c.message(cable,"")
            c.message(cable,cable).lines().size shouldBe 1
            c.message(cable,cable).contains("sjxian") shouldBe false
        }
    }
    "Finish a practice item without showing a contradictory missing-word tip" {
        for (en in listOf(false,true)) {
            val c = coach(en,true,true,true)
            for ((item, _) in c.choices().drop(1)) {
                c.message(item,item).lines().size shouldBe 1
                c.message(item,item).contains(if (en) "Got it" else "打对了") shouldBe true
            }
        }
    }
    "Examples stay inside settings and opening them does not change saved choices" {
        val main = sequenceOf("src/main","app/src/main").map(::File).first { it.isDirectory }
        val s = main.resolve("java/com/osfans/trime/unified/UnifiedSettingsActivity.kt").readText()
        val block = s.substringAfter("fun moreExamples(").substringBefore("val active = typingPanels")
        block.contains("View.GONE") shouldBe true
        block.contains("setStateDescription") shouldBe true
        block.contains("InputOptions.set") shouldBe false
        s.contains("openPractice(PracticeCoach.EXPAND)") shouldBe true
        s.contains("openPractice(PracticeCoach.MIX)") shouldBe true
    }
})
