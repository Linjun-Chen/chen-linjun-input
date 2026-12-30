// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class SentenceThirdTest : StringSpec({
    val base = listOf(
        "^ he\twas\tis\thas", "he\twas\tis\tdidn't", "she\twas\tis\tsaid",
        "it\twas\tis\twould", "they\twere\tsaid\tare", "^ they\tsaid\twere\tare",
    )
    val pairs = listOf(
        "he has\ta\tto\tbeen", "she has\ta\tto\tbeen", "it has\tbeen\tto\ta",
        "he also\thas\tlikes\thad", "she also\thas\tneeds\tplays", "it also\thas\tmeans\tcan",
    )
    fun engine(rows: List<String>) = EnglishNextWords(rows.joinToString("\n").reader().buffered())
    val current = engine(base + pairs)
    val plain = engine(base)
    val now = "This route is open. "
    val past = "This route was open. "
    "use the singular present continuation without changing the first two options" {
        for (subject in listOf("It", "He", "She")) {
            val result = current.lookup(now + subject, "", true)
            result.words shouldBe listOf("is", "was", "has")
            result.canSupplement shouldBe false
            result.words.take(2) shouldBe plain.predict(now + subject, "", true).take(2)
        }
    }
    "offer an additive follow up after a past cue while preserving the reporting verb" {
        for (subject in listOf("It", "He")) {
            current.predict(past + subject, "", true) shouldBe listOf("was", "is", "also")
        }
        current.predict(past + "She", "", true) shouldBe listOf("was", "is", "said")
    }
    "a selected third option continues from its exact local context" {
        current.predict(now + "He has ", "", true) shouldBe listOf("a", "to", "been")
        current.predict(past + "It also ", "", true) shouldBe listOf("has", "means", "can")
        current.predict(now + "She has ", "", true) shouldBe listOf("a", "to", "been")
    }
    "do not guess on plain openings, other subjects or unsupported pairs" {
        for (p in listOf("He", "It", "She", now + "They", "It is OK. He", past + "They", now + "he", now + "IT")) {
            current.predict(p, "", true) shouldBe plain.predict(p, "", true)
        }
        plain.predict(now + "He", "", true) shouldBe listOf("is", "was", "didn't")
        engine(base + "he has\t  ").predict(now + "He", "", true) shouldBe plain.predict(now + "He", "", true)
    }
    "keep both tense and dictionary safeguards on punctuation and right context" {
        for (p in listOf("The flight is on time? It", "The train was ready! He", "Tomorrow is a holiday. He",
            "The route is ready and was tested. She", now + "“He", now + "\nHe", "We saw Dr. He",
            "The status is on example.com. He", "今天 is an example. He")) {
            current.predict(p, "", true) shouldBe plain.predict(p, "", true)
        }
        for (after in listOf("r", " at work", "\n", "路", ".org", "_", "@", "3")) {
            current.predict(now + "He", after, true) shouldBe plain.predict(now + "He", after, true)
        }
    }
    "a clipped prior clause is ineligible but a visible whole sentence is usable" {
        current.predict(now + "He", "", false) shouldBe plain.predict(now + "He", "", false)
        current.predict("Earlier. " + now + "He ", "", false) shouldBe listOf("is", "was", "has")
        current.predict(now + "He\t", "", true) shouldBe listOf("is", "was", "has")
    }
    "do not displace unrelated options or duplicate a word" {
        val alt = listOf("it\tis\thas\twould", "it has\tbeen", "he\tis\twas\tgoes", "he has\ta")
        engine(alt).predict(now + "It", "", true) shouldBe listOf("is", "has", "would")
        engine(alt).predict(now + "He", "", true) shouldBe listOf("is", "was", "goes")
        engine(listOf("it\tis\twould", "it has\tbeen")).predict(now + "It", "", true) shouldBe listOf("is", "would")
    }
    "a short completion never consumes the optional long context route" {
        current.lookup(now + "It", "", true).canSupplement shouldBe false
        current.lookup("Everyone seems quite ready", "", true).canSupplement shouldBe true
        repeat(12) {
            current.predict(now + "It", "", true) shouldBe listOf("is", "was", "has")
            current.predict(past + "It", "", true) shouldBe listOf("was", "is", "also")
        }
    }
})
