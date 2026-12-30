// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class SettingsMeasureTest : StringSpec({
    "the 393 dp phone keeps a single row with default text" {
        SettingsMeasure.stackActions(393, 1f) shouldBe false
        listOf(true,false).forEach { SettingsMeasure.singleColumn(393, 1f, it) shouldBe false }
    }

    "small windows and scaled-up text gain their own rows" {
        for ((width, scale) in listOf(320 to 1f, 320 to .8f, 360 to 1.3f, 393 to 1.5f, 420 to 2f)) {
            SettingsMeasure.stackActions(width, scale) shouldBe true
            SettingsMeasure.singleColumn(width, scale, false) shouldBe true
            SettingsMeasure.singleColumn(width, scale, true) shouldBe true
        }
    }

    "compact search and back buttons keep room for the title" {
        SettingsMeasure.compactHeader(393, 1f, true) shouldBe true
        SettingsMeasure.compactHeader(393, 1f, false) shouldBe false
        SettingsMeasure.compactHeader(400, 1f, true) shouldBe false
        SettingsMeasure.compactHeader(393, 1.5f, false) shouldBe true
        SettingsMeasure.compactHeader(320, .8f, false) shouldBe true
        SettingsMeasure.compactHeader(680, 2f, true) shouldBe false
    }

    "brand headings give English and larger type extra room" {
        SettingsMeasure.titleSize(393, 1f, true) shouldBe 19
        SettingsMeasure.titleSize(393, 1f, false) shouldBe 22
        SettingsMeasure.titleSize(393, 1.5f, false) shouldBe 20
        SettingsMeasure.titleSize(600, 1f, true) shouldBe 21
        for (scale in listOf(.8f, 1f, 1.3f, 2f)) {
            for (width in 260..700 step 6) for (english in listOf(true, false)) {
                if (SettingsMeasure.compactHeader(width, scale, english)) {
                    SettingsMeasure.compactDetail(width, scale, english) shouldBe true
                }
            }
        }
    }

    "narrow detail pages keep the back and search targets but collapse their captions" {
        SettingsMeasure.compactDetail(393, 1f, true) shouldBe true
        SettingsMeasure.compactDetail(393, 1f, false) shouldBe false
        SettingsMeasure.compactDetail(360, 1f, false) shouldBe true
        SettingsMeasure.compactDetail(700, 1f, true) shouldBe false
    }

    "an English label may require more width but never less" {
        for (width in 280..800 step 4) for (scale in listOf(.75f,1f,1.1f,1.25f,1.6f,2f)) {
            if (SettingsMeasure.singleColumn(width, scale, false)) {
                SettingsMeasure.singleColumn(width, scale, true) shouldBe true
            }
            if (!SettingsMeasure.stackActions(width, scale)) {
                SettingsMeasure.stackActions(width + 1, scale) shouldBe false
            }
        }
    }
})
