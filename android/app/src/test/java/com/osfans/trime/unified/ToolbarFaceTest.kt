// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class ToolbarFaceTest : StringSpec({
    for (scale in listOf(.85f, 1f, 1.15f, 1.24f, 1.3f, 1.5f, 2f)) {
        "one accessible shortcut per action at font scale $scale" {
            for (height in listOf(24f, 32f, 40f, 42f, 44f, 48f, 52f, 60f)) {
                ToolbarFace.choose(height, scale, false) shouldBe ToolbarFace.ICON
                val paired = scale <= 1.24f && height >= 42f
                ToolbarFace.choose(height, scale, true) shouldBe if (paired) ToolbarFace.PAIRED else ToolbarFace.TEXT
            }
        }
    }
})
