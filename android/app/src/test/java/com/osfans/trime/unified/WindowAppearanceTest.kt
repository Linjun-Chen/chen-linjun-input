// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import com.osfans.trime.data.prefs.AppPrefs
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class WindowAppearanceTest : StringSpec({
    "a cold auxiliary process has no preference singleton and still resolves the system theme" {
        AppPrefs.activeUiMode() shouldBe null
        for (system in listOf(false, true)) {
            for (input in listOf(null, "", "invalid", "AUTO")) {
                WindowAppearance.resolve(input, system) shouldBe system
            }
        }
    }

    "an explicit choice wins over the system across rotations" {
        for (system in listOf(true, false, true)) {
            WindowAppearance.resolve("DARK", system) shouldBe true
            WindowAppearance.resolve("LIGHT", system) shouldBe false
        }
    }

    "all isolated screen launchers carry a theme without requiring the main process" {
        val main = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }.canonicalFile
        val root = main.resolve("java/com/osfans/trime")
        for ((file, screen) in listOf(
            "DiagnosticsActivity" to "ImeSelfTestActivity",
            "UnifiedSettingsActivity" to "TranslationActivity",
            "KeyboardToolsWindow" to "TranslationActivity",
        )) {
            val sites = root.resolve("unified/$file.kt").readLines().filter { "$screen::class.java" in it }
            sites.isNotEmpty() shouldBe true
            sites.all { "WindowAppearance.launch(" in it } shouldBe true
        }
        val style = main.resolve("java/local/rime/ui/UiStyle.java").readText()
        style.contains("defaultInstance()") shouldBe false
        style.contains("WindowAppearance.isDark(context, systemDark)") shouldBe true
        root.resolve("TrimeApplication.kt").readText().contains("if (auxiliaryProcess) return") shouldBe true
    }

    "redaction twice preserves the actual failure class without leaking a cause" {
        for (category in ExitCategory.entries) {
            val redacted = ExitCategory.systemFailure(category)
            ExitCategory.of(redacted) shouldBe category
            val again = ExitCategory.systemFailure(ExitCategory.of(redacted))
            again.message shouldBe redacted.message
            again.cause shouldBe null
            again.stackTrace.size shouldBe 0
        }
    }
})
