// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import kotlin.math.abs

class ShortVoiceCheckTest : StringSpec({
    "a simultaneous cough still permits recovering a faint real word" {
        val y = FloatArray(46).apply { this[0] = .91f; this[42] = .02f }
        ShortVoiceCheck.speech(y) shouldBe .91f
        ShortVoiceCheck.event(y) shouldBe true
        y[42] = .01999f
        ShortVoiceCheck.event(y) shouldBe false
    }
    "nonverbal hints cover the intended event classes only" {
        val event = setOf(13, 15, 19, 23, 33, 34, 36, 42, 43, 44, 45)
        for (i in 0..45) {
            val y = FloatArray(46).apply { this[i] = .2f }
            ShortVoiceCheck.event(y) shouldBe (i in event)
        }
    }
    "invalid output cannot request extra confirmation or recover quiet speech" {
        ShortVoiceCheck.speech(null) shouldBe -1f
        ShortVoiceCheck.event(null) shouldBe false
        ShortVoiceCheck.event(FloatArray(45) { 1f }) shouldBe false
        for (v in listOf(Float.NaN, Float.POSITIVE_INFINITY, -1f, 1.01f)) {
            val scores = FloatArray(46).apply { this[12] = .97f; this[43] = v }
            ShortVoiceCheck.speech(scores) shouldBe -1f
            ShortVoiceCheck.event(scores) shouldBe false
        }
    }
    "no accumulation of many faint classes or side effects on model output" {
        val y = FloatArray(46) { .015f }.apply { this[12] = .9f }
        val old = y.copyOf()
        ShortVoiceCheck.event(y) shouldBe false
        ShortVoiceCheck.speech(y) shouldBe .9f
        y.contentEquals(old) shouldBe true
    }
    val n = ShortVoiceCheck.FRAME
    val word = FloatArray(8000) { if (it % 2 == 1) .003f else -.003f }
    "only short uncertain speech is a candidate for preview" {
        ShortVoiceCheck.review(0, .95f) shouldBe true
        ShortVoiceCheck.review(3999, .9f) shouldBe true
        ShortVoiceCheck.review(4000, .5f) shouldBe true
        ShortVoiceCheck.review(4000, .5999f) shouldBe true
        ShortVoiceCheck.review(4000, .6f) shouldBe false
        ShortVoiceCheck.review(4500, -1f) shouldBe true
        ShortVoiceCheck.review(16000, .4999f) shouldBe true
        ShortVoiceCheck.review(48000, .25f) shouldBe true
        ShortVoiceCheck.review(48001, .25f) shouldBe false
        ShortVoiceCheck.review(8000, -1f) shouldBe false
        ShortVoiceCheck.review(8000, Float.NaN) shouldBe false
    }
    "a missing model or cancelled job cannot bypass the original detector" {
        val check = ShortVoiceCheck()
        check.tryQuiet(null, word, word.size, .003) { false } shouldBe false
        check.tryQuiet(null, word, word.size, .003) { true } shouldBe false
        check.finish(null, word) { false }
        check.classified() shouldBe false
        check.recoveredQuietSpeech() shouldBe false
        check.needsPreview() shouldBe false
    }
    "the extra check never accepts a tap, constant, incomplete, overly loud or silent recording" {
        ShortVoiceCheck.recoverable(word, word.size, .003) shouldBe true
        ShortVoiceCheck.recoverable(word, word.size+1, .003) shouldBe false
        ShortVoiceCheck.recoverable(word, 3999, .003) shouldBe false
        ShortVoiceCheck.recoverable(word, word.size, .02) shouldBe false
        ShortVoiceCheck.recoverable(word, word.size, .00001) shouldBe false
        ShortVoiceCheck.recoverable(word, word.size, Double.NaN) shouldBe false
        ShortVoiceCheck.recoverable(FloatArray(8000) { .003f }, 8000, .003) shouldBe false
        ShortVoiceCheck.recoverable(FloatArray(8000) { if (it == 300) .1f else 0f }, 8000, .006) shouldBe false
    }
    "padding, gain and DC removal are limited to the model window" {
        val before = FloatArray(8000) { word[it]+.02f }
        val source = before.copyOf(10000).also { it[8001] = .99f }
        val frame = FloatArray(n) { 1f }
        ShortVoiceCheck.window(source, before.size, frame) shouldBe true
        frame.take((n-8000)/2).all { it == 0f } shouldBe true
        frame.takeLast((n-8000)/2).all { it == 0f } shouldBe true
        (abs(frame[n/2] + .3f) < .0001f) shouldBe true
        source.copyOf(8000).contentEquals(before) shouldBe true
        ShortVoiceCheck.window(FloatArray(8000) { .25f }, 8000, frame) shouldBe false
        ShortVoiceCheck.window(before, 8001, frame) shouldBe false
        ShortVoiceCheck.window(FloatArray(n) { Float.NaN }, n, frame) shouldBe false
    }
    "tail speech survives a quiet start and the bounded classifier ignores long dictation" {
        val frame = FloatArray(n)
        ShortVoiceCheck.window(FloatArray(38000) + word, 46000, frame) shouldBe true
        (frame.last() > .29f) shouldBe true
        ShortVoiceCheck.window(FloatArray(48001), 48001, frame) shouldBe false
        ShortVoiceCheck.window(frame, n, frame) shouldBe false
    }
    "whispers count as speech and nonverbal sounds alone do not" {
        val y = FloatArray(46)
        y[13] = 1f
        y[42] = 1f
        ShortVoiceCheck.speech(y) shouldBe 0f
        y[12] = .7f
        ShortVoiceCheck.speech(y) shouldBe .7f
        y[0] = .92f
        ShortVoiceCheck.speech(y) shouldBe .92f
        y[3] = Float.NaN
        ShortVoiceCheck.speech(y) shouldBe -1f
        ShortVoiceCheck.speech(y.copyOf(45)) shouldBe -1f
    }
})
