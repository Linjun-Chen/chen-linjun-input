// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified.choice

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import java.security.MessageDigest

class CompactChoiceTest : StringSpec({
    val folder = sequenceOf("src/main/assets", "app/src/main/assets")
        .map { File(it, "choice") }.first { it.isDirectory }
    val table by lazy { MandarinChoices(File(folder, "spellings.bin").inputStream()) }

    "the keystroke scoring graph and Han token mapping are pinned together" {
        val model = File(folder, "lm_step.ort")
        model.length() shouldBe ChoiceModel.GRAPH_BYTES.toLong()
        val sum = MessageDigest.getInstance("SHA-256").digest(model.readBytes())
        sum.joinToString("") { "%02x".format(it) } shouldBe
            "e036febfb8f7bdf941f1637be127ff539ea95b937a4c2a27f4c6ab897138fc6c"
        MessageDigest.getInstance("SHA-256").digest(File(folder, "chars.bin").readBytes())
            .joinToString("") { "%02x".format(it) } shouldBe
            "812246fbf25a1964a0090e69712492e7deaa45028e4ef70f4a35261aad42e569"
    }

    "Flypy can promote a seventh item past shorter readings when the score is strong" {
        val menu = table.prepare("double_pinyin_flypy", "njzikzcy",
            arrayOf("男子口存", "男子", "难字", "喃字", "楠梓", "难", "南子口村"))!!
        menu.choose(floatArrayOf(-3.890072f, 1.044748f)) shouldBe 7
        menu.choose(floatArrayOf(0f, 0f)) shouldBe 0
    }

    "a repeated syllable keeps its slot and partial input cannot reuse the previous score" {
        val candidates = arrayOf("村名力存", "村名", "存", "村", "寸", "忖", "村明利村")
        val menu = table.prepare("double_pinyin_flypy", "cymklicy", candidates)!!
        menu.choose(floatArrayOf(-4.403719f, -0.033355f)) shouldBe 7
        table.prepare("double_pinyin_flypy", "cymklic", candidates) shouldBe null
    }
})
