// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class ShortcutVisibilityTest : StringSpec({
    val main = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
    val root = main.resolve("java/com/osfans/trime")
    val assets = main.resolve("assets/rime")
    val yesNo = listOf(true, false)
    for (text in yesNo) for (password in yesNo) for (privacy in yesNo) for (limited in yesNo) {
        "Editor text=$text password=$password private=$privacy limited=$limited respects each switch" {
            for (full in yesNo) for (fly in yesNo) {
                val visibility = ShortcutVisibility.forEditor(text, password, privacy, limited, full, fly)
                val blocked = !text || password || privacy || limited
                visibility.full shouldBe (full && !blocked)
                visibility.fly shouldBe (fly && !blocked)
            }
        }
    }
    "Full Pinyin stays on and Flypy starts off without changing saved phrases" {
        val prefs = root.resolve("unified/InputOptions.kt").readText()
        prefs.contains("getBoolean(\"full_shortcuts\", true)") shouldBe true
        prefs.contains("getBoolean(\"fly_shortcuts\", false)") shouldBe true
    }
    "Rime must receive fresh decisions before editor input" {
        val service = root.resolve("ime/core/TrimeInputMethodService.kt").readText()
        service.contains("password = com.osfans.trime.unified.PrivacyControls.password(attribute)") shouldBe true
        service.contains("noLearning = attribute.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0") shouldBe true
        service.contains("setRuntimeOption(\"_suishen_full_shortcuts\", shortcuts.full)") shouldBe true
        service.contains("setRuntimeOption(\"_suishen_fly_shortcuts\", shortcuts.fly)") shouldBe true
    }
    "Both spellings share a guarded exact lookup and keep the default Flypy first choice" {
        val lua = assets.resolve("lua/suishen_shortcuts.lua").readText()
        val fly = assets.resolve("lua/suishen_fly_shortcuts.lua").readText()
        lua.contains("not ctx:get_option(\"_suishen_private\")") shouldBe true
        lua.contains("Component.TableTranslator(env.engine, \"suishen_phrases\", \"table_translator\")") shouldBe true
        lua.contains("ctx.input ~= code") shouldBe true
        fly.contains("saved.allowed(ctx, \"_suishen_fly_shortcuts\")") shouldBe true
        fly.contains("yield(first)") shouldBe true
        for (n in listOf("double_pinyin_flypy", "rime_ice")) {
            val config = assets.resolve("$n.custom.yaml").readText()
            config.contains("table_translator@suishen_phrases") shouldBe false
            val table = config.substringAfter("  suishen_phrases:\n")
            table.contains("user_dict: suishen_phrases") shouldBe true
            table.contains("enable_completion: false") shouldBe true
        }
    }
    "Find the switches without special terminology" {
        for (query in listOf("双拼怎么用简写", "不想显示常用语", "如何关闭简写", "hide my shortcuts", "turn on shortcuts", "saved phrases in double Pinyin")) {
            HelpTopic.find(query) shouldBe HelpTopic.SHORTCUTS
        }
        HelpTopic.find("试着存一句常用语") shouldBe HelpTopic.PRACTICE
    }
})
