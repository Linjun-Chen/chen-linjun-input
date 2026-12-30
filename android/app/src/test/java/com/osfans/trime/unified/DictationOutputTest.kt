// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.SharedPreferences
import android.text.InputType
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.lang.reflect.Proxy

private fun preferences(values: Map<String, Boolean> = emptyMap()): SharedPreferences =
    Proxy.newProxyInstance(SharedPreferences::class.java.classLoader, arrayOf(SharedPreferences::class.java)) { _, method, args ->
        when (method.name) {
            "getBoolean" -> values[args[0] as String] ?: args[1]
            else -> error("Unexpected preference access: ${method.name}")
        }
    } as SharedPreferences

class DictationOutputTest : StringSpec({
    "plain fields that disable suggestions still accept dictation without a confirmation" {
        VoiceOptions.proseField(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) shouldBe true
        VoiceOptions.proseField(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT) shouldBe true
        VoiceOptions.proseField(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD) shouldBe false
        VoiceOptions.proseField(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS) shouldBe false
        VoiceOptions.proseField(InputType.TYPE_CLASS_NUMBER) shouldBe false
    }

    "fresh profiles insert short dictation and review long dictation" {
        VoiceOptions.insertOnStop(preferences(), true) shouldBe true
        VoiceOptions.insertOnStop(preferences(), false) shouldBe false
    }

    "the previous preview preference survives upgrading short dictation" {
        val previous = preferences(mapOf("insert_on_stop" to false))
        VoiceOptions.insertOnStop(previous, true) shouldBe false
        VoiceOptions.insertOnStop(previous, false) shouldBe false
        VoiceOptions.insertOnStop(preferences(mapOf("insert_on_stop" to true)), false) shouldBe false
    }

    "each explicit output mode overrides its own default" {
        val switched = preferences(mapOf("short_insert_on_stop" to false, "long_insert_on_stop" to true))
        VoiceOptions.insertOnStop(switched, true) shouldBe false
        VoiceOptions.insertOnStop(switched, false) shouldBe true
        val shortOnly = preferences(mapOf("short_insert_on_stop" to false))
        VoiceOptions.insertOnStop(shortOnly, false) shouldBe false
    }
})
