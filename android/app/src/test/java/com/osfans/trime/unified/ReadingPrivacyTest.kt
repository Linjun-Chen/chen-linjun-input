// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class ReadingPrivacyTest : StringSpec({
    val text = InputType.TYPE_CLASS_TEXT
    val practice = ImeDiagnostics.MAIN_PRACTICE
    val noLearning = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING

    "All Android password classes suppress learning even when a host omits flags" {
        for (type in listOf(
            text or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            text or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            text or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD,
        )) {
            PrivacyControls.literalOnly(type, 0, false) shouldBe true
            PrivacyControls.practiceReadings(true, practice, type, noLearning, false) shouldBe false
        }
    }

    "An ordinary editor still obeys privacy and no-learning switches" {
        PrivacyControls.literalOnly(text, 0, false) shouldBe false
        PrivacyControls.literalOnly(text, 0, true) shouldBe true
        PrivacyControls.literalOnly(text, noLearning, false) shouldBe true
    }

    "Only an explicitly marked in-app practice editor offers literal alternatives" {
        PrivacyControls.practiceReadings(true, practice, text or InputType.TYPE_TEXT_FLAG_MULTI_LINE,
            noLearning or EditorInfo.IME_FLAG_NO_EXTRACT_UI, false) shouldBe true
        PrivacyControls.practiceReadings(false, practice, text, noLearning, false) shouldBe false
        PrivacyControls.practiceReadings(true, practice, text, noLearning, true) shouldBe false
        PrivacyControls.practiceReadings(true, practice, text, noLearning or EditorInfo.IME_FLAG_FORCE_ASCII, false) shouldBe false
        PrivacyControls.practiceReadings(true, null, text, noLearning, false) shouldBe false
        PrivacyControls.practiceReadings(true, practice, text, 0, false) shouldBe false
        PrivacyControls.practiceReadings(true, practice, text or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            noLearning, false) shouldBe false
    }
})
