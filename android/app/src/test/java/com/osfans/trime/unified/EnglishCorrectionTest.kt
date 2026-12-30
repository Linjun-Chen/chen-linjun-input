// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import com.osfans.trime.core.CommitProto
import com.osfans.trime.core.RimeMessage
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class EnglishCorrectionTest : StringSpec({
    fun correction(keys: String, result: String) = EnglishCorrection.fromSpace(keys, "$result ")
    val swap = correction("freind", "friend")!!

    "a contraction may add an apostrophe between two letters without taking away the literal spelling" {
        for ((keys, word) in listOf("im" to "I'm", "IM" to "I'm", "Id" to "I'd", "lets" to "let's")) {
            val edit = correction(keys, word)!!
            val anchor = edit.locate(keys, "$word ", keys, keys.length, keys.length, 0)!!
            anchor.from shouldBe 0
            anchor.replacement shouldBe "$keys "
            anchor.matches("$word ", word.length + 1, word.length + 1, 0) shouldBe true
            anchor.matches("$word x", word.length + 1, word.length + 1, 0) shouldBe false
            anchor.matches("$word ", 0, word.length + 1, 0) shouldBe false
        }
    }

    "a two letter acronym or substitution is not a reversible contraction" {
        for ((keys, word) in listOf("it" to "is", "ia" to "I'm", "id" to "ID", "io" to "iOS",
            "ab" to "a'bx", "im" to "'im", "im" to "im'", "a1" to "a'1", "in" to "inn")) {
            correction(keys, word) shouldBe null
        }
        EnglishCorrection.fromSpace("im", "I'm") shouldBe null
    }

    "only one alphabetic spelling change confirmed on Space can be reverted" {
        for ((keys, result) in listOf("freind" to "friend", "affwcts" to "affects", "viines" to "vines",
            "garagn" to "garage", "prolet" to "prolet", "dont" to "don't", "pary" to "party",
            "jhon" to "John", "simplee" to "simple")) {
            (correction(keys, result) != null) shouldBe (keys != result)
        }
        for ((keys, result) in listOf("usb" to "USB", "joh" to "John", "gov" to "government",
            "abc.def" to "abcdef", "b@d" to "bad", "c2t" to "cat", "tst" to "task",
            "it" to "is", "abc" to "a c", "abc" to "ab好", "text" to "text", "abcdef" to "acef",
            "abcdefghijklmnopqr" to "abcdefghijklmnopqs")) {
            correction(keys, result) shouldBe null
        }
        EnglishCorrection.fromSpace("freind", "friend") shouldBe null
        EnglishCorrection.fromSpace("freind", "friend  ") shouldBe null
    }
    "a Space change can carry the original through the message without logging it" {
        val params = arrayOf<Any>(CommitProto("friend "), Unit, true, false, swap)
        val msg = RimeMessage.nativeCreate(4, params) as RimeMessage.CommitTextMessage
        msg.correction shouldBe swap
        msg.toString().contains("freind") shouldBe false
        params[2] = false
        (RimeMessage.nativeCreate(4, params) as RimeMessage.CommitTextMessage).correction shouldBe null
        (RimeMessage.nativeCreate(4, arrayOf(CommitProto("friend "))) as RimeMessage.CommitTextMessage).correction shouldBe null
    }
    "a fresh cursor and an unchanged matching word recover only that word and separator" {
        val pending = swap.locate("freind", "friend ", "my freind", 9, 9, 0)!!
        pending.cursor shouldBe 10
        pending.from shouldBe 3
        pending.replacement shouldBe "freind "
        pending.matches("my friend ", 10, 10, 0) shouldBe true
        pending.matches(" friend ", 8, 8, 2) shouldBe true
        pending.matches("my friend ", 9, 9, 0) shouldBe false
        pending.matches("my friend ", 10, 9, 0) shouldBe false
        pending.matches("my friend x", 10, 10, 0) shouldBe false
        pending.matches("my Friend ", 10, 10, 0) shouldBe false
        pending.matches("my@friend ", 10, 10, 0) shouldBe false
        pending.matches("xx my friend ", 13, 13, 0) shouldBe false
        pending.matches("friend ", 7, 7, 3) shouldBe false
        pending.matches(" friend ", 8, 8, -1) shouldBe false
    }
    "linked tap spacing stays in place and UTF-16 offsets are stable" {
        val pending = swap.locate("freind", " friend ", "😀myfreind", 10, 10, 9)!!
        pending.from shouldBe 14
        pending.cursor shouldBe 21
        pending.matches("😀my friend ", 12, 12, 9) shouldBe true
        val end = correction("viines", "vines")!!.locate("viines", "vines ", "viines!", 6, 6, 0)!!
        end.from shouldBe 0
        end.matches("vines !", 6, 6, 0) shouldBe true
        end.matches("vines ?", 6, 6, 0) shouldBe false
    }
    "reject incomplete boundaries, selected ranges, stale compositions and unknown offsets" {
        for (s in listOf("@freind", "/freind", "_freind", ".freind", "afreind", "-freind")) {
            swap.locate("freind", "friend ", s, 7, 7, 0) shouldBe null
        }
        for (s in listOf("freind@example", "freind/x", "freind.com", "freind2")) {
            swap.locate("freind", "friend ", s, 6, 6, 0) shouldBe null
        }
        swap.locate("freind", "friend ", "freind", 6, 5, 0) shouldBe null
        swap.locate("freind", "friend ", "freind", 6, 6, 4) shouldBe null
        swap.locate("freind", "friend ", "freind", 6, 6, -1) shouldBe null
        swap.locate("freind", "friend ", "friend", 6, 6, 0) shouldBe null
        swap.locate("abcdef", "friend ", "abcdef", 6, 6, 0) shouldBe null
        swap.locate("freind", "friends ", "freind", 6, 6, 0) shouldBe null
        swap.locate("", "friend ", " ", 1, 1, Int.MAX_VALUE) shouldBe null
    }
})
