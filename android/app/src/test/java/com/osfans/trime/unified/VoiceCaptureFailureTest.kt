// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

private fun voiceBuffer(frames: ShortArray): SpeechCaptureBuffer =
    SpeechCaptureBuffer(16000, 1, 0).apply {
        if (frames.isNotEmpty()) append(frames, frames.size)
    }

class VoiceCaptureFailureTest :
    StringSpec({
        "system silencing takes precedence over an empty buffer and keeps the current source" {
            val failure = VoiceCapture.classifyRejection(voiceBuffer(shortArrayOf()), true)
            failure shouldBe VoiceCapture.Rejection.SILENCED
            failure.canTryOtherSource() shouldBe false
        }

        "a brief recording asks for a longer take" {
            val failure = VoiceCapture.classifyRejection(voiceBuffer(ShortArray(320)), false)
            failure shouldBe VoiceCapture.Rejection.TOO_SHORT
            failure.canTryOtherSource() shouldBe false
        }

        "missing frames can retry with the other microphone source" {
            val failure = VoiceCapture.classifyRejection(voiceBuffer(shortArrayOf()), false)
            failure shouldBe VoiceCapture.Rejection.NO_FRAMES
            failure.canTryOtherSource() shouldBe true
            VoiceCapture.Source.RECOGNITION.alternate() shouldBe VoiceCapture.Source.COMPATIBLE
            VoiceCapture.Source.COMPATIBLE.alternate() shouldBe VoiceCapture.Source.RECOGNITION
        }

        "stuck PCM with a constant offset stays out of the recognizer" {
            val audio = voiceBuffer(ShortArray(6400) { (8000 + it % 3).toShort() })
            audio.finish(false, true).size shouldBe 0
            val failure = VoiceCapture.classifyRejection(audio, false)
            failure shouldBe VoiceCapture.Rejection.NO_SIGNAL
            failure.canTryOtherSource() shouldBe true
        }

        "changing PCM rejected by the detector is distinct from a stuck microphone" {
            val audio = voiceBuffer(ShortArray(6400) { (30 * (it % 2)).toShort() })
            audio.finish(false, true).size shouldBe 0
            val failure = VoiceCapture.classifyRejection(audio, false)
            failure shouldBe VoiceCapture.Rejection.NO_SPEECH
            failure.canTryOtherSource() shouldBe true
        }
    })
