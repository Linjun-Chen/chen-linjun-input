// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class KeyboardSetupTest : StringSpec({
    "the first step uses the installed label and explains that typing needs no microphone" {
        for (english in listOf(true, false)) for (name in listOf("Chen Linjun Input (Test)", "陈林君输入法")) {
            val step = checkNotNull(KeyboardSetup.DISABLED.guide(name, english))
            step.heading.contains("1") shouldBe true
            step.instruction.contains(name) shouldBe true
            step.instruction.contains(if (english) "microphone" else "麦克风") shouldBe true
            step.button.contains(if (english) "settings" else "设置") shouldBe true
        }
    }
    "already enabled keyboards skip the settings detour" {
        for (english in listOf(true, false)) {
            val step = checkNotNull(KeyboardSetup.SELECT.guide("My keyboard", english))
            step.heading.contains("2") shouldBe true
            step.instruction.contains("My keyboard") shouldBe true
            step.button shouldBe if (english) "Choose keyboard" else "选择键盘"
        }
    }
    "an active keyboard never hides practice behind an onboarding action" {
        for (english in listOf(true, false)) KeyboardSetup.ACTIVE.guide("IME", english) shouldBe null
    }
})
