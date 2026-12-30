// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class SpeechLanguageMenuTest : StringSpec({
    for (bits in 0..7) {
        "installed pack subset $bits is identical across UI languages and shows no missing model" {
            fun list(english: Boolean) = SpeechLanguageMenu.choices(
                bits and 1 != 0, bits and 2 != 0, bits and 4 != 0, english,
            )
            val expected = buildSet {
                if (bits and 1 != 0) addAll(setOf("auto", "zh", "en"))
                if (bits and 2 != 0) add("x-asr")
                if (bits and 4 != 0) add("parakeet-v2")
            }
            list(false).map { it.id } shouldBe list(true).map { it.id }
            for (choices in listOf(list(false), list(true))) {
                choices.map { it.id }.toSet() shouldBe expected
                choices.map { it.name }.toSet().size shouldBe expected.size
                choices.all { it.detail.isNotBlank() && it.name.isNotBlank() } shouldBe true
                choices.size shouldBe expected.size
            }
        }
    }
    "do not save a missing, stale or already selected recognizer" {
        val choices = SpeechLanguageMenu.choices(true, true, false, false)
        for (key in listOf("", "parakeet-v2", "auto", "zh-Hans", "English")) {
            SpeechLanguageMenu.canSave(key, "auto", choices) shouldBe false
        }
        SpeechLanguageMenu.canSave("x-asr", "auto", choices) shouldBe true
        SpeechLanguageMenu.canSave("x-asr", "auto", emptyList()) shouldBe false
    }
    "setup offers a shortcut only after a complete speech installation with a real choice" {
        for (done in listOf(true,false)) for (speech in listOf(true,false)) for (n in 0..5) {
            SpeechLanguageMenu.suggestPicker(done, speech, n) shouldBe (done && speech && n >= 2)
        }
    }
})
