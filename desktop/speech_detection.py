# SPDX-License-Identifier: MIT
"""Screen Windows recordings locally while keeping the original PCM for dictation."""

from array import array
from enum import Enum, auto
from hashlib import file_digest
from math import sqrt
from pathlib import Path
import sys


RATE = 16_000
WINDOW = 512
MIN_RMS = .00018
MODEL = Path(__file__).with_name("silero_vad.onnx")
MODEL_SHA256 = "9e2449e1087496d8d4caba907f23e0bd3f78d91fa552479bb9c23ac09cbb1fd6"


class SpeechDecision(Enum):
    EMPTY = auto()
    REVIEW = auto()
    RECOGNIZE = auto()


def detector_samples(samples, rate):
    if rate == RATE:
        return samples

    # Downsample into bins for the detector alone. Below 16 kHz, repeat
    # samples where a bin has no additional source frames.
    count = len(samples) * RATE // rate
    output = array("h")
    start = 0
    for index in range(1, count + 1):
        end = index * rate // RATE
        block = samples[start:max(start + 1, end)]
        output.append(round(sum(block) / len(block)))
        start = end
    return output


class SpeechDetector:
    def __init__(self):
        self._vad = None

    def _load(self):
        from sherpa_onnx import VadModelConfig, VoiceActivityDetector

        with MODEL.open("rb") as source:
            if file_digest(source, "sha256").hexdigest() != MODEL_SHA256:
                raise ValueError("Speech detector checksum mismatch. Extract the Windows preview again.")
        config = VadModelConfig()
        config.silero_vad.model = str(MODEL)
        config.silero_vad.window_size = WINDOW
        config.silero_vad.threshold = .50
        config.silero_vad.min_speech_duration = .128
        return VoiceActivityDetector(config, 25)

    def check(self, pcm, rate, *, cancelled):
        if cancelled() or len(pcm) < 2 * (rate // 10):
            return SpeechDecision.EMPTY
        samples = array("h")
        samples.frombytes(pcm)
        if sys.byteorder != "little":
            samples.byteswap()
        if max(samples) - min(samples) <= 2:
            return SpeechDecision.EMPTY

        samples = detector_samples(samples, rate)
        samples.extend([0] * (-len(samples) % WINDOW))
        starts = range(0, len(samples), WINDOW)
        powers = [sum(sample * sample for sample in samples[start:start + WINDOW]) for start in starts]
        peak_power = max(powers)
        peak = sqrt(peak_power / WINDOW) / 32768
        if peak < MIN_RMS:
            return SpeechDecision.REVIEW
        # Recover quiet speech for the detector. The decoder still receives
        # the original waveform, including its pauses and recording level.
        quiet_frames = sum(power <= peak_power / 64 for power in powers)
        if quiet_frames * 5 >= len(powers):
            gain = min(9, max(1, .029 / peak))
        else:
            gain = min(8, max(1, .022 / peak))
        scale = gain / 32768
        support_power = WINDOW * (32768 * max(MIN_RMS, peak * .07)) ** 2

        if self._vad is None:
            self._vad = self._load()
        vad = self._vad
        vad.reset()
        recent = 0
        for start, power in zip(starts, powers):
            if cancelled():
                return SpeechDecision.EMPTY
            recent = ((recent << 1) & 1023) | int(power >= support_power)
            vad.accept_waveform([sample * scale for sample in samples[start:start + WINDOW]])
            if vad.is_speech_detected() and recent.bit_count() >= 4:
                return SpeechDecision.RECOGNIZE
            while not vad.empty():
                vad.pop()
        return SpeechDecision.REVIEW
