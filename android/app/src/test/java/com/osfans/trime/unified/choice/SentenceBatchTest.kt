// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified.choice

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class SentenceBatchTest : StringSpec({
    val folder = sequenceOf("src/main/assets", "app/src/main/assets")
        .map { File(it, "choice") }.first { it.isDirectory }
    val alphabet = SentenceBatch.Alphabet(File(folder, "chars.bin").inputStream())
    "prefixes are computed once and the final character is never predicted twice" {
        val b = SentenceBatch.of(arrayOf("我想喝茶", "我想喝水", "我爱喝茶"), 3, alphabet)
        b.nodes.size shouldBe 6
        b.nodes.first() shouldBe 2L
        b.nodes[1] shouldBe 6L
        b.positions.toList() shouldBe listOf(0L, 1L, 2L, 3L, 2L, 3L)
        b.steps.toList() shouldBe listOf(0L,1L,2L,3L,0L,1L,2L,3L,0L,1L,4L,5L)
        b.visible.takeLast(6).map { it.toInt() } shouldBe listOf(1,1,0,0,1,1)
        b.visible.take(6).map { it.toInt() } shouldBe listOf(1,0,0,0,0,0)
    }
    "unreadable, unequal or partial choices skip ranking" {
        SentenceBatch.of(arrayOf("我爱喝茶", "我爱喝"), 2, alphabet) shouldBe null
        SentenceBatch.of(arrayOf("我爱喝茶", "我爱喝A"), 2, alphabet) shouldBe null
        SentenceBatch.of(arrayOf("我爱喝茶", "我爱喝水"), 8, alphabet) shouldBe null
        SentenceBatch.of(arrayOf("我爱喝茶"), 1, alphabet) shouldBe null
    }
    "no other page or editor changes the result" {
        val words = arrayOf("我们明天见", "我们明天建")
        val a = SentenceBatch.of(words, 2, alphabet)
        SentenceBatch.of(arrayOf("我想喝茶", "我想喝水"), 2, alphabet)
        val b = SentenceBatch.of(words, 2, alphabet)
        a.candidates.contentEquals(b.candidates) shouldBe true
        a.visible.contentEquals(b.visible) shouldBe true
        a.nodes.contentEquals(b.nodes) shouldBe true
    }
})
