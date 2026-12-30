// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

private fun EnglishPhraseHints.suggest(before: String, after: String, start: Boolean, original: List<String>) =
    menu(before, after, start, original).words

class EnglishPhraseHintsTest : StringSpec({
    val assets = sequenceOf("src/main/assets", "app/src/main/assets").map(::File).first { it.isDirectory }
    val hints = EnglishPhraseHints(assets.resolve("english_phrases.tsv").bufferedReader())
    val base = listOf("the", "is", "was")
    val other = EnglishPhraseHints("alpha\t0\tbeta\tgamma\nbeta\t1\tDelta\nalpha beta\t1\tGamma\n".reader().buffered())
    "Try a brand with or without a trailing space" {
        for (s in listOf("Google", "use GOOGLE ", "in Google", "谷歌 Google", "www.test\nGoogle")) {
            hints.suggest(s, "", true, emptyList()) shouldBe listOf("Drive", "Maps", "Chrome")
        }
    }
    "Prefer a specific product over a one word continuation" {
        hints.suggest("Visual Studio ", "", true, emptyList()).first() shouldBe "Code"
        other.suggest("alpha beta", "", true, base) shouldBe base
    }
    "Preserve both leading options including model suggestions" {
        hints.suggest("machine", "", true, base) shouldBe base
        hints.suggest("deep ", "", true, listOf("first", "second")) shouldBe listOf("first", "second", "learning")
        other.suggest("alpha", "", true, base) shouldBe base
        other.suggest("alpha", "", true, base + "more") shouldBe base + "more"
    }
    "Avoid duplicate casing and unnecessary displacement" {
        hints.suggest("google", "", true, listOf("drive")) shouldBe listOf("drive", "Maps", "Chrome")
        val present = listOf("the", "DRIVE", "was")
        hints.suggest("Google ", "", true, present) shouldBe present
    }
    "Only append technical suggestions when space is available" {
        other.suggest("alpha ", "", true, listOf("is")) shouldBe listOf("is", "beta", "gamma")
        other.suggest("alpha ", "", true, base) shouldBe base
    }
    "Skip identifiers links clipped words and edits in the middle" {
        for (s in listOf("", " ", "Google  ", "@Google", "foo.Google", "foo_Google", "foo/Google", "2Google", "foo-Google", "Google.", "Google\n", "don't'Google")) {
            hints.suggest(s, "", true, base) shouldBe base
        }
        hints.suggest("Google", "", false, base) shouldBe base
        for (s in listOf("x", " ", ".", " more")) hints.suggest("Google", s, true, base) shouldBe base
        hints.menu("xx Google", "", false, base).extra.first() shouldBe "Drive"
    }
    "Accept up to four words of context" {
        val long = EnglishPhraseHints("a b c d\t1\tfour\nb c d\t1\tthree\nc d\t1\ttwo\nd\t1\tone\n".reader().buffered())
        long.menu("a b c d", "", true, base).extra.single() shouldBe "four"
        long.menu("a b c d", "", false, base).extra.single() shouldBe "three"
    }
    "A full list stays in order while phrases are one tap away" {
        val first = hints.menu("Google", "", true, base)
        first.words shouldBe base
        first.turn().words shouldBe listOf("Drive", "Maps", "Chrome")
        first.turn().expanded shouldBe true
        first.turn().turn() shouldBe first
        first.expanded shouldBe false
        other.menu("alpha beta", "", true, base).turn().words shouldBe listOf("Gamma")
        other.menu("alpha", "", true, base).turn().words shouldBe listOf("beta", "gamma")
    }
    "Second page has only the remaining distinct suggestions" {
        val m = hints.menu("Google ", "", true, listOf("is", "maps"))
        m.words shouldBe listOf("is", "maps", "Drive")
        m.extra shouldBe listOf("Chrome", "Maps")
        m.turn().turn() shouldBe m
        val one = hints.menu("Machine ", "", true, emptyList())
        one.turn() shouldBe one
        one.extra shouldBe emptyList()
    }
    "No hidden options for blocked contexts" {
        for (s in listOf("name@Google", "abc/Google", "abc.Google", "foo_Google", "123Google", " Google  ")) {
            hints.menu(s, "", true, base).extra shouldBe emptyList()
        }
        hints.menu("Google", "!", true, base).extra shouldBe emptyList()
        hints.menu("Google", "", false, base).extra shouldBe emptyList()
    }
    "Pages are bounded and restore without reordering a selected model list" {
        for (i in 0..3) {
            val current = base.take(i)
            val first = hints.menu("Google", "", true, current)
            first.words.take(i) shouldBe current
            first.words + first.extra shouldBe current + listOf("Drive", "Maps", "Chrome")
            first.words.size shouldBe 3
            first.extra.size shouldBe i
            first.turn().turn() shouldBe first
        }
    }
    "Keep the spelling already shown and offer title case only after a tap" {
        for ((head, word) in listOf("Hong" to "Kong", "Nintendo" to "Switch", "Google" to "Drive")) {
            val original = listOf(word.lowercase(), "is", "was")
            val m = hints.menu(head, "", true, original)
            m.words shouldBe original
            m.turn().words.contains(word) shouldBe true
            m.turn().turn() shouldBe m
        }
        hints.menu("Hong", "", true, listOf("kong")).extra shouldBe listOf("Kong")
        hints.menu("Hong", "", true, listOf("Kong")).extra shouldBe emptyList()
    }
    "Lowercase glossary entries never duplicate a capitalized candidate" {
        val m = hints.menu("machine", "", true, listOf("Learning", "translation"))
        m.words shouldBe listOf("Learning", "translation")
        m.extra shouldBe emptyList()
        hints.menu("Google", "", true, listOf("drive", "maps", "chrome")).extra shouldBe listOf("Drive", "Maps", "Chrome")
    }
    "Keep optional suggestions within the existing editor and tap safeguards" {
        val dir = requireNotNull(assets.parentFile).resolve("java/com/osfans/trime/unified")
        val config = dir.resolve("InputOptions.kt").readText()
        config.contains("getBoolean(\"english_phrases\", false)") shouldBe true
        config.contains("remove(\"english_phrases\")") shouldBe true
        val code = dir.resolve("EnglishContinuation.kt").readText()
        code.contains("!canSuggest()") shouldBe true
        code.contains("InputOptions.englishPhrases(context) && surrounding.after.isEmpty()") shouldBe true
        code.contains("!canTap() || !stillActive(suggestion)") shouldBe true
        code.contains("current == suggestion.surrounding") shouldBe true
        code.contains("val next = suggestion.menu.turn()") shouldBe true
        code.contains("suggestion?.menu?.words?.getOrNull(index)") shouldBe true
        code.contains("if (canTap() && stillActive(suggestion))") shouldBe true
        val ui = dir.resolve("UnifiedSettingsActivity.kt").readText()
        ui.contains("英文词组接续") shouldBe true
        ui.contains("English phrase suggestions") shouldBe true
    }
})
