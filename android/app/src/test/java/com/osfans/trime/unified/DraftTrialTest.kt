// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class DraftTrialTest : StringSpec({
    "Restoring a long draft only changes the copy and can undo once with its selection" {
        val raw = "请确认"
        val input = "Please 🌱 check 预算\n勿转发"
        val restore = DraftRestore()
        restore.available() shouldBe false
        restore.swap(raw, raw, 0, 0) shouldBe null
        val first = requireNotNull(restore.swap(raw, input, input.length, 3))
        first.value shouldBe raw
        first.start shouldBe raw.length
        first.end shouldBe raw.length
        restore.available() shouldBe true
        val undo = requireNotNull(restore.swap(raw, raw, 0, 0))
        undo.value shouldBe input
        undo.start shouldBe input.length
        undo.end shouldBe 3
        restore.available() shouldBe false
        restore.swap(raw, raw, 0, 0) shouldBe null
    }
    "Manual edits and ending an editor discard the previous restore" {
        val restore = DraftRestore()
        restore.swap("now", "before", 0, 2)
        restore.reset()
        restore.swap("now", "now", 0, 0) shouldBe null
        restore.swap("now", "text", 0, 1)
        restore.swap("now", "new", 2, 2)
        requireNotNull(restore.swap("now", "now", 0, 0)).value shouldBe "new"
        DraftRestore().available() shouldBe false
    }
    "Empty drafts and unavailable selections round trip within bounds" {
        for (original in listOf("", "初稿", "draft")) {
            for (input in listOf("", "你好", "hello", "长".repeat(24000))) {
                if (input == original) continue
                val restore = DraftRestore()
                requireNotNull(restore.swap(original, input, -1, Int.MAX_VALUE)).value shouldBe original
                val undo = requireNotNull(restore.swap(original, original, 0, 0))
                undo.value shouldBe input
                undo.start shouldBe input.length
                undo.end shouldBe input.length
            }
        }
    }
    val raw = "我们今天先开会 discuss the plan 明天下午再决定"
    val other = raw + "还要去机场接同事以及准备讲稿 prepare a new edition of this book"
    val risk = other + " postpone the meeting"
    fun draft(alt: String) = requireNotNull(AdditiveReview.practice(raw,720000,16000,{true},alt))
    "opening a comparison never adopts the other draft" {
        val view = draft(other)
        DraftTrial.useful(raw,other) shouldBe true
        DraftTrial.caution(raw,other) shouldBe false
        DraftTrial.stage(view,raw,raw,false,true,true,false) shouldBe null
        view.preview() shouldBe raw
        view.close()
    }
    "critical differences need both independent actions" {
        DraftTrial.caution(raw,risk) shouldBe true
        for (mask in 0..15) {
            val view = draft(risk)
            DraftTrial.stage(view,raw,raw,mask and 1 != 0,mask and 2 != 0,mask and 4 != 0,mask and 8 != 0) shouldBe
                (if (mask == 7) risk else null)
            view.close()
        }
    }
    "a normal explicit trial returns exactly one original pass" {
        val view = draft(other)
        DraftTrial.stage(view,raw,raw,true,false,true,false) shouldBe other
        view.reference() shouldBe null
        DraftTrial.stage(view,raw,raw,true,true,true,false) shouldBe null
    }
    "an edit cannot be lost" {
        val view = draft(other)
        DraftTrial.stage(view,raw,raw+"!",true,true,true,false) shouldBe null
        DraftTrial.stage(view,"","",true,true,true,false) shouldBe null
        view.close()
    }
    "an expired session stays closed" {
        var active = true
        val view = requireNotNull(AdditiveReview.practice(raw,720000,16000,{active},risk))
        active = false
        DraftTrial.stage(view,raw,raw,true,true,true,false) shouldBe null
        active = true
        DraftTrial.stage(view,raw,raw,true,true,true,false) shouldBe null
    }
    "comparison channels do not expose a direct insert" {
        val view = draft(risk)
        view.preview() shouldBe raw
        view.comparison() shouldBe null
        view.takeComparison(raw,false,false) shouldBe null
        DraftTrial.stage(view,raw,raw,true,true,true,false) shouldBe null
    }
    "reject empty and identical drafts" {
        for (s in listOf("",raw,null,"呀".repeat(800))) DraftTrial.useful(raw,s) shouldBe false
        DraftTrial.stage(null,raw,raw,true,true,true,false) shouldBe null
    }
    "key facts are protected in both directions" {
        for (term in listOf("删除订单", "下个月", "暂停同步", "归还", "推迟", "港幣", "ＣＮＹ", "in January",
                "postpone it", "discarded", "was refused", "disable it", "revoke access", "withdrew", "half", "every week")) {
            DraftTrial.caution(raw,other + " " + term) shouldBe true
            DraftTrial.caution(other + " " + term,raw) shouldBe true
        }
    }
})
