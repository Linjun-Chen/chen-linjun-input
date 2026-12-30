// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class TenseCueTest : StringSpec({
    val engine = EnglishNextWords(
        listOf(
            "^ he\twas\tis\thas", "he\twas\tis\tdidn't", "she\twas\tis\tsaid",
            "it\twas\tis\twould", "they\twere\tsaid\tare", "^ they\tsaid\twere\tare",
            "ready\tnext\tweek",
        ).joinToString("\n").reader().buffered(),
    )
    val was = listOf("was", "is", "didn't")
    val present = listOf("is", "was", "didn't")
    "promote an existing present form only after a clean, complete clause" {
        engine.predict("The station is open. He", "", true) shouldBe present
        engine.predict("The station is open. She ", "", true) shouldBe listOf("is", "was", "said")
        engine.predict("The trains are running. It", "", true) shouldBe listOf("is", "was", "would")
        engine.predict("She doesn't like coffee. He", "", true) shouldBe present
    }
    "preserve the relative order of the remaining candidates after two promotions" {
        engine.predict("The gates are closed. They", "", true) shouldBe listOf("are", "said", "were")
        engine.predict("The gates were closed. They", "", true) shouldBe listOf("said", "were", "are")
    }
    "avoid short reactions, mixed tenses, explicit time shifts and a clipped subject" {
        for (before in listOf(
            "That is nice! He", "This is how it was. He", "Tomorrow is a holiday. He",
            "We are all ready. HE", "We are all ready. he", "We are all ready.\nHe",
            "A value is in foo_bar. He", "The result is 30. He",
        )) engine.predict(before, "", true) shouldBe was
        engine.predict("The station is open. He", "", false) shouldBe was
        engine.predict("Earlier. The station is open. He", "", false) shouldBe present
    }
    "avoid text ahead, addresses, punctuation within code and unclosed quotation" {
        engine.predict("The station is open. He", " went", true) shouldBe was
        engine.predict("The station is open. He", "llo", true) shouldBe emptyList()
        engine.predict("The value is @work. He", "", true) shouldBe was
        engine.predict("The value is name:ready. He", "", true) shouldBe was
        engine.predict("The result is ready. “He", "", true) shouldBe was
    }
    "do not synthesize unavailable forms and preserve the empty-field and model paths" {
        val tiny = EnglishNextWords("he\twas\tdid".reader().buffered())
        tiny.predict("The station is open. He", "", true) shouldBe listOf("was", "did")
        engine.predict("He", "", true) shouldBe listOf("was", "is", "has")
        engine.lookup("The station is open. He", "", true).canSupplement shouldBe false
        engine.lookup("Everyone is nearly ready", "", true).canSupplement shouldBe true
    }
})
