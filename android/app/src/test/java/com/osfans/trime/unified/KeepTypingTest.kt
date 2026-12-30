// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class KeepTypingTest : StringSpec({
    val goal = PracticeCoach.REFINE
    fun coach(en: Boolean = false, full: Boolean = true, tips: Boolean = true, scheme: String = "rime_ice") =
        PracticeCoach(scheme, en, full, tips, false)
    "Only show the extra letter exercise on full Pinyin" {
        for (id in listOf("rime_ice", "double_pinyin_flypy", "unknown")) {
            val c = coach(scheme = id)
            c.choices().count { it.first == goal } shouldBe if (id == "rime_ice") 1 else 0
            c.restore(goal) shouldBe if (id == "rime_ice") goal else PracticeCoach.FREE
        }
    }
    "Simple mode gives one short instruction and no extra examples" {
        for (en in listOf(false, true)) for (tips in listOf(false, true)) {
            val c = coach(en, false, tips)
            val hint = c.message(goal, "")
            hint.lines().size shouldBe 1
            hint.contains("nmzh") shouldBe true
            hint.contains("nuomizhou") shouldBe false
            c.message(goal, "nmz", true) shouldBe hint
        }
    }
    "Full mode shows a fallback only when examples are enabled" {
        for (en in listOf(false, true)) for (tips in listOf(false, true)) {
            val hint = coach(en, true, tips).message(goal, "")
            hint.contains("nmzh") shouldBe true
            hint.contains("nuomizhou") shouldBe tips
            hint.lines().size shouldBe if (tips) 2 else 1
        }
    }
    "The exercise does not turn a partial match into success" {
        val c = coach()
        listOf("nmz", "nmzh", "糯米", "糯米粥啊", "糯米纸").forEach {
            c.complete(goal, it) shouldBe false
            c.confirm(goal, it, c.next(goal), false) shouldBe true
        }
        c.complete(goal, goal) shouldBe true
        c.message(goal, goal, true) shouldBe c.message(goal, "")
        c.message(goal, goal).contains("打对了") shouldBe true
    }
    "Instructions use only the selected language and keep the full word visible" {
        for (en in listOf(false, true)) {
            val c = coach(en)
            c.message(goal, "").contains(goal) shouldBe true
            c.message(goal, "").contains("Type nmz") shouldBe en
            c.message(goal, "").contains("接着打") shouldBe !en
            c.choices().single { it.first == goal }.second.contains("nmzh") shouldBe true
        }
    }
    "Disabled and unrelated settings do not advertise the extra-letter shortcut" {
        for (step in TypingTips.WordStep.entries) for (tips in listOf(false,true)) {
            val (zh, en) = TypingTips.extraWord(step, tips)
            for (s in listOf(zh,en)) s.contains("nmzh") shouldBe (tips && step == TypingTips.WordStep.READY)
        }
    }
    "Practice opens directly and uses the same guarded picker" {
        val root = sequenceOf("src/main","app/src/main").map(::File).first { it.isDirectory }
        val screen = root.resolve("java/com/osfans/trime/unified/UnifiedSettingsActivity.kt").readText()
        screen.contains("examples && wordStep == TypingTips.WordStep.READY") shouldBe true
        screen.contains("openPractice(PracticeCoach.REFINE)") shouldBe true
        screen.contains("choose(coach.restore(prompt))") shouldBe true
    }
    "Compact instructions keep the no-deletion fallback in both languages" {
        val (zh,en) = TypingTips.extraWord(TypingTips.WordStep.READY,false)
        zh.contains("不用删") shouldBe true
        en.contains("keep typing") shouldBe true
        for (s in listOf(zh,en)) s.contains('\n') shouldBe false
    }
})
