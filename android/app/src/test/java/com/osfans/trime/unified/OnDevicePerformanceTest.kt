// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class OnDevicePerformanceTest : StringSpec({
    val gib = OnDevicePerformance.GIB
    fun eligible(
        mode: String, total: Long = 12 * gib, available: Long = 3 * gib, threshold: Long = gib,
        low: Boolean = false, battery: Int = 80, saving: Boolean = false, heat: Int = 0,
    ) = OnDevicePerformance.eligible(mode, total, available, threshold, low, battery, saving, heat)

    "default and unknown preferences are automatic, with an exact total RAM boundary" {
        OnDevicePerformance.normalize(null) shouldBe "auto"
        OnDevicePerformance.normalize("turbo") shouldBe "auto"
        eligible("turbo", 8 * gib) shouldBe false
        eligible("auto", 10 * gib - 1) shouldBe false
        eligible("auto", 10 * gib) shouldBe true
        eligible("fast", 6 * gib - 1) shouldBe false
        eligible("fast", 6 * gib) shouldBe true
        eligible("standard", 24 * gib) shouldBe false
    }
    for (mode in listOf("auto", "fast")) {
        "$mode refuses memory pressure and preserves the OS reserve" {
            eligible(mode, available = 2 * gib) shouldBe true
            eligible(mode, available = 2 * gib - 1) shouldBe false
            eligible(mode, threshold = 2 * gib + 1) shouldBe false
            eligible(mode, available = 15 * gib) shouldBe false
            eligible(mode, threshold = -1) shouldBe false
            eligible(mode, low = true) shouldBe false
        }
        "$mode never bypasses heat, battery or power saver" {
            eligible(mode, heat = 1, battery = 21) shouldBe true
            for (heat in listOf(-1, 2, 3, 6)) eligible(mode, heat = heat) shouldBe false
            for (level in listOf(Int.MIN_VALUE, 0, 20, 101)) eligible(mode, battery = level) shouldBe false
            eligible(mode, saving = true) shouldBe false
        }
    }
    "reset clears the mode and early loading shares permission and privacy checks" {
        val root = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
            .resolve("java/com/osfans/trime/unified")
        val options = root.resolve("InputOptions.kt").readText().substringAfter("fun reset(")
        options.contains("remove(OnDevicePerformance.KEY)") shouldBe true
        val voice = root.resolve("InlineVoice.java").readText()
        val guard = voice.substringAfter("private boolean warmInBackground()").substringBefore("runtime.preload(")
        for (check in listOf("!hasMic()", "last_response_ms", "!prepareVoiceModels()", "passwordField(editor)",
            "!personalEditor(editor)", "isKeyguardLocked()", "!modelMemoryAvailable()")) {
            guard.contains(check) shouldBe true
        }
        voice.contains("generation == warmGeneration && warmInBackground()") shouldBe true
        OnDevicePerformance.EARLY_MS shouldBe 350
        OnDevicePerformance.STANDARD_MS shouldBe 1500
        val choice = root.resolve("choice/LocalChoice.java").readText()
        choice.contains("BUDGET_MS=28") shouldBe true
        choice.substringAfter("int afterKey(").contains("OnDevicePerformance") shouldBe false
    }
})
