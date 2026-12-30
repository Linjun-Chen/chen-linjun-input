// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import com.osfans.trime.core.CommitProto
import com.osfans.trime.core.RimeMessage
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class EnglishTapSpacingTest : StringSpec({
    fun join(
        left: String, text: String, anchor: Int = -1, prior: String = "",
        pre: String = "", after: String = "", offset: Int = 0,
    ) = EnglishTapSpacing.plan(anchor, prior, pre, text, left + pre + after,
        left.length + pre.length, left.length + pre.length, offset)
    "tap tap then tap appends no trailing separator" {
        val a = join("", "we", pre = "we")
        val b = join(a.text, "use", a.next, a.text, "us")
        val c = join(a.text + b.text, "Google Drive", b.next, b.text, "goog")
        a.text + b.text + c.text shouldBe "we use Google Drive"
        c.next shouldBe 19
    }
    "tap then space pick then tap never doubles the separator" {
        val b = join("we", "use ", 2, "we", "u")
        b.text shouldBe " use "
        b.next shouldBe -1
        join("we use ", "this", b.next, b.text, "th").text shouldBe "this"
    }
    "next word already supplies its leading space and arms the next tap" {
        val b = join("we", " like", 2, "we")
        b.text shouldBe " like"
        join("we like", "coffee", b.next, b.text).text shouldBe " coffee"
    }
    "accents contractions trademarks and scientific compounds keep their spelling" {
        for (word in listOf("Ålandsbanken", "C++", "C#", "B&B", "don't", "Mr. Brown Café", "Écouter Voir",
            "two-dimensional spectroscopy", "Stark’s", "Wi-Fi", "OpenAI", "K80")) {
            val b = join("we", word, 2, "we")
            b.text shouldBe " $word"
            join("we" + b.text, "today", b.next, b.text).text shouldBe " today"
        }
    }
    "stale offset selected text or changed preedit never causes a prefix" {
        join("us", "know", 2, "we").text shouldBe "know"
        join("we", "know", 3, "we").text shouldBe "know"
        join("we", "know", 2, "we", offset = -1).next shouldBe -1
        EnglishTapSpacing.plan(2, "we", "kn", "know", "weko", 4, 4, 0).next shouldBe -1
        EnglishTapSpacing.plan(2, "we", "", "know", "weabc", 2, 4, 0).text shouldBe "know"
        EnglishTapSpacing.plan(2, "we", "", "know", "we", 3, 3, 0).next shouldBe -1
    }
    "empty or truncated context is not enough to join" {
        join("", "ok", 2, "we", offset = 2).next shouldBe -1
        join("e", "ok", 2, "we", offset = 1).next shouldBe -1
        join("we", "ok", 5, "we", offset = 3).text shouldBe " ok"
        join(" ", "test", offset = Int.MAX_VALUE).next shouldBe -1
    }
    "punctuation web addresses numbers and other scripts remain literal" {
        for (raw in listOf("", " ", ".", "。", ",", "？", "@", "www", "http", "https", "file", "tel", "mailto",
            "a.b", "abc@x.com", "a/b", "a_b", "中文", "3.14", "123", "x".repeat(65), "a\nb")) {
            join("we", raw, 2, "we") shouldBe EnglishTapSpacing.Decision(raw)
        }
        for (stem in listOf("test@", "C:\\", "https://", "www.", "foo_", "2", "文")) {
            join(stem, "example").next shouldBe -1
        }
    }
    "preserve manual separators and skip mid-word edits" {
        for (s in listOf(" ", "\n", "\t", "\u00a0")) {
            join("we$s", "care", 2, "we").text shouldBe "care"
        }
        for (r in listOf("st", ".com", "@", "_", "/", "-", "4")) {
            join("we", "care", 2, "we", after = r).text shouldBe "care"
        }
        join("we", "care", 2, "we", after = ",").text shouldBe " care"
    }
    "inline preview may be replaced with a longer word or have non-BMP neighbours" {
        val a = join("🧑 ", "we", pre = "w")
        a.next shouldBe 5
        join("🧑 we", "agree", a.next, a.text, "Agree").text shouldBe " agree"
    }
    "spaced names with initials survive in either position" {
        for (name in listOf("B.C. Pizza", "J.M. Weston", "Tiffany & Co.", "Agnès B.", "U.S. Polo Assn.", "Mr. Brown Café")) {
            val a = join("try", name, 3, "try")
            a.text shouldBe " $name"
            join("try" + a.text, "soon", a.next, a.text).text shouldBe " soon"
        }
    }
    "hosts and incomplete tokens never use the abbreviation rule" {
        for (name in listOf("a.b", "a.b cd", "B.C", "U.S.Bank", "try example.com", "www. news", "A.B.net", "abc.", "Version 1.2", "Mr.", "a.b. xyz")) {
            join("try", name, 3, "try") shouldBe EnglishTapSpacing.Decision(name)
        }
    }
    "complete brand labels and literal dotted text obey distinct boundaries" {
        for (raw in listOf("example.org", "site.js", "myeyeDr.", "X.YZ", "test.local", "foo.co", "Name.</a>", "foo.JS")) {
            join("try", raw, 3, "try") shouldBe EnglishTapSpacing.Decision(raw)
        }
        for (name in listOf("Nuxt.js", "AL.PLAZA", "E.Leclerc Espace Culturel")) {
            join("try", name, 3, "try").text shouldBe " $name"
            join("@", name).next shouldBe -1
            join("try", name, 3, "try", after = ".org").next shouldBe -1
        }
    }
    "opening a new editor never inherits leading space from a matching suffix" {
        join("we", "Nuxt.js", -1, "we").text shouldBe "Nuxt.js"
        join("we", "Nuxt.js", 2, "us").text shouldBe "Nuxt.js"
        join("we", "Nuxt.js", 2, "we", offset = 100).text shouldBe "Nuxt.js"
    }
    "only engine inserted transparent abbreviations carry a boundary hint" {
        for ((keys, label) in listOf("swiftie" to "swifti.e.", "prismeg" to "prisme.g.",
            "kindie" to "Kindi.e.", "testiecase" to "testi.e.case", "sampleegblock" to "samplee.g.block")) {
            EnglishTapSpacing.generatedAbbreviation(keys, label) shouldBe true
            EnglishTapSpacing.generatedAbbreviation(keys, "$label ") shouldBe true
            for (raw in listOf("", label, label.dropLast(1), "we$keys", "$keys.", keys.drop(1), "$keys ", "http://$keys")) {
                EnglishTapSpacing.generatedAbbreviation(raw, label) shouldBe false
            }
        }
    }
    "disabling or substituting inline preview never supplies a spelling hint" {
        for ((keys, value) in listOf("tenderie" to "tenderi.e.", "tasteeg" to "tastee.g.", "testiebase" to "testi.e.base")) {
            val hint = EnglishTapSpacing.generatedAbbreviation(keys, value)
            for (preedit in listOf("", keys, value, "unrelated preview")) {
                val s = "we$preedit"
                val mid = EnglishTapSpacing.plan(2, "we", preedit, value, s, s.length, s.length, 0, hint, false)
                mid.text shouldBe " $value"
                val w = "we" + mid.text
                val tail = EnglishTapSpacing.plan(mid.next, mid.text, "", "today", w, w.length, w.length, 0, false, hint)
                w + tail.text shouldBe "we $value today"
                EnglishTapSpacing.plan(2, "we", preedit, value, s, s.length, s.length, 0) shouldBe EnglishTapSpacing.Decision(value)
                EnglishTapSpacing.plan(mid.next, mid.text, "", "today", w, w.length, w.length, 0).text shouldBe "today"
            }
        }
    }
    "literal dots addresses paths abbreviations and raw punctuation never gain a hint" {
        for (raw in listOf("http", "www.", "foo.ie", "testi.e.", "testi.e.news", "site.g.com", "a.b", "e.g.", "i.e.",
            "g.co", "Dr.", "x@y.ie", "user@host", "https://site.g.com", "etc/testi.e.", "C:\\testi.e.",
            "1.2", "4e.g.", "test.i.e.", "testi.e..", "TESTI.E.", "tēsti.e.", "abc" + "a".repeat(62) + "i.e.")) {
            EnglishTapSpacing.generatedAbbreviation(raw, raw) shouldBe false
            join("we", raw, 2, "we", raw) shouldBe EnglishTapSpacing.Decision(raw)
        }
        for (other in listOf("mail.com", "ab.c.", "Alpha. Inc", "A.B.C.", "x.y.data", "i.e.", "site.org",
            "test..", "a.bxyz", "testi.e. ", "testi.e.today!", "tēsti.e.", "testi.e.α", "a".repeat(62) + "i.e.")) {
            EnglishTapSpacing.generatedAbbreviation(other.replace(".", ""), other) shouldBe false
        }
    }
    "provenance cannot bypass stale anchors selection or suffix protection" {
        val v = "keepi.e."
        for (suffix in listOf("s", ".com", "@x", ":443", "/", "_", "-", "#", "2")) {
            val b = "wekeepie$suffix"
            EnglishTapSpacing.plan(2, "we", "keepie", v, b, 8, 8, 0, true, false) shouldBe EnglishTapSpacing.Decision(v)
        }
        for (a in listOf(-1, 1, 3, 235)) {
            EnglishTapSpacing.plan(a, "we", "keepie", v, "wekeepie", 8, 8, 0, true, false).text shouldBe v
        }
        for (word in listOf("abc.org", "test@live.net", "1.25", "a/b", "file", "a.b", "St.")) {
            EnglishTapSpacing.plan(2, "we", "", word, "we", 2, 2, 0, true, true) shouldBe EnglishTapSpacing.Decision(word)
        }
        EnglishTapSpacing.plan(2, "we", "keepie", v, "wekeeeie", 8, 8, 0, true, false).next shouldBe -1
        EnglishTapSpacing.plan(2, "we", "", v, "weabc", 2, 4, 0, true, false).next shouldBe -1
        EnglishTapSpacing.plan(2, "us", "", v, "we", 2, 2, 0, true, false).next shouldBe -1
        EnglishTapSpacing.plan(2, "we", "", v, "we", 2, 2, 20, true, false).next shouldBe -1
    }
    "dotted provenance survives two taps and an existing space disarms it" {
        val a = EnglishTapSpacing.plan(-1, "", "", "alphai.e.", "", 0, 0, 0, true, false)
        val b = EnglishTapSpacing.plan(a.next, a.text, "", "betai.e.", a.text, a.next, a.next, 0, true, true)
        val s = a.text + b.text
        s shouldBe "alphai.e. betai.e."
        val c = EnglishTapSpacing.plan(b.next, b.text, "", "omega ", s, s.length, s.length, 0, false, true)
        s + c.text shouldBe "alphai.e. betai.e. omega "
        c.next shouldBe -1
        EnglishTapSpacing.plan(-1, b.text, "", "new", s, s.length, s.length, 0, false, true).text shouldBe "new"
    }
    "only English pick messages can carry the one bit hint" {
        val data = CommitProto("keepi.e.")
        for (pick in listOf(false, true)) for (tag in listOf(false, true)) {
            val x = RimeMessage.nativeCreate(4, arrayOf(data, Unit, pick, tag)) as RimeMessage.CommitTextMessage
            x.englishPick shouldBe pick
            x.englishGenerated shouldBe (pick && tag)
            x.data.text shouldBe data.text
        }
        (RimeMessage.nativeCreate(4, arrayOf(data, Unit, true)) as RimeMessage.CommitTextMessage).englishGenerated shouldBe false
    }
    "legacy native commits do not acquire an English pick marker" {
        val text = CommitProto("we")
        val a = RimeMessage.nativeCreate(4, arrayOf(text)) as RimeMessage.CommitTextMessage
        val b = RimeMessage.nativeCreate(4, arrayOf(text, Unit, true)) as RimeMessage.CommitTextMessage
        a.englishPick shouldBe false
        b.englishPick shouldBe true
        b.trace shouldBe null
        b.data.text shouldBe "we"
    }
})
