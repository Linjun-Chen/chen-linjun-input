// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import com.osfans.trime.core.CandidateActions
import com.osfans.trime.core.CandidateProto
import com.osfans.trime.core.CandidateRevision
import com.osfans.trime.core.CandidateTicket
import com.osfans.trime.core.Candidates
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class CandidateActionsTest : StringSpec({
    fun native(text: String) = CandidateProto(text, "", "")
    fun option(text: String) = CandidateProto(text, "\u001freading", "")
    val first = native("他已经回来了")
    val page = listOf(first, native("他已"), native("她已"), option("她已经回来了"), option("它已经回来了"))

    "A long press uses real first-page offsets, never synthesizes text" {
        val choices = CandidateActions.alternatives(page, first.text)
        choices.map { it.index } shouldBe listOf(3, 4)
        choices.map { it.title(true) } shouldBe listOf("换成「她」", "换成「它」")
        choices.map { it.title(false) } shouldBe listOf("Use 她", "Use 它")
    }

    "An alias, a changed first choice or a choice outside the first page has no shortcut" {
        CandidateActions.alternatives(page, "她已经回来了").size shouldBe 0
        CandidateActions.alternatives(listOf(first, option("她马上回来")), first.text).size shouldBe 0
        CandidateActions.alternatives(List(7) { first } + option("她已经回来了"), first.text).size shouldBe 0
        CandidateActions.alternatives(page.drop(3), "她已经回来了").size shouldBe 0
    }

    "The final item on each supported page is selectable but no item crosses the page boundary" {
        for (size in listOf(5, 7, 9)) {
            val slot = option("她已经回来了")
            val last = List(size - 1) { first } + slot
            val next = List(size) { first } + slot
            CandidateActions.alternatives(last, first.text, size).single().index shouldBe size - 1
            CandidateActions.alternatives(next, first.text, size).size shouldBe 0
            CandidateActions.Panel(0, last, false, true, true, size).choices.single().index shouldBe size - 1
            CandidateActions.Panel(0, next, true, false, true, size).choices.size shouldBe 0
        }
        for (invalid in listOf(0, 1, 4, 6, 8, 10, Int.MAX_VALUE)) {
            CandidateActions.alternatives(page, first.text, invalid).size shouldBe 0
        }
    }

    "No shortcuts for incomplete, unrelated or ordinary unmarked candidates" {
        val other = CandidateProto("她已经回来了", "\u001emore\u001e［ta］", "")
        CandidateActions.alternatives(listOf(first, other), first.text).size shouldBe 0
        CandidateActions.alternatives(listOf(first, native("它已经回来了")), first.text).size shouldBe 0
        CandidateActions.alternatives(listOf(native("他对她笑"), option("她对她笑")), "他对她笑").size shouldBe 0
        CandidateActions.alternatives(listOf(native("弹吉他"), native("弹吉它")), "弹吉他").size shouldBe 0
    }

    "Repeated references have a count and are not duplicated" {
        val list = listOf(native("他拿起他的书"), option("她拿起她的书"), option("她拿起她的书"))
        val choice = CandidateActions.alternatives(list, list.first().text).single()
        choice.title(true) shouldBe "两处换成「她」"
        choice.title(false) shouldBe "Use 她 in both places"
    }

    "The page identity must be current, even with identical contents" {
        val screen = Candidates.Paged(candidates = page.toTypedArray())
        val revision = CandidateRevision(screen)
        revision.displays(screen) shouldBe true
        revision.displays(screen.copy()) shouldBe false
        CandidateRevision().displays(screen) shouldBe false
        val ticket = CandidateTicket(revision)
        ticket.matches(CandidateRevision(screen)) shouldBe false
        ticket.matches(revision) shouldBe true
        ticket.cancel()
        ticket.matches(revision) shouldBe false
    }

    "Origins follow the chosen UI language without showing hidden metadata" {
        page[3].sourceLabel(false) shouldBe "Same pronunciation"
        CandidateProto("你好", "\u001fuser:1", "2").sourceLabel(false) shouldBe "Learned word · picked once"
        CandidateProto("你好", "\u001fuser:8", "2").sourceLabel(false) shouldBe "Learned word · picked 8 times"
        CandidateProto("你好", "\u001freading-hidden", "2").sourceLabel(false) shouldBe null
        CandidateProto("你好", "\u001fdictionary", "2").sourceLabel(false) shouldBe "Dictionary"
        CandidateProto("你好", "\u001fphrase", "2").sourceLabel(false) shouldBe "Personal phrase"
        CandidateProto("你好", "\u001fsentence", "2").sourceLabel(false) shouldBe "Sentence suggestion"
    }
})
