// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

class DraftCheckTest : StringSpec({
    "A prepared model does not start or finish a review" {
        val gate = DraftCheck()
        gate.checking() shouldBe false
        gate.finish(null) shouldBe false
        gate.current(null) shouldBe false
        gate.cancel() shouldBe false
    }
    "A tap skips just this check even before the first inference" {
        val gate = DraftCheck()
        val initial = gate.begin()
        gate.checking() shouldBe true
        gate.finish(initial) shouldBe true
        gate.finish(initial) shouldBe false
        gate.current(initial) shouldBe false
        gate.checking() shouldBe false
        val retry = gate.begin()
        gate.finish(initial) shouldBe false
        gate.current(retry) shouldBe true
        gate.finish(retry) shouldBe true
    }
    "Hiding the editor invalidates pending reads without invalidating a fresh review" {
        val gate = DraftCheck()
        val previous = gate.begin()
        gate.cancel() shouldBe true
        gate.cancel() shouldBe false
        val live = gate.begin()
        gate.finish(previous) shouldBe false
        gate.current(live) shouldBe true
        gate.finish(live) shouldBe true
    }
    "A late first model cannot close the next model or a reused draft" {
        val gate = DraftCheck()
        val previous = gate.begin()
        val replacement = gate.begin()
        gate.current(previous) shouldBe false
        gate.finish(previous) shouldBe false
        gate.checking() shouldBe true
        gate.finish(replacement) shouldBe true
    }
    "Skip, back and the asynchronous result compete for exactly one exit" {
        val gate = DraftCheck()
        repeat(12) {
            val begin = CountDownLatch(1)
            val wins = AtomicInteger(0)
            val ticket = gate.begin()
            val actions = List(3) { type -> thread {
                begin.await()
                if (if (type == 0) gate.cancel() else gate.finish(ticket)) wins.incrementAndGet()
            } }
            begin.countDown()
            actions.forEach { it.join() }
            wins.get() shouldBe 1
            gate.checking() shouldBe false
        }
    }
})
