// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import java.io.IOException
import java.nio.file.Files

class SelfTestOverviewTest : StringSpec({
    val miss = """{"input":"kaimen","expect":"开门","rank":3}"""
    val part = """"cases":3,"first_candidate_count":2,"top_seven_count":3,"failures":[$miss]"""
    val fixed = """{$part}"""

    "old results without percentile or speech metadata are still readable" {
        val overview = SelfTestOverview.parse(fixed)!!
        overview shouldBe SelfTestOverview(3, 2, 3, null, listOf("开门" to "kaimen"), false)
        overview.describe { zh, _ -> zh }.contains("3 句，2 句排第一") shouldBe true
        overview.describe { _, en -> en }.contains("2 of 3 ranked first") shouldBe true
    }

    "count tests independently but offer the same word and spelling only once" {
        val input = """{$part,"holdout_v2":$fixed,"holdout":$fixed,"inline_mixed":$fixed,
            "voice":{"audio":{"status":"complete","human_recordings":12}}}"""
        SelfTestOverview.parse(input) shouldBe SelfTestOverview(12, 8, 12, 12, listOf("开门" to "kaimen"), false)
    }

    "do not label unavailable data as zero, success, or a failed phrase" {
        for (text in listOf("", "{", "null", "[]", "{}", """{"cases":0,"first_candidate_count":0}""",
            """{"cases":1,"first_candidate_count":2,"failures":[$miss]}""",
            """{"cases":"2","first_candidate_count":1}""")) {
            SelfTestOverview.parse(text) shouldBe null
        }
        val legacy = SelfTestOverview.parse("""{"holdout":$fixed,"cases":10,"first_candidate_count":2,
            "inline_mixed":false,"voice":{"audio":{"status":"error","human_recordings":5}}}""")!!
        legacy.topSeven shouldBe null
        legacy.partial shouldBe true
        legacy.audio shouldBe null
        legacy.describe { _, en -> en }.contains("top seven") shouldBe false
    }

    "offer only well-formed missed phrases which the phrase editor accepts" {
        val rows = """[null,{},{"input":"abc","expect":null},{"input":"bad code","expect":"开门"},
            {"input":"x","expect":"ok","rank":1},{"input":"x","expect":"test\ntext"},
            {"input":"x","expect":"${"a".repeat(129)}"},$miss]"""
        val overview = SelfTestOverview.parse("""{"cases":10,"first_candidate_count":2,"failures":$rows}""")!!
        overview.phrases shouldBe listOf("开门" to "kaimen")
        val all = SelfTestOverview.parse("""{"cases":1,"first_candidate_count":1,"failures":[$miss]}""")!!
        all.phrases shouldBe emptyList()
        all.describe { zh, _ -> zh }.contains("短语") shouldBe false
    }

    "a canonical private root alias works and an empty folder is not an error" {
        val temp = Files.createTempDirectory("self-check").toRealPath().toFile()
        val storage = SelfTestStorage(File(temp, "alias/.."))
        try {
            storage.reports().isEmpty() shouldBe true
            storage.folder(true) shouldBe File(temp, "keyboard-checks")
            storage.reports().isEmpty() shouldBe true
            SelfTestStorage(temp, legacy = true).folder() shouldBe File(temp, "ime-selftest")
        } finally {
            File(temp, "keyboard-checks").delete()
            temp.delete()
        }
    }

    "unrelated, impossible and incomplete timestamps never mask a valid recent report" {
        val temp = Files.createTempDirectory("self-check").toRealPath().toFile()
        val storage = SelfTestStorage(temp)
        val names = listOf("report-20240229-182400.json", "report-20230131-000000.json", "other.json",
            "report-20260131-250000.json", "report-20260101-120000.json.tmp", "report-20250229-090700.json")
        val dir = storage.folder(true)
        try {
            names.forEach { File(dir, it).writeText("{}") }
            storage.reports().map { it.first.name } shouldBe names.take(2)
        } finally {
            names.forEach { File(dir, it).delete() }
            dir.delete()
            temp.delete()
        }
    }

    "a file in the directory slot is an actual storage problem" {
        val temp = Files.createTempDirectory("self-check").toRealPath().toFile()
        val storage = SelfTestStorage(temp)
        val slot = File(temp, "keyboard-checks")
        try {
            slot.writeText("leave in place")
            (runCatching { storage.folder(true) }.exceptionOrNull() is IOException) shouldBe true
            (runCatching { storage.reports() }.exceptionOrNull() is IOException) shouldBe true
            slot.readText() shouldBe "leave in place"
        } finally {
            slot.delete()
            temp.delete()
        }
    }
})
