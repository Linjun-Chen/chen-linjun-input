// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import com.osfans.trime.core.CandidateActions
import com.osfans.trime.core.CandidateProto
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class CandidatePanelTest : StringSpec({
    val first = CandidateProto("他今天过来", "\u001fsentence", "")
    val next = CandidateProto("她今天过来", "\u001freading-hidden", "")
    val last = CandidateProto("它今天过来", "\u001freading", "")
    val entries = listOf(first, next, last)

    "Practice shows one compact note and a primary selection even without alternate choices" {
        val panel = CandidateActions.Panel(0, listOf(first), true, false, true)
        panel.choose shouldBe "选用「他今天过来」"
        panel.close shouldBe "关闭"
        panel.choices.isEmpty() shouldBe true
        panel.note shouldBe "此处不记词频"
        panel.canForget shouldBe false
    }

    "English and Chinese actions keep their exact candidate positions and read back the full change" {
        val panel = CandidateActions.Panel(0, entries, false, true, true)
        panel.note shouldBe "Sentence suggestion · Learning is off here"
        panel.choices.map { it.index } shouldBe listOf(1, 2)
        panel.choices.map { it.description(first.text, false) } shouldBe
            listOf("Use 她, 她今天过来", "Use 它, 它今天过来")
        panel.choices.first().description(first.text, true) shouldBe "换成「她」，她今天过来"
        panel.canForget shouldBe false
    }

    "Only a learnable native entry can have a removal confirmation" {
        val panel = CandidateActions.Panel(1, entries, true, false, false)
        panel.note shouldBe ""
        panel.canForget shouldBe true
        panel.choices.isEmpty() shouldBe true
        (panel.forget == panel.confirm) shouldBe false
        CandidateActions.Panel(2, listOf(last), true, true, false).canForget shouldBe false
        CandidateActions.Panel(3, listOf(next), false, true, false).canForget shouldBe false
    }

    "Long labels or narrow windows switch to stacked actions before clipping" {
        CandidateActions.sideBySide(208, listOf(98, 100), 8) shouldBe true
        CandidateActions.sideBySide(207, listOf(98, 100), 8) shouldBe false
        CandidateActions.sideBySide(208, listOf(70, 108), 8) shouldBe false
        CandidateActions.sideBySide(0, listOf(1, 1), 8) shouldBe false
        CandidateActions.sideBySide(500, listOf(1), 8) shouldBe false
        CandidateActions.sideBySide(500, listOf(0, 10), -4) shouldBe false
    }
})
