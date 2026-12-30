// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import com.osfans.trime.core.CandidateProto
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class ReadingAlternativeTest : StringSpec({
    "Only a direct tap can select an optional reading" {
        val choice = CandidateProto("她今天回来", "\u001freading", "4")
        choice.isReadingAlternative shouldBe true
        choice.sourceLabel shouldBe "同音备选"
        choice.rankingText shouldBe ""
        choice.displayComment shouldBe ""
        choice.text shouldBe "她今天回来"
        choice.needsAnotherPick shouldBe false
    }

    "Hiding labels changes neither ranking nor output" {
        val choice = CandidateProto("它跑远了", "\u001freading-hidden", "5")
        choice.isReadingAlternative shouldBe true
        choice.sourceLabel shouldBe null
        choice.displayComment shouldBe ""
        choice.rankingText shouldBe ""
        choice.text shouldBe "它跑远了"
    }

    "Native sentences, saved phrases and ordinary comments still vote" {
        for (comment in listOf("", "reading", "\u001fuser:10", "\u001fsentence", "\u001fphrase", "ta\u001freading")) {
            val native = CandidateProto("她准备好了", comment, "2")
            native.isReadingAlternative shouldBe false
            native.rankingText shouldBe native.text
        }
    }
})
