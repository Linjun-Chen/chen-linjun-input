// SPDX-License-Identifier: MIT
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class BilingualCheckTest : StringSpec({
    val whole = "今天试试 ONE two three four five six seven eight"
    val more = "今天试试这次再加几句 one two three four five six seven eight"
    "pure speech and unchanged drafts stay whole" {
        for (s in listOf("", "    ", "一个可以单独读完的完整句子", "one two three four five six seven eight nine", more)) {
            BilingualCheck.preferSplit(more, s) shouldBe false
        }
    }
    "choose an unmodified draft and compare without case or width" {
        val candidate = more.replace("one", "ＯｎＥ") + "。"
        BilingualCheck.alternative(whole, { candidate }, { false }) shouldBe candidate
        BilingualCheck.preferSplit(whole, more.drop(1)) shouldBe false
    }
    "lost tokens need enough new English, including repeated occurrences" {
        val a = whole + " seven eight"
        BilingualCheck.preferSplit(a, more + " nine ten") shouldBe false
        BilingualCheck.preferSplit(a, more + " nine ten eleven") shouldBe true
    }
    "never trade characters for more English or the reverse" {
        BilingualCheck.preferSplit(more + "明天", more + " one two three four five six seven eight nine") shouldBe false
        BilingualCheck.preferSplit(whole + " nine", more + "明天") shouldBe false
        BilingualCheck.preferSplit(whole, more + "好".repeat(90)) shouldBe false
    }
    "no split after blocking and no partial draft after cancellation" {
        BilingualCheck.alternative(whole, { error("decoded") }, { true }) shouldBe null
        var blocked = false
        BilingualCheck.alternative(whole, { blocked=true; more }, { blocked }) shouldBe null
    }
    "failed second decode never loses the original" {
        BilingualCheck.alternative(whole, { error("unavailable") }, { false }) shouldBe null
        BilingualCheck.alternative(whole, { throw UnsatisfiedLinkError() }, { false }) shouldBe null
        BilingualCheck.alternative(whole, { "" }, { false }) shouldBe null
    }
    "reject excessive text or reduced vocabulary" {
        BilingualCheck.preferSplit(whole, more.repeat(500)) shouldBe false
        BilingualCheck.preferSplit(whole, "好".repeat(15) + " one two three four five six seven eight") shouldBe false
    }
    "short English fragments cannot switch a Mandarin draft" {
        BilingualCheck.preferSplit("测", "今天测试英文短片段 one two three four five don't o’clock") shouldBe false
    }
})
