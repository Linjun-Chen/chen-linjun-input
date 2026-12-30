// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class TranslationSourceTest : StringSpec({
    val app = "example.keyboard.qa"
    val en = TranslationSource.marker(app, false)
    val zh = TranslationSource.marker(app, true)
    val regular = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
    val privateFlag = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
    fun request(owner: String? = app, type: Int = regular, flags: Int = privateFlag, field: String? = en, command: String? = field) =
        TranslationSource.requestedAscii(app, owner, type, flags, field, command)

    "first focus and an explicit direction change request the source language" {
        request() shouldBe true
        request(field = zh) shouldBe false
        request(field = zh, command = en) shouldBe true
        request(field = en, command = zh) shouldBe false
    }

    "ignore other editors including the sibling app, draft, or non-private fields" {
        for (id in listOf(null, "", "example.keyboard", "unrelated")) request(owner = id) shouldBe null
        for (marker in listOf(null, "draft", "example.keyboard.translation.en", en + ".extra")) {
            request(field = marker, command = en) shouldBe null
            request(command = marker) shouldBe null
        }
        request(flags = 0) shouldBe null
    }

    "honor numeric, mail, password and forced ASCII routing" {
        for (type in listOf(InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE,
            regular or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            regular or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            regular or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
        )) request(type = type) shouldBe null
        request(flags = privateFlag or EditorInfo.IME_FLAG_FORCE_ASCII, field = zh) shouldBe null
    }

    "a late command cannot interrupt composition or change another field" {
        TranslationSource.canApply(true, false, false) shouldBe true
        TranslationSource.canApply(true, true, false) shouldBe false
        TranslationSource.canApply(true, false, true) shouldBe false
        TranslationSource.canApply(false, false, false) shouldBe false
    }
})
