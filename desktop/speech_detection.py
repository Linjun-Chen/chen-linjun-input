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
RECOVERY_MAX_FRAMES = 2 * RATE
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


def has_voiced_run(samples, cancelled):
    """Look for sustained vocal periodicity before accepting extra gain."""
    # Estimate pitch at 4 kHz in 30 ms windows with a 10 ms step.
    reduced = [sum(samples[start:start + 4]) / 4 for start in range(0, len(samples), 4)]
    frames = []
    for start in range(0, len(reduced) - 119, 40):
        block = reduced[start:start + 120]
        mean = sum(block) / len(block)
        centered = [sample - mean for sample in block]
        frames.append((centered, sum(sample * sample for sample in centered)))
    power_floor = max(120 * 4 ** 2, max((power for _, power in frames), default=0) / 36)

    run = previous_lag = 0
    for frame, power in frames:
        if cancelled():
            return False
        lag = 0
        if power > power_floor:
            best = .70
            # A lag of 9 to 57 samples covers roughly 70–440 Hz.
            for candidate in range(9, 58):
                lead, tail = frame[:-candidate], frame[candidate:]
                dot = sum(before * after for before, after in zip(lead, tail))
                if dot <= 0:
                    continue
                norm = sqrt(sum(value * value for value in lead) * sum(value * value for value in tail))
                if norm:
                    correlation = dot / norm
                    if correlation >= best:
                        best, lag = correlation, candidate
        if not lag:
            run = 0
        elif previous_lag and abs(lag - previous_lag) <= previous_lag / 2:
            run += 1
        else:
            run = 1
        previous_lag = lag
        if run >= 7:
            return True
    return False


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
        short = len(samples) <= RECOVERY_MAX_FRAMES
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
        has_quiet_gaps = quiet_frames * 5 >= len(powers)
        if has_quiet_gaps:
            gain = min(9, max(1, .029 / peak))
        else:
            gain = min(8, max(1, .022 / peak))
        support_power = WINDOW * (32768 * max(MIN_RMS, peak * .07)) ** 2

        if self._vad is None:
            self._vad = self._load()
        decision = self._scan(samples, starts, powers, gain, support_power, cancelled)
        # Give a very soft, short take a second pass with more gain. Require
        # a sustained voiced interval as well as the detector's speech result.
        recovery_gain = min(24, .029 / peak)
        if decision is not SpeechDecision.REVIEW or not short or not has_quiet_gaps or recovery_gain <= gain:
            return decision
        second = self._scan(samples, starts, powers, recovery_gain, support_power, cancelled)
        if second is SpeechDecision.RECOGNIZE and not has_voiced_run(samples, cancelled):
            return SpeechDecision.EMPTY if cancelled() else SpeechDecision.REVIEW
        return second

    def _scan(self, samples, starts, powers, gain, support_power, cancelled):
        scale = gain / 32768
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
