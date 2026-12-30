// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class TranslationRequestTest : StringSpec({
    "only a completed translation is copyable" {
        val state = TranslationRequest()
        state.canCopy shouldBe false
        val task = checkNotNull(state.begin())
        state.canCopy shouldBe false
        state.complete(task, true) shouldBe true
        state.canCopy shouldBe true
        state.invalidate()
        state.canCopy shouldBe false
    }

    "editing while the model runs cannot resurrect text even after an undo" {
        val state = TranslationRequest()
        val task = checkNotNull(state.begin())
        state.invalidate()
        state.invalidate()
        state.begin() shouldBe null
        state.complete(task, true) shouldBe false
        state.canCopy shouldBe false
        val next = checkNotNull(state.begin())
        state.complete(next, true) shouldBe true
        state.canCopy shouldBe true
    }

    "changing language direction invalidates a late error and frees the model on return" {
        val state = TranslationRequest()
        val task = checkNotNull(state.begin())
        state.invalidate()
        state.complete(task, false) shouldBe false
        state.complete(checkNotNull(state.begin()), false) shouldBe true
        state.canCopy shouldBe false
    }

    "a repeated late callback cannot finish the next translation or reset copy" {
        val state = TranslationRequest()
        val old = checkNotNull(state.begin())
        state.complete(old, true) shouldBe true
        val current = checkNotNull(state.begin())
        state.canCopy shouldBe false
        state.complete(old, true) shouldBe false
        state.canCopy shouldBe false
        state.complete(current, true) shouldBe true
        state.complete(current, false) shouldBe false
        state.canCopy shouldBe true
    }
})
