// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class SentenceOpeningTest : StringSpec({
    val predictor = EnglishNextWords(
        listOf(
            "^ i\tcan\tam", "i\tknow\twas\tcan", "^ you are\tgreat", "you are\there\tgreat",
            "^ we have been\twaiting", "been\taway", "^ it\tmay", "it\tis\tshould\twill",
            "are\tfine", "they\ti\tlove", "^ they\tlove\tus",
        ).joinToString("\n").reader().buffered(),
    )
    val promoted = listOf("can", "know", "was")
    val normal = listOf("know", "was", "can")

    "only move a visible match to the front after a clear sentence boundary" {
        listOf("Ready? I ", "We left. “I", "This works!\r\nI", "He said “Go!” I").forEach {
            predictor.predict(it, "", true) shouldBe promoted
        }
        predictor.predict("One more thing. You are", "", true) shouldBe listOf("great", "here", "fine")
        predictor.predict("Look! They", "", true) shouldBe listOf("love", "I")
    }
    "an opener outside the visible three cannot displace a suggestion" {
        predictor.predict("I", "", true) shouldBe listOf("can", "am", "know")
        predictor.predict("Please wait. It", "", true) shouldBe listOf("is", "should", "will")
        predictor.predict("It", "", true) shouldBe listOf("may", "is", "should")
    }
    "no anchor after abbreviations and identifiers" {
        listOf("Mr.", "e.g.", "J.", "3.", "x@y.org.", "portal.net.", "Hello...", "Jan.", "Inc.", "Dr.").forEach {
            predictor.predict("$it I", "", true) shouldBe normal
        }
        predictor.predict("That is true. i", "", true) shouldBe normal
    }
    "protect right context and clipped text" {
        listOf("z", "中", "/", "_", "5", "'s", "@", ".x", "-2").forEach {
            predictor.predict("We left. I", it, true) shouldBe emptyList<String>()
        }
        predictor.predict("ady. I", "", false) shouldBe normal
        predictor.predict("me later. I", "", false) shouldBe promoted
        predictor.predict("İstanbul is sunny. I", "", true) shouldBe promoted
    }
    "preserve optional long-context model routing" {
        val context = predictor.lookup("It works! We have been", "", true)
        context.canSupplement shouldBe true
        context.words shouldBe listOf("away")
        context.supplement(listOf("i", "waiting")) shouldBe listOf("away", "I", "waiting")
    }
})
