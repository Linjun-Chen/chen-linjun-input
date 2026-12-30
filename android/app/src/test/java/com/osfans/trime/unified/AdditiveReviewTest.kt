// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class AdditiveReviewTest : StringSpec({
    val raw = "我们今天先开会 discuss the plan 明天下午再决定"
    val alternate = "我们今天先开会 discuss the overall goals of this project in detail and check the new plan 明天下午再决定"
    fun draft() = requireNotNull(AdditiveReview.request(raw, "auto", 720000, 16000, true, false, false, { true }, { alternate }))
    "only review the exact manual automatic window in eligible editors" {
        for (route in listOf("zh", "en", "x-asr", "auto")) for (flags in 0 until 8) {
            for (samples in listOf(639999, 640000, 640001, 960000, 960001)) {
                DraftReviewTask.eligible(route, samples, 16000, flags and 1 != 0, flags and 2 != 0, flags and 4 != 0) shouldBe
                    (route == "auto" && flags == 3 && samples in 640001..960000)
            }
        }
    }
    "initial draft remains unchanged and acceptance is reversible" {
        draft().use {
            it.preview() shouldBe raw
            it.select(0,true,raw,false,false) shouldBe true
            it.preview() shouldBe alternate
            it.select(0,false,alternate,false,false) shouldBe true
            it.preview() shouldBe raw
        }
    }
    "changes after decoding invalidate pending accept" {
        for (mode in 1..3) {
            val r = draft()
            r.select(0,true,if (mode==1) raw + "!" else raw,mode==2,mode==3) shouldBe false
            r.preview() shouldBe null
            r.proposals().isEmpty() shouldBe true
        }
    }
    "unrequested replay cannot invoke the decoder" {
        AdditiveReview.request(raw, "auto", 720000,16000,false,false,false,{true},{error("decoded")}) shouldBe null
    }
    "short gaps and filler loops cannot slip through alongside a longer change" {
        val before = "明天我们一起出发去上海然后开始讨论 the plan for the evening"
        val rest = "然后开始讨论 the most important aspects of our schedule and options for the plan for the evening"
        for (gap in listOf("外边呢", "oh ya yeah", "oh ya yeah um", "哈哈哈再去", "明天not继续", "新的no办法")) {
            val test = "明天我们一起出发" + gap + "去上海" + rest
            val item = requireNotNull(AdditiveReview.request(before, "auto",720000,16000,true,false,false,{true},{test}))
            item.proposals().size shouldBe 1
            item.select(0, true, before, false, false) shouldBe true
            item.preview() shouldBe "明天我们一起出发去上海" + rest
            item.close()
        }
    }
    "a four character gap can still be recovered" {
        val before = "明天我们一起出发去上海然后开始讨论 the plan for the evening"
        val test = "明天我们一起出发坐高铁再去上海然后开始讨论 the most important aspects of our schedule and options for the plan for the evening"
        val item = requireNotNull(AdditiveReview.request(before, "auto",720000,16000,true,false,false,{true},{test}))
        item.proposals().size shouldBe 2
        item.close()
    }
    "blank recovery still requires accepting the fragment" {
        val r= requireNotNull(AdditiveReview.request("", "auto",720000,16000,true,false,false,{true},{alternate}))
        r.preview() shouldBe ""
        r.select(0,true,"",false,false) shouldBe true
        r.preview() shouldBe alternate
        r.close()
        r.preview() shouldBe null
    }
    val start = "我们准备整理项目计划 please check the report with our team 然后继续讨论"
    val expanded = start.replace("report", "complete report on the project background and review the changes with the entire department before sharing the draft 继续补充研究成果并且说明原因")
    fun compare(text: String = expanded) = AdditiveReview.inspect(start, "auto", 720000, 16000,
        true, false, false, { true }, text)
    "comparison never preselects or commits a replacement" {
        val c = requireNotNull(compare())
        c.comparison() shouldBe expanded
        c.preview() shouldBe start
        c.takeComparison(start, false, false) shouldBe expanded
        c.takeComparison(start, false, false) shouldBe null
        c.preview() shouldBe null
    }
    "edited stale and private editors cannot take a second draft" {
        for (mode in 1..3) {
            val c = requireNotNull(compare())
            c.takeComparison(if (mode == 1) start + "!" else start, mode == 2, mode == 3) shouldBe null
            c.comparison() shouldBe null
        }
    }
    "a proposed insertion and a replacement cannot be stacked" {
        val c = requireNotNull(compare())
        c.select(0, true, start, false, false) shouldBe true
        c.comparison() shouldBe null
        c.takeComparison(c.preview(), false, false) shouldBe null
    }
    "risky changes never offer a second draft or an insertion" {
        for (word in listOf("明天", "下 周", "周一下午", "十一", "陆仟", "１３０", "取消", "unless", "five", "Monday", "never", "cannot")) {
            compare(expanded.replace("project", word)) shouldBe null
        }
    }
    "common phrases with yi and English am are not quantities" {
        for (word in listOf("一起", "一般", "一直", "一下", "一些", "一边", "一样", "I am")) {
            requireNotNull(compare(expanded.replace("project", word))).use {
                it.proposals().size shouldBe 1
                it.comparison() shouldBe expanded.replace("project", word)
            }
        }
    }
    "a second draft is limited to an explicitly requested active review" {
        for (mode in 1..7) {
            AdditiveReview.inspect(start, if (mode==1) "en" else "auto", if (mode==2) 640000 else if (mode==3) 960001 else 720000,
                16000, mode!=4, mode==5, mode==6, { mode!=7 }, expanded) shouldBe null
        }
    }
    "a repeated anchor cannot hide a split denial" {
        val before = "我们准备核对项目安排然后再否认交付材料 please review the project timeline with the team before leaving"
        val other = before.replace("否认", "否补充相关背景以及研究目标确认后继续整理工作安排并详细说明关键原因认")
        AdditiveReview.inspect(before, "auto", 720000, 16000, true, false, false, { true }, other) shouldBe null
    }
    "unmatched numeric or currency edges invalidate a proposed fragment" {
        val body = " on the project background and review the changes made by the entire department before sharing the draft 继续补充研究成果并且说明原因 "
        for (edge in listOf("３２００", "￥", "½", "€", "➀")) {
            for (fragment in listOf(body + edge, edge + body)) {
                compare(start.replace("report", "report" + fragment)) shouldBe null
            }
        }
    }
    "practice comparison is reference only and cannot replace a nonempty draft" {
        val other = start.replace("report", "report about the full background of our ongoing work including the recent discussion of the draft and the progress of the team 研究计划和后续安排都需要详细补充整理")
        val c = requireNotNull(AdditiveReview.practice(start,720000,16000,{true},other))
        c.reference() shouldBe other
        c.preview() shouldBe start
        c.comparison() shouldBe null
        c.proposals().isEmpty() shouldBe true
        c.select(0,true,start,false,false) shouldBe false
        c.takeComparison(start,false,false) shouldBe null
        c.reference() shouldBe null
    }
    "inactive and out of window sessions cannot see a transcript" {
        AdditiveReview.practice(start,720000,16000,{false},expanded) shouldBe null
        AdditiveReview.practice(start,640000,16000,{true},expanded) shouldBe null
        AdditiveReview.practice(start,960001,16000,{true},expanded) shouldBe null
        AdditiveReview.practice(start,720000,16000,{true},start) shouldBe null
    }
    "practice still permits explicit fragment recovery from an empty original" {
        val c = requireNotNull(AdditiveReview.practice("",720000,16000,{true},alternate))
        c.preview() shouldBe ""
        c.select(0,true,"",false,false) shouldBe true
        c.preview() shouldBe alternate
        c.close()
    }
})
