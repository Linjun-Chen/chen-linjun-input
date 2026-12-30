// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class DraftChoicesTest : StringSpec({
    for (group in listOf("他她它", "的地得", "再在", "做作", "哪那", "已以", "需须", "向像象")) {
        "a choice in $group affects only the requested occurrence and can be undone" {
            for (before in group) {
                val choices = DraftChoices.options(before)
                choices shouldBe group.filter { it != before }
                for (after in choices) for (at in listOf(4,5)) {
                    val text = "$before🧋，$before$before，🙂"
                    val edit = DraftChoices.Edit(4, at, before, after, 42)
                    edit.applies(text, at, at, false, 42) shouldBe true
                    val next = text.replaceRange(4, 5, after.toString())
                    next shouldBe "$before🧋，$after$before，🙂"
                    val revert = edit.undo(43)
                    revert.applies(next, 5, 5, false, 43) shouldBe true
                    revert.applies(next, 5, 5, false, 44) shouldBe false
                    next.replaceRange(revert.index, revert.index + 1, revert.after.toString()) shouldBe text
                }
            }
        }
    }
    "bound the scan across invisible and bidirectional runs without overflowing offsets" {
        for (len in listOf(1,2,12,96,124,256)) {
            for (c in listOf(0, 18, 20, 255, 260)) {
                DraftChoices.glyphWindow(8,8+len,c) shouldBe (8 until 8+len)
            }
        }
        for (n in listOf(257, 400, 4096, Int.MAX_VALUE - 1)) {
            for (c in listOf(0,1,2,35,n-2,n-1,n,n+1)) {
                val r = DraftChoices.glyphWindow(0,n,c)
                (r.count() <= 2) shouldBe true
                r.all { it in 0 until n && (it == c || it == c-1) } shouldBe true
                if (c in 0 until n) (c in r) shouldBe true
            }
        }
        DraftChoices.glyphWindow(0, Int.MAX_VALUE, Int.MAX_VALUE) shouldBe (Int.MAX_VALUE-1 until Int.MAX_VALUE)
        DraftChoices.glyphWindow(1, 1, 1).isEmpty() shouldBe true
        DraftChoices.glyphWindow(0, 2, -1).isEmpty() shouldBe true
    }

    "only a tap on both axes qualifies even without an intervening motion event" {
        DraftChoices.isTap(5f, 1f, 5) shouldBe true
        DraftChoices.isTap(-3f, -5f, 5) shouldBe true
        DraftChoices.isTap(0f, 6f, 5) shouldBe false
        DraftChoices.isTap(6f, 0f, 5) shouldBe false
        DraftChoices.isTap(-6f, -20f, 5) shouldBe false
        DraftChoices.isTap(Float.NaN, 0f, 5) shouldBe false
        DraftChoices.isTap(0f, Float.POSITIVE_INFINITY, 5) shouldBe false
    }
    "a mixed-direction boundary must keep a confirmed hit attached to the selected glyph" {
        for (n in listOf(1, 2, 37, 99, 350)) {
            for (caret in 0..n) {
                for (index in listOf(-1, 0, 1, 22, n - 1, n)) {
                    val actual = DraftChoices.caretForHit(caret, index, n)
                    if (index !in 0 until n || caret == index || caret == index + 1) {
                        actual shouldBe caret
                    } else {
                        actual shouldBe index + 1
                    }
                }
            }
        }
    }
    "the character touched takes precedence even between adjacent choices" {
        for (x in listOf(0f, 9.99f)) {
            DraftChoices.hit(0, x, null, 0f, 10f) shouldBe 0
            DraftChoices.hit(1, x, 0f, 10f, 20f) shouldBe 0
            DraftChoices.hit(1, x, 20f, 10f, 0f) shouldBe 1
        }
        for (x in listOf(10f, 19.99f)) {
            DraftChoices.hit(1, x, 0f, 10f, 20f) shouldBe 1
            DraftChoices.hit(2, x, 10f, 20f, null) shouldBe 1
            DraftChoices.hit(1, x, 20f, 10f, 0f) shouldBe 0
        }
        for (x in listOf(-1f, 20f, 1000f, Float.NaN)) {
            DraftChoices.hit(1, x, 0f, 10f, 20f) shouldBe -1
        }
        DraftChoices.hit(1, 8f, null, 10f, 20f) shouldBe -1
        DraftChoices.hit(1, 12f, 0f, 10f, null) shouldBe -1
    }
    "a moved caret, a pending syllable or a delayed click cannot change a new draft" {
        val action = DraftChoices.Edit(2, 3, '他', '她', 2)
        val s = "🧋他的意见"
        action.applies(s,3,3,false,2) shouldBe true
        action.applies(s,3,3,true,2) shouldBe false
        action.applies(s,2,3,false,2) shouldBe false
        action.applies(s,3,2,false,2) shouldBe false
        action.applies(s,2,2,false,2) shouldBe false
        action.applies(s,3,3,false,3) shouldBe false
        action.applies("🧋它的意见",3,3,false,2) shouldBe false
        action.applies("",3,3,false,2) shouldBe false
        action.copy(after='的').applies(s,3,3,false,2) shouldBe false
        action.copy(after='他').applies(s,3,3,false,2) shouldBe false
        action.copy(caret=4).applies(s,4,4,false,2) shouldBe false
    }
    "arrow direction disambiguates two neighbors and normal prose stays untouched" {
        DraftChoices.adjacent("他的", 1, -1) shouldBe 1
        DraftChoices.adjacent("他的", 1, 1) shouldBe 0
        DraftChoices.adjacent("他的", 0, -2) shouldBe 0
        DraftChoices.adjacent("他的", 2, 2) shouldBe 1
        DraftChoices.adjacent("🎧", 2, 1) shouldBe -1
        DraftChoices.adjacent("他", -1, -1) shouldBe -1
        DraftChoices.adjacent("", 0, 1) shouldBe -1
        DraftChoices.example("他和她都很好。") shouldBe '他'
        DraftChoices.example("早上好。".repeat(30) + "她") shouldBe null
        DraftChoices.example("Hello") shouldBe null
    }
    "practice never takes over another field even with the expected marker" {
        val flags = EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        fun allow(
            own: Boolean = true, uid: Int = 21, target: Int = 21, type: Int = InputType.TYPE_CLASS_TEXT,
            marker: String? = ImeDiagnostics.MAIN_PRACTICE, options: Int = flags,
            field: Int = 3, requested: Int = 3, blocked: Boolean = false,
        ) = PracticeDraft.accepts(own, uid, target, marker, type, options, field, requested, blocked)
        allow() shouldBe true
        allow(own = false) shouldBe false
        allow(uid = -1, target = -1) shouldBe false
        allow(target = 22) shouldBe false
        allow(requested = 1) shouldBe false
        allow(field = 0, requested = 0) shouldBe false
        allow(marker = null) shouldBe false
        allow(marker = "not-practice") shouldBe false
        allow(options = EditorInfo.IME_FLAG_NO_EXTRACT_UI) shouldBe false
        allow(options = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) shouldBe false
        allow(options = flags or EditorInfo.IME_FLAG_FORCE_ASCII) shouldBe false
        allow(blocked = true) shouldBe false
        for (variation in listOf(InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD, InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_URI)) {
            allow(type = InputType.TYPE_CLASS_TEXT or variation) shouldBe false
        }
        allow(type = InputType.TYPE_CLASS_NUMBER) shouldBe false
    }
    "empty means no text on either side and an absolute position of zero" {
        fun current(text: String, offset: Int, a: Int, b: Int) =
            DictationRange.read(text,offset,a,b,DictationRange.CONTEXT)!!.emptyField()
        current("",0,0,0) shouldBe true
        current("",1,0,0) shouldBe false
        current("。",0,0,0) shouldBe false
        current("。",0,1,1) shouldBe false
        current("。",0,0,1) shouldBe false
    }
    "A sample's visibility belongs only to its live practice host" {
        val session = PracticeHost<Any>()
        val old = Any()
        val new = Any()
        session.ready() shouldBe null
        session.visible.value shouldBe false
        session.setShown(new, true)
        session.visible.value shouldBe false
        session.bind(old, true)
        session.ready() shouldBe old
        session.setShown(old, true)
        session.ready() shouldBe null
        session.bind(old, true)
        session.visible.value shouldBe true
        session.bind(new, true)
        session.visible.value shouldBe false
        session.ready() shouldBe new
        session.setShown(old, true)
        session.ready() shouldBe new
        session.setShown(new, true)
        session.unbind(old)
        session.visible.value shouldBe true
        session.setShown(new, false)
        session.ready() shouldBe new
        session.setShown(new, true)
        session.bind(old, false)
        session.ready() shouldBe null
        session.visible.value shouldBe false
        session.bind(new, true)
        session.setShown(new, true)
        session.unbind(new)
        session.visible.value shouldBe false
        session.ready() shouldBe null
    }
    "Only an unchanged sample or the other fixed pronoun offers Retry" {
        for (en in listOf(false, true)) for (mode in listOf(false, true)) {
            for (scheme in listOf("rime_ice", "double_pinyin_flypy")) {
                val coach = PracticeCoach(scheme, en, mode, true, true, canEditDraft = true)
                val goal = PracticeDraft.GOAL
                for (before in listOf(PracticeDraft.EXAMPLE, "它同意了。")) {
                    coach.retry(goal, before, false) shouldBe true
                    coach.retry(goal, before, true) shouldBe false
                    coach.retry(PracticeCoach.FREE, before, false) shouldBe false
                    coach.retry(PracticeCoach.READING, before, false) shouldBe false
                    coach.message(goal, before).contains(if (en) "Retry" else "重试") shouldBe true
                    coach.message(goal, before, true).contains(if (en) "Retry" else "重试") shouldBe false
                    PracticeCoach(scheme, en, mode, true, true).retry(goal, before, false) shouldBe false
                }
                for (edit in listOf("", "他", "他同意了", goal, "他同意了。 ", "他同意了。补充", "它同意了！")) {
                    coach.retry(goal, edit, false) shouldBe false
                    if (edit.isNotEmpty() && edit != goal) coach.confirm(goal, edit, "地铁", false) shouldBe true
                }
            }
        }
    }
    "a mic-free lesson uses a fixed local example and no model" {
        for (en in listOf(false,true)) for (full in listOf(false,true)) for (scheme in listOf("rime_ice","double_pinyin_flypy")) {
            val practice = PracticeCoach(scheme, en, full, true, true, canEditDraft = true)
            val term = PracticeDraft.GOAL
            practice.restore(term) shouldBe term
            practice.choices().count { it.first == term } shouldBe 1
            practice.complete(term, PracticeDraft.EXAMPLE) shouldBe false
            practice.complete(term, term) shouldBe true
            practice.message(term, "").contains(if (en) "Open" else "打开例稿") shouldBe true
            practice.message(term, term).contains(if (en) "Got it" else "打对了") shouldBe true
            val off = PracticeCoach(scheme, en, full, true, true, canEditDraft = false)
            off.restore(term) shouldBe PracticeCoach.FREE
            off.choices().none { it.first == term } shouldBe true
        }
    }
})
