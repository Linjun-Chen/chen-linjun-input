// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class OfflineSetupTest : StringSpec({
    val kinds = OfflineSetup.kinds
    val files = kinds.map { it.filename }

    "only the three recommended packs are part of the starter" {
        files shouldBe listOf("suishen-speech-v1.zip", "suishen-mixed-speech-v1.zip", "suishen-grammar-v1.zip")
        OfflineSetup.included(files.reversed()) shouldBe kinds
        for (kind in kinds) PackSource.Included(kind).expected shouldBe kind
        for (kind in Enhancements.Kind.entries - kinds.toSet()) {
            shouldThrow<IllegalArgumentException> { PackSource.Included(kind) }
        }
    }

    "ordinary updates have no setup action and leave previously installed data alone" {
        OfflineSetup.included(emptyList()) shouldBe emptyList()
        OfflineSetup.missing(kinds) { true } shouldBe emptyList()
    }

    "unexpected names, omissions and duplicates disable the embedded path" {
        for (names in listOf(files.drop(1), files + files.first(), files + "../escape", files.map { "../$it" },
            listOf(files[0], files[0], files.last()), files.map { it.uppercase() })) {
            OfflineSetup.included(names) shouldBe emptyList()
        }
    }

    "resuming never downloads or installs finished items twice" {
        for (mask in 0..7) {
            val expected = kinds.filterIndexed { index, _ -> (mask and (1 shl index)) == 0 }
            OfflineSetup.missing(kinds + kinds) { mask and (1 shl kinds.indexOf(it)) != 0 } shouldBe expected
        }
    }

    "free space budget accounts for grammar staging, one copy of each and a reserve" {
        OfflineSetup.reserve(kinds) { 500L } shouldBe 2_000L + 64L * 1024 * 1024
        OfflineSetup.reserve(kinds.take(2)) { 500L } shouldBe 1_000L + 64L * 1024 * 1024
        OfflineSetup.reserve(kinds + kinds) { 1L shl 31 } shouldBe (1L shl 33) + 64L * 1024 * 1024
    }

    "only the newly installed, requested model on a ready keyboard can auto-apply" {
        OfflineSetup.shouldApply(12L, 13L, true, true, true) shouldBe true
        OfflineSetup.shouldApply(0L, 1L, true, true, true) shouldBe true
        OfflineSetup.shouldApply(null, 13L, true, true, true) shouldBe false
        OfflineSetup.shouldApply(12L, 14L, true, true, true) shouldBe false
        OfflineSetup.shouldApply(12L, 13L, false, true, true) shouldBe false
        OfflineSetup.shouldApply(12L, 13L, true, false, true) shouldBe false
        OfflineSetup.shouldApply(12L, 13L, true, true, false) shouldBe false
        OfflineSetup.shouldApply(Long.MAX_VALUE, Long.MIN_VALUE, true, true, true) shouldBe false
    }
})
