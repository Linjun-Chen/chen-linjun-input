// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class FinderPracticeTest : StringSpec({
    val main = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
    val root = main.resolve("java/com/osfans/trime")
    val ui = root.resolve("unified/UnifiedSettingsActivity.kt").readText()
        .substringAfter("fun findMixedWord()").substringBefore("refresh(true)")
    "Only this app's practice field in ordinary no-learning mode opts in" {
        for (bits in 0 until 32) {
            FinderPractice.allowPublicWords(bits and 1 != 0,
                if (bits and 2 != 0) FinderPractice.EDITOR else null,
                bits and 4 != 0, bits and 8 != 0, bits and 16 != 0) shouldBe (bits == 15)
        }
        FinderPractice.allowPublicWords(true, FinderPractice.EDITOR + "x", true, true, false) shouldBe false
    }
    "No success during composition or after a partial match" {
        FinderPractice.check("时间数列", "时间数列", true) shouldBe FinderPractice.Result.TYPING
        FinderPractice.check("时间数列", "时间", false) shouldBe FinderPractice.Result.TYPING
        FinderPractice.check("时间数列", "时间数列", false) shouldBe FinderPractice.Result.MATCH
        FinderPractice.check("时间数列", "时间数列！", false) shouldBe FinderPractice.Result.RETRY
        FinderPractice.check("时间数列", "时间序列", false) shouldBe FinderPractice.Result.RETRY
    }
    "Blank and cleared fields always start fresh" {
        for (input in listOf(null, "")) FinderPractice.check("你好", input, false) shouldBe FinderPractice.Result.EMPTY
        FinderPractice.check("", "你好", false) shouldBe FinderPractice.Result.EMPTY
    }
    "Practice follows the example switch, respects split results and keeps initials as fallback" {
        val tip = ReadingTip.Choice("yshusd", 1, "shu", "yun shu su du")
        FinderPractice.lesson("yssd", tip, null, false).keys shouldBe "yshusd"
        FinderPractice.lesson("yssd", tip, null, true).keys shouldBe ""
        FinderPractice.lesson("yssd", null, null, false).keys shouldBe "yssd"
        ui.contains("suggestion?.takeIf { canShowReading }") shouldBe true
    }
    "Use the same reliable spelling even without extra explanation" {
        val tip = ReadingTip.Choice("shjshul", 2, "shu", "shi jian shu lie")
        val lesson = FinderPractice.lesson("sjsl", tip, null, false)
        lesson.keys shouldBe "shjshul"
        lesson.full shouldBe "shijianshulie"
        ui.contains("if (!fullMode && !expandedTips && localPractice)") shouldBe true
        ui.contains("FinderPractice.lesson(word.keys, suggestion, spelling[word], splitReading)") shouldBe true
        ui.contains("FinderPractice.keys(") shouldBe false
    }
    "The second spelling is opt in, full only, and cannot discard a draft" {
        val route = FinderPractice.Lesson("wzjiangl", "waizaijiangli")
        for (mode in listOf(true, false)) for (empty in listOf(true, false)) {
            route.showFullSwitch(mode, empty) shouldBe (mode && empty)
            FinderPractice.Lesson("wzjl", null).showFullSwitch(mode, empty) shouldBe false
        }
        val swap = ui.substringAfter("swapSpelling.setOnClickListener").substringBefore("trial.doAfterTextChanged")
        swap.contains("if (!route.showFullSwitch(fullMode, trial.text.isNullOrEmpty())) return") shouldBe true
        swap.contains("clear()") shouldBe false
        ui.contains("lessonKeys = route.keys") shouldBe true
    }
    "Use verified spaced Pinyin but never feed punctuation, split tokens or invalid strings to practice" {
        FinderPractice.lesson("wzjl", null, "wai zai jiang li", false) shouldBe
            FinderPractice.Lesson("waizaijiangli", null)
        for (text in listOf("", "wai-zai", "拼音", "shi4", "a".repeat(41))) {
            FinderPractice.lesson("sjsl", null, text, false) shouldBe FinderPractice.Lesson("sjsl", null)
        }
        FinderPractice.lesson("wzjl", null, "wai zai jiang li", true) shouldBe FinderPractice.Lesson("", null)
    }
    "The finder keeps the keyboard draft and trial separate" {
        val trial = ui.substringAfter("val trial = EditText").substringBefore("val again")
        for (name in listOf("isSaveEnabled = false", "IMPORTANT_FOR_AUTOFILL_NO",
            "IME_FLAG_NO_PERSONALIZED_LEARNING", "FinderPractice.EDITOR", "style.ink")) trial.contains(name) shouldBe true
        for (name in listOf("testDraft", "MAIN_PRACTICE", "setPrimaryClip", "trial.setText(")) ui.contains(name) shouldBe false
        ui.substringAfter("fun clearSelection()").substringBefore("fun show(").contains("stopTrial()") shouldBe true
        ui.substringAfter("if (selected != word)").substringBefore("selected = word").contains("stopTrial()") shouldBe true
        ui.substringAfter("fun stopTrial()").substringBefore("fun revealTrial()").contains("trial.text.clear()") shouldBe true
    }
    "Both languages and both modes provide a way back and spell out a reading only once" {
        for (name in listOf("在这里试打", "Practice here", "再练一次", "Try again", "收起练习", "Close practice",
            "完整拼音", "Full Pinyin", "if (reading == null)", "if (fullMode) append(word.steps())",
            "if (!fullMode || localPractice)", "setup", "tryTyping()")) ui.lowercase().contains(name.lowercase()) shouldBe true
    }
    "Practice cannot enable history or saved shortcut lookups" {
        val service = root.resolve("ime/core/TrimeInputMethodService.kt").readText()
        service.contains("attribute.packageName == packageName") shouldBe true
        service.contains("setRuntimeOption(\"_suishen_word_practice\", trialWords)") shouldBe true
        service.contains("PrivacyControls.literalOnly(attribute.inputType, attribute.imeOptions, PrivacyControls.blocksHistory)") shouldBe true
        service.contains("setRuntimeOption(\"_suishen_private\", privateKeys)") shouldBe true
        PrivacyControls.literalOnly(
            android.text.InputType.TYPE_CLASS_TEXT,
            android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING,
            false,
        ) shouldBe true
        val saved = main.resolve("assets/rime/lua/suishen_shortcuts.lua").readText()
        saved.contains("not ctx:get_option(\"_suishen_private\")") shouldBe true
    }
    "The finder keeps literal candidates in no-learning mode" {
        val lua = main.resolve("assets/rime/lua")
        val whole = lua.resolve("suishen_whole_terms.lua").readText()
        val privacy = lua.resolve("suishen_privacy.lua").readText()
        privacy.contains("Candidate(\"private\"") shouldBe true
        whole.contains("practice and last.type == \"private\"") shouldBe true
        whole.contains("and \"private\" or \"suishen_lexicon\"") shouldBe true
    }

    "Full spelling is offered only for a missed short attempt" {
        val route = FinderPractice.Lesson("bjiex", "bianjiexian")
        for (result in FinderPractice.Result.entries) {
            route.retryFull(route.keys, result) shouldBe if (result == FinderPractice.Result.RETRY) route.full else null
            route.retryFull("bianjiexian", result) shouldBe null
            FinderPractice.Lesson("bjx", null).retryFull("bjx", result) shouldBe null
        }
    }
    "Retry requires a tap on the active practice screen" {
        val retry = ui.substringAfter("again.setOnClickListener").substringBefore("swapSpelling.setOnClickListener")
        for (k in listOf("!trial.isShown", "PrivacyControls.enabled", "getComposingSpanStart", "FinderPractice.check",
            "status != FinderPractice.Result.RETRY", "route.retryFull(lessonKeys, status)")) retry.contains(k) shouldBe true
        val watcher = ui.substringAfter("trial.doAfterTextChanged").substringBefore("trial.setOnEditorActionListener")
        watcher.contains("清空练习，改用全拼") shouldBe true
        watcher.contains("Clear practice and try full Pinyin") shouldBe true
        watcher.contains("clear()") shouldBe false
    }
})
