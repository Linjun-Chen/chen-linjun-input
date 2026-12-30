// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class WordShortcutTest : StringSpec({
    val initials = mapOf('小' to 'x', '舟' to 'z', '地' to 'd', '铁' to 't', '路' to 'l')
    fun letters(value: String, vararg used: String) = PhraseTools.wordLetters(value, initials, used.toSet())
    "search lets the user check the spelling without changing case" {
        PhraseTools.missingWord("  Google Drive ", false) shouldBe "Google Drive"
        PhraseTools.missingWord("小舟", false) shouldBe "小舟"
        PhraseTools.missingWord("自造词".repeat(43), false) shouldBe null
        PhraseTools.missingWord("词".repeat(128), false)?.length shouldBe 128
    }
    "search does not offer a private or malformed entry" {
        PhraseTools.missingWord("小舟", true) shouldBe null
        listOf("", " ", "#test", "x\ty", "a\nb", "AB\u200FTest", "1234", "https://example.com",
            "someone@example.org", "☺").forEach { PhraseTools.missingWord(it, false) shouldBe null }
    }
    "letters from brand names are easy to recognize" {
        letters("Google Drive") shouldBe "gd"
        letters("Google") shouldBe "goo"
        letters("OpenAI") shouldBe "oai"
        letters("iPhone") shouldBe "iph"
        letters("DJI") shouldBe "dji"
        letters("Kotlin") shouldBe "kot"
    }
    "Chinese and mixed words still use initials" {
        letters("小舟") shouldBe "xz"
        letters("小舟路") shouldBe "xzl"
        letters("Google 地铁") shouldBe "gdt"
    }
    "avoid shortcuts for time and date as well as existing replies" {
        letters("地铁") shouldBe "wdt"
        letters("SJ") shouldBe "wsj"
        letters("OpenAI", "OAI", "oaia") shouldBe "oaib"
        letters("小舟", "xz", "XZA") shouldBe "xzb"
    }
    "even a full list produces legal letters for every supported word" {
        val taken = (0 until 1999).map { "xz" + ('a' + it % 26) + ('a' + it / 26 % 26) + ('a' + it / 676) }.toSet() + "xz"
        for (word in listOf("小舟", "Google Drive", "OpenAI", "image", "DJI", "生僻词")) {
            val key = PhraseTools.wordLetters(word, initials, taken)
            key.matches(Regex("[a-z]{1,64}")) shouldBe true
            PhraseTools.isCalendar(key) shouldBe false
            (key in taken) shouldBe false
        }
    }
    "a confirmed shortcut can be looked up without learning from the search" {
        val saved = listOf(PersonalPhrases.Entry("Google Drive", letters("Google Drive"), 10))
        val copy = saved.toList()
        saved.single().code shouldBe "gd"
        PhraseTools.problem("Google Drive","gd",10,null,saved) shouldBe PhraseTools.Issue.DUPLICATE
        saved shouldBe copy
    }
    "a missing word is offered in both languages in the search and beginner pages" {
        val dir = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }
            .resolve("java/com/osfans/trime/unified")
        val activity = dir.resolve("UnifiedSettingsActivity.kt").readText()
        val learned = dir.resolve("UserDictionaryPanel.kt").readText()
        val phrases = dir.resolve("PersonalPhrases.kt").readText()
        activity.contains("Add a word shortcut") shouldBe true
        activity.contains("phrases().wordShortcut(word)") shouldBe true
        learned.contains("给这个词加简写") shouldBe true
        learned.contains("Give this word a shortcut") shouldBe true
        learned.contains("addMissing.visibility = if (canAdd)") shouldBe true
        phrases.contains("if (wordMode && letters.isEmpty())") shouldBe true
        phrases.contains("已经有简写了") shouldBe true
    }
})
