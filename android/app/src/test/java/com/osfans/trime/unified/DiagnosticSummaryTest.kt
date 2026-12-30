// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class DiagnosticSummaryTest : StringSpec({
    val main = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }.canonicalFile
    val src = main.resolve("java/com/osfans/trime")
    val app = src.resolve("unified")
    val build = "1.0.0-beta.536"

    "no material from a previous measurement in a new session" {
        val prior = SessionMetrics()
        prior.insertion(2, 0, 21)
        prior.backspace()
        prior.speech(500)
        prior.page()
        val fresh = SessionMetrics()
        fresh.snapshot().empty shouldBe true
        prior.snapshot().empty shouldBe false
        DiagnosticSummary.encode(build, 35, null, null, fresh.snapshot()) shouldBe
            """{"v":2,"build":"1.0.0-beta.536","android_sdk":35}"""
    }

    "count a direct insertion without confusing it with a wrong first choice" {
        val session = SessionMetrics()
        session.insertion(5, null, null)
        session.insertion(2, 0, 20)
        session.insertion(3, 2, 41)
        session.insertion(1, -1, null)
        session.insertion(0, 0, 0)
        session.insertion(-2, 0, 0)
        session.backspace()
        session.page()
        val totals = session.snapshot()
        totals.commits shouldBe 4
        totals.ranked shouldBe 2
        totals.first shouldBe 1
        totals.backspaces shouldBe 1
        totals.characters shouldBe 11L
        totals.pages shouldBe 1
        totals.insert shouldBe SessionMetrics.Timing(2, 41)
    }

    "retain a bounded count of latencies, discarding impossible measurements" {
        val session = SessionMetrics()
        session.frame(true, -1, 600_001)
        session.frame(false, null, -2)
        session.snapshot().empty shouldBe true
        for (i in 1L..250L) session.frame(true, i, i + 2)
        session.frame(false, 999, 4)
        session.snapshot().start shouldBe SessionMetrics.Timing(200, 230)
        session.snapshot().show shouldBe SessionMetrics.Timing(200, 232)
        session.snapshot().preDraw shouldBe SessionMetrics.Timing(1, 4)
    }

    "capture only aggregate numeric measures from legacy nested reports" {
        val sensitive = "fake-private-phrase"
        val replay = """{"schema":"$sensitive","cases":20,"top_seven_count":16,"first_candidate_count":13,
            "samples":[{"got":"$sensitive"}],"failures":["$sensitive"],"recordings":"$sensitive",
            "holdout_v2":{"cases":2,"failures":[{"input":"$sensitive"}],"p95_ms":6.5},
            "voice":{"raw":"$sensitive","text_pass":7,"audio":{"human_recordings":8,"scores":{"all":{
              "asr_edits":1,"reference_tokens":78,"phrases":"$sensitive"}}}}}"""
        val deploy = """{"ok":true,"warnings":1,"ts":999999,"warning_details":[{"path":"$sensitive"}]}"""
        val output = DiagnosticSummary.encode(build, 35, replay, deploy, null)
        val root = Json.parseToJsonElement(output).jsonObject
        root.keys shouldBe setOf("v", "build", "android_sdk", "self_test", "deploy")
        root.getValue("deploy").jsonObject.keys shouldBe setOf("ok", "warnings")
        val result = root.getValue("self_test").jsonObject
        result.getValue("voice").jsonObject.keys shouldBe setOf("text_pass", "human_recordings", "reference_tokens", "asr_edits")
        result.getValue("holdout_v2").jsonObject.getValue("p95_ms").jsonPrimitive.content shouldBe "6.5"
        for (key in listOf(sensitive, "999999", "samples", "failures", "schema", "events", "warning_details")) {
            output.contains(key) shouldBe false
        }
    }

    "reject text masquerading as an allowed number or version" {
        val replay = """{"cases":"123456","top_seven_count":-8,"first_candidate_count":1.5,"p95_ms":600001,"holdout":[],"voice":{"facts_pass":{"a":"value"}}}"""
        val deploy = """{"ok":"true","warnings":"0","elapsed_ms":4000000}"""
        DiagnosticSummary.encode("beta-private", -1, replay, deploy, null) shouldBe
            """{"v":2,"self_test":{"fixed":{},"voice":{}},"deploy":{}}"""
    }

    "aggregate counters never include the sequence of keystrokes or timings" {
        val trial = SessionMetrics()
        trial.speech(20)
        trial.speech(34)
        trial.insertion(5, 1, 40)
        val output = DiagnosticSummary.encode(build, 35, "broken", "[]", trial.snapshot())
        val root = Json.parseToJsonElement(output).jsonObject
        root.keys shouldBe setOf("v", "build", "android_sdk", "session")
        root.getValue("session").jsonObject.getValue("voice").jsonObject.toString() shouldBe """{"samples":2,"p90_ms":34}"""
        output.contains("[") shouldBe false
    }

    "typing diagnostics are not granted text or a persistent event stream" {
        val program = app.resolve("ImeDiagnostics.kt").readText()
        for (key in listOf("put(\"text\"", "put(\"key\"", "put(\"raw\"", "put(\"final\"", "put(\"candidates\"",
            "newJournal(", "recordsText", "formatted: String", "raw: String", "text: String",
            "getBoolean(CAPTURE", "putBoolean(TEXT", "putBoolean(CAPTURE", "recentRedactedEvents")) {
            program.contains(key) shouldBe false
        }
        for (key in listOf("PrivacyControls.enabled", "TYPE_TEXT_VARIATION_PASSWORD", "TYPE_NUMBER_VARIATION_PASSWORD",
            "IME_FLAG_NO_PERSONALIZED_LEARNING", "current.enabled", "options = Options(", "remove(CAPTURE).remove(TEXT)")) {
            program.contains(key) shouldBe true
        }
    }

    "private test reports have no public write destination without an explicit picker" {
        val files = app.resolve("DiagnosticFiles.kt").readText()
        files.contains("noBackupFilesDir") shouldBe true
        files.contains("openOutputStream") shouldBe false
        files.contains("resolver.insert") shouldBe false
        files.substringBefore("fun clear()").contains("MediaStore.Downloads.") shouldBe false
        files.contains("OWNER_PACKAGE_NAME") shouldBe true
        val screen = app.resolve("DiagnosticsActivity.kt").readText()
        screen.contains("DiagnosticSummary.encode(") shouldBe true
        screen.contains("ActivityResultContracts.CreateDocument") shouldBe true
        for (key in listOf("saveExport(", "Build.MODEL", "Build.MANUFACTURER", "recordsText", "textSwitch", "recentRedactedEvents")) screen.contains(key) shouldBe false
    }

    "old raw-log actions and wide file provider roots stay removed" {
        val application = src.resolve("TrimeApplication.kt").readText()
        for (s in listOf("Timber.plant(", "Log.println(", "stackTraceToString(", "CRASH_STACK_TRACE")) application.contains(s) shouldBe false
        val manifest = main.resolve("AndroidManifest.xml").readText()
        manifest.contains("androidx.core.content.FileProvider") shouldBe false
        manifest.contains(".unified.GifFileProvider") shouldBe true
        main.resolve("res/xml/unified_gif_paths.xml").readText().contains("path=\"keyboard-gifs/\"") shouldBe true
        main.resolve("res/xml").walk().filter { it.isFile && it.extension == "xml" }.forEach {
            it.readText().contains("<root-path") shouldBe false
        }
        for (name in listOf("ui/main/LogActivity.kt", "daemon/RimeDaemon.kt", "ui/main/DeveloperFragment.kt")) {
            val text = src.resolve(name).readText()
            for (forbidden in listOf("logcat", "getStringExtra", "clearLog(", "currentLog", "STACK_TRACE")) text.contains(forbidden) shouldBe false
        }
    }
})
