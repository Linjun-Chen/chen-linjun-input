// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class ShortPrefixTest : StringSpec({
    val main = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
    val root = main.resolve("java/com/osfans/trime")
    val assets = main.resolve("assets/rime")
    val lua = assets.resolve("lua/suishen_third_hint.lua").readText()
    "Hint has a separate off by default preference and a safe editor gate" {
        val opts = root.resolve("unified/InputOptions.kt").readText()
        opts.contains("getBoolean(\"prefix_hint\", false)") shouldBe true
        val service = root.resolve("ime/core/TrimeInputMethodService.kt").readText()
        service.contains("setRuntimeOption(\"_suishen_prefix_hint\", prefixHint)") shouldBe true
        InputOptions.allowLatinPriority(true,true,false,false) shouldBe true
        for (i in 0..3) InputOptions.allowLatinPriority(i!=0,i!=1,i==2,i==3) shouldBe false
    }
    "Full Pinyin only, no private hints or changes to other page sizes" {
        assets.resolve("rime_ice.custom.yaml").readLines().count { it.contains("*suishen_third_hint") } shouldBe 1
        assets.resolve("double_pinyin_flypy.custom.yaml").readText().contains("*suishen_third_hint") shouldBe false
        for (gate in listOf("n == 7", "env.page ~= 7", "original.type == \"phrase\"", "_suishen_private",
            "traditionalization", "ascii_mode", "_suishen_disable_lexicon", "ctx.caret_pos ~= 3"))
            lua.contains(gate) shouldBe true
    }
    "Each ambiguous key has exactly one different two-character option" {
        val entries = assets.resolve("lua/suishen_third_index.lua").readLines().filter { it.startsWith("    [") }
        val keys = mutableSetOf<String>()
        for (line in entries) {
            val key = line.split('"')[1]
            keys.add(key) shouldBe true
            key.matches(Regex("[bpmfdtnlgkhjqxrzcsyw]{2}[aeiouv]")) shouldBe true
            (key.take(2) in listOf("zh", "ch", "sh")) shouldBe false
            val words = line.split('"')[3].trim('|').split('|')
            (words.size > 1 && words.all { it.length == 2 }) shouldBe true
            words.distinct() shouldBe words
            if (key == "dti") words.first() shouldBe "地铁"
        }
        keys.contains("dti") shouldBe true
    }
    "Both languages link beginners and search to the same try and save actions" {
        val ui = root.resolve("unified/UnifiedSettingsActivity.kt").readText()
        ui.split("{ prefixHelp() }").size shouldBe 4
        val guide = ui.substringAfter("private fun prefixHelp()").substringBefore("private fun calendarHelp()")
        for (label in listOf("多提示一个词", "One more suggestion", "ditie", "dti", "phraseSettings()", "TEST_FIELD",
            "输入框", "setPrefixHint", "next page")) guide.contains(label) shouldBe true
    }
    "Look up exact saved replies before general terms without enabling prefix expansion" {
        val config = assets.resolve("rime_ice.custom.yaml").readText()
        config.contains("\"engine/translators/@before 0\": lua_translator@*suishen_shortcuts") shouldBe true
        config.contains("\"engine/translators/@before 1\": table_translator@suishen_mixed") shouldBe true
        config.contains("\"engine/translators/@before 3\": lua_translator@*suishen_numeric_mixed") shouldBe true
        config.split("lua_translator@*suishen_shortcuts").size shouldBe 2
        val prefs = config.substringAfter("  suishen_phrases:\n").substringBefore("\n  suishen_initials_sentences:")
        prefs.contains("    enable_completion: false") shouldBe true
        prefs.contains("    enable_sentence: false") shouldBe true
    }
    "Preview shows a whole reply for matching letters only" {
        val saved = listOf(PersonalPhrases.Entry("收到，谢谢！", "sdxx", 10), PersonalPhrases.Entry("点选", "", 10))
        ReplyPractice.lookup(saved, " SDXX ").lines shouldBe listOf("收到，谢谢！")
        ReplyPractice.lookup(saved, "").lines shouldBe emptyList<String>()
        ReplyPractice.lookup(saved, "收到").lines shouldBe emptyList<String>()
        ReplyPractice.lookup(saved, "sdxxx").total shouldBe 0
    }
    "A partial match only shows missing letters if unambiguous" {
        val entries = listOf(PersonalPhrases.Entry("Tomorrow", "tmrw", 10), PersonalPhrases.Entry("Hello", "tgi", 10))
        ReplyPractice.lookup(entries, "t").next shouldBe null
        ReplyPractice.lookup(entries, "Tm").next shouldBe "rw"
        ReplyPractice.lookup(entries, "tm").lines.size shouldBe 0
        ReplyPractice.lookup(entries, "tmrw").next shouldBe null
    }
    "Show up to three distinct replies ordered by chosen priority without editing" {
        val saved = listOf("一", "二", "三", "四", "三").mapIndexed { n, text -> PersonalPhrases.Entry(text, if (n == 0) "ABC" else "abc", n + 1) }
        val found = ReplyPractice.lookup(saved, "abc")
        found.total shouldBe 4
        found.lines shouldBe listOf("三", "四", "二")
        saved.first().code shouldBe "ABC"
    }
    "Handle old letters and reject invalid or overlong input" {
        val saved = listOf(PersonalPhrases.Entry("旧例", "A'2", 10))
        ReplyPractice.lookup(saved, "a'2").total shouldBe 1
        for (s in listOf("7ab", "a b", "ā", "a".repeat(65), "a.b")) ReplyPractice.lookup(saved, s).invalid shouldBe true
        ReplyPractice.lookup(saved, "a".repeat(64)).invalid shouldBe false
    }
    "Saved samples work for both languages and never auto-add in an empty list" {
        for (en in listOf(true, false)) for (s in PhraseTools.starters(en)) {
            ReplyPractice.lookup(emptyList(), s.code).total shouldBe 0
            val saved = listOf(PersonalPhrases.Entry(s.text, s.code, 10))
            ReplyPractice.lookup(saved, s.code.uppercase(java.util.Locale.ROOT)).lines shouldBe listOf(s.text)
        }
    }
    "Checking a shortcut does not send or write and the preview is not restored" {
        val phrases = root.resolve("unified/PersonalPhrases.kt").readText()
        val practice = phrases.substringAfter("fun tryLetters(").substringBefore("fun open()")
        for (s in listOf("isSaveEnabled = false", "IMPORTANT_FOR_AUTOFILL_NO", "doAfterTextChanged", "ReplyPractice.lookup", "Find a reply")) practice.contains(s) shouldBe true
        for (s in listOf("setPrimaryClip", "commitText", "Timber.", "PersonalPhrases.save", "PersonalPhrases.put", "Log.")) practice.contains(s) shouldBe false
        phrases.contains("tryLetters(item.code)") shouldBe true
        val ui = root.resolve("unified/UnifiedSettingsActivity.kt").readText()
        for (s in listOf("试试我的简写", "Try my shortcuts", "phrases().tryLetters()", "试简写")) ui.contains(s) shouldBe true
    }
})
