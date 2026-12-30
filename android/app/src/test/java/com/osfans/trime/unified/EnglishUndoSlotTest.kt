// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class EnglishUndoSlotTest : StringSpec({
    val typed = "im"
    "an idle slot does not reserve any key" {
        val slot = EnglishUndoSlot<String>()
        slot.occupied shouldBe false
        slot.at(0, 0) shouldBe false
        slot.expire(typed) shouldBe false
    }
    "eight second timeout releases the edit but never yields the key to another action" {
        val slot = EnglishUndoSlot<String>()
        slot.show(typed, 4)
        slot.expire(typed) shouldBe true
        slot.action shouldBe null
        slot.occupied shouldBe true
        slot.at(4, 4) shouldBe true
        slot.expire(typed) shouldBe false
    }
    "motion or selection invalidates an expired slot" {
        val slot = EnglishUndoSlot<String>()
        slot.show(typed, 4)
        slot.expire(typed)
        slot.at(3, 3) shouldBe false
        slot.at(4, 5) shouldBe false
        slot.clear()
        slot.at(4, 4) shouldBe false
        slot.occupied shouldBe false
    }
    "a stale callback cannot cancel an equivalent newer offer" {
        val slot = EnglishUndoSlot<String>()
        val next = String(charArrayOf('i', 'm'))
        slot.show(typed, 4)
        slot.show(next, 4)
        slot.expire(typed) shouldBe false
        (slot.action === next) shouldBe true
        slot.expire(next) shouldBe true
        slot.show(typed, 9)
        slot.action shouldBe typed
        slot.at(9, 9) shouldBe true
    }
    "editor changes clear the undo and ignore its old timer" {
        val slot = EnglishUndoSlot<String>()
        slot.show(typed, 4)
        slot.clear()
        slot.expire(typed) shouldBe false
        slot.action shouldBe null
        slot.occupied shouldBe false
    }
})
