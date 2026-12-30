// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class PracticeReturnTest : StringSpec({
    for (y in listOf(0, 3, 400)) {
        "only the first real open-close cycle returns to $y" {
            val position = PracticeReturn()
            position.start(y, false)
            position.onIme(false) shouldBe false
            position.take(false) shouldBe null
            position.onIme(true) shouldBe false
            position.onIme(true) shouldBe false
            position.onIme(false) shouldBe true
            position.onIme(false) shouldBe false
            position.take(false) shouldBe y
            position.take(false) shouldBe null
            position.onIme(true) shouldBe false
            position.onIme(false) shouldBe false
        }
    }
    "editing directly, already open, and gestures do not jump" {
        val position = PracticeReturn()
        position.onIme(true) shouldBe false
        position.onIme(false) shouldBe false
        position.start(10, true)
        position.onIme(true) shouldBe false
        position.onIme(false) shouldBe false
        for (pending in listOf(false, true)) {
            position.start(100, false)
            position.onIme(true)
            if (pending) position.onIme(false) shouldBe true
            position.clear()
            position.onIme(false) shouldBe false
            position.take(false) shouldBe null
        }
    }
    "reopening before the layout callback avoids a jump" {
        val position = PracticeReturn()
        position.start(35, false)
        position.onIme(true)
        position.onIme(false) shouldBe true
        position.take(true) shouldBe null
        position.onIme(true)
        position.take(false) shouldBe null
        position.onIme(false) shouldBe true
        position.take(false) shouldBe 35
    }
    "manual light and dark choices use matching dialogs on all four local pages" {
        val root = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }.canonicalFile
        val screen = root.resolve("java/local/rime/ui/UiStyle.java").readText()
        val xml = root.resolve("res/values/input_surfaces.xml").readText()
        for ((theme, tone) in listOf("Light" to "2456BB", "Dark" to "ACC8FF")) {
            screen.contains("R.style.InputPage" + theme) shouldBe true
            xml.contains("@style/InputPrompt" + theme) shouldBe true
            xml.split(">" + "#" + tone + "<").size shouldBe 3
        }
    }
})
