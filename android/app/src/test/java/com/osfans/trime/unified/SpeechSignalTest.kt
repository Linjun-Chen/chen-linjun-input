// SPDX-License-Identifier: MIT
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import kotlin.math.PI
import kotlin.math.sin

class SpeechSignalTest : StringSpec({
    fun phrase(length: Int, amplitude: Float) = FloatArray(length) { i ->
        val gain = if ((i / 1600) % 3 == 1) 1.0 else 0.05
        // Several harmonics, so a pulsing sine wave is tested separately as an alert.
        val wave = sin(i * PI / 40.0) + 0.21 * sin(i * PI / 5.0)
        (amplitude * gain * wave).toFloat()
    }
    "No frames, DC, isolated clicks, steady signals and nonfinite PCM" {
        listOf(
            FloatArray(0), FloatArray(16000), FloatArray(16000) { 0.1f },
            FloatArray(16000) { (1000 + it % 3) / 32768f },
            FloatArray(24000).apply { this[1234] = 0.2f },
            FloatArray(24000) { sin(it * PI / 10.0).toFloat() * 0.5f },
            phrase(24000, 0.2f).apply { this[132] = Float.NaN },
        ).forEach { p ->
            (SpeechSignal.prepare(p, p.size, true) == null) shouldBe true
            (SpeechSignal.prepare(p, p.size, false) == null) shouldBe true
        }
    }
    "Ringing and intermittent low rumble are ignored. A voice after a chime still passes" {
        val alert = FloatArray(48000) { i ->
            if ((i / 4000) % 3 == 0) 0f
            else (0.08 * (sin(i * PI * 410 / 8000) + sin(i * PI * 445 / 8000))).toFloat()
        }
        val hum = FloatArray(32000) { i ->
            (0.2 * sin(i * PI / 80.0) * (0.3 + 0.7 * sin(i * PI / 12000))).toFloat()
        }
        for (p in listOf(alert, hum, FloatArray(26000) { i -> if (i % 4000 == 11) 0.55f else 0f })) {
            (SpeechSignal.prepare(p, p.size, true) == null) shouldBe true
        }
        val conversation = alert + phrase(12000, 0.1f)
        (SpeechSignal.prepare(conversation, conversation.size, true) === conversation) shouldBe true
    }
    "Weak speech is boosted only over the recorded range and never in place" {
        val p = phrase(32000, 24 / 32768f)
        val raw = p.copyOf()
        p.fill(0.98f, 27913)
        val enhanced = checkNotNull(SpeechSignal.prepare(p, 27913, true))
        enhanced.size shouldBe 27913
        (enhanced.max() in 0.14f..0.16f) shouldBe true
        (SpeechSignal.peakRms(enhanced) in 0.09..0.13) shouldBe true
        p.copyOf(27913).contentEquals(raw.copyOf(27913)) shouldBe true
        p.last() shouldBe 0.98f
        (SpeechSignal.prepare(p, 27913, false) === p) shouldBe true
        (SpeechSignal.prepare(enhanced, enhanced.size, true) === enhanced) shouldBe true
    }
    "Short speech, ordinary input and clipped peaks keep their original PCM" {
        listOf(phrase(12000, 0.001f), phrase(25000, 0.21f), phrase(18000, 1f)).forEach {
            (SpeechSignal.prepare(it, it.size, true) === it) shouldBe true
        }
    }
    "A DC bias cannot set the gain on a modulated signal" {
        val signal = phrase(32000, 0.002f)
        val shifted = FloatArray(signal.size) { signal[it] + 0.55f }
        val r = checkNotNull(SpeechSignal.prepare(shifted, shifted.size, true))
        (kotlin.math.abs(r.average()) < 0.0002) shouldBe true
        (r.max() in 0.14f..0.16f) shouldBe true
    }
})
