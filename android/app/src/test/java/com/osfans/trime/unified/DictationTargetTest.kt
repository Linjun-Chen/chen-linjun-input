// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class DictationTargetTest : StringSpec({
    val editor = DictationTarget("chat", 100, 15, "compose")
    "only the same editor can show a retained preview" {
        editor.matches("chat", 100, 15, "compose") shouldBe true
        editor.matches("chat", 100, 16, "compose") shouldBe false
        editor.matches("chat", 100, 0, "compose") shouldBe false
        editor.matches("chat", 100, 15, "search") shouldBe false
        editor.matches("chat", 100, 15, null) shouldBe false
    }
    "a matching id does not override an app or user change" {
        editor.matches("chat", 101, 15, "compose") shouldBe false
        editor.matches("chat", -1, 15, "compose") shouldBe false
        editor.matches("other", 100, 15, "compose") shouldBe false
        editor.matches(null, 100, 15, "compose") shouldBe false
        DictationTarget(null, 100, 15, "compose").sameApp(null, 100) shouldBe false
    }
    "anonymous web editors can still review on return to the same app" {
        val web = DictationTarget("web", 62, -1, null)
        web.matches("web", 62, 0, null) shouldBe true
        web.matches("other", 62, 0, null) shouldBe false
        web.matches("web", 0, 0, null) shouldBe false
    }
})
