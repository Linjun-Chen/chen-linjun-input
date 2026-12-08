"""Regression coverage for the Windows preflight check and same-take retry."""

from array import array
from math import pi, sin
from pathlib import Path
from random import Random
from tempfile import TemporaryDirectory
from threading import Event
from types import SimpleNamespace
import unittest
from unittest.mock import Mock, patch

from dictation_window import DictationWindow, RecordingToReview
from speech_detection import RATE, WINDOW, SpeechDecision, SpeechDetector, detector_samples


class SpeechDetectorTest(unittest.TestCase):
    def test_match_detector_rate_without_changing_recognizer_input(self):
        signal = array("h", [10, 20, 30, 40])
        self.assertEqual(detector_samples(signal, 32_000).tolist(), [15, 35])
        self.assertEqual(detector_samples(signal, 8_000).tolist(), [10, 10, 20, 20, 30, 30, 40, 40])
        self.assertEqual(detector_samples(array("h", [30]) * 441, 44_100).tolist(), [30] * 160)
        self.assertIs(detector_samples(signal, RATE), signal)

    def test_flat_and_too_short_recordings_need_no_detector(self):
        detector = SpeechDetector()
        with patch.object(detector, "_load") as load:
            for pcm in (b"", bytes(RATE // 10), (array("h", [600]) * RATE).tobytes()):
                self.assertIs(detector.check(pcm, RATE, cancelled=lambda: False), SpeechDecision.EMPTY)
            load.assert_not_called()

    def test_every_take_resets_the_detector(self):
        repeated = array("h", [-1000, 1000]) * (3 * WINDOW)
        vad = Mock()
        vad.empty.return_value = True
        vad.is_speech_detected.side_effect = lambda: vad.reset.call_count == 1
        detector = SpeechDetector()
        with patch.object(detector, "_load", return_value=vad) as load:
            first = detector.check(repeated.tobytes(), RATE, cancelled=lambda: False)
            second = detector.check(repeated.tobytes(), RATE, cancelled=lambda: False)
        self.assertIs(first, SpeechDecision.RECOGNIZE)
        self.assertIs(second, SpeechDecision.REVIEW)
        self.assertEqual(vad.reset.call_count, 2)
        load.assert_called_once()

    def test_quiet_retry_requires_a_sustained_voiced_interval(self):
        vad = Mock()
        vad.empty.return_value = True
        vad.is_speech_detected.side_effect = lambda: vad.reset.call_count == 2
        rng = Random(102)
        voiced = array("h", (round(55 * sin(2 * pi * 200 * i / RATE)) for i in range(RATE // 4)))
        noise = array("h", (rng.randint(-55, 55) for _ in voiced))
        lead_in = array("h", [0]) * (RATE // 5)
        for signal, outcome in ((voiced, SpeechDecision.RECOGNIZE), (noise, SpeechDecision.REVIEW)):
            vad.reset.reset_mock()
            pcm = (lead_in + signal + lead_in).tobytes()
            detector = SpeechDetector()
            with patch.object(detector, "_load", return_value=vad):
                self.assertIs(detector.check(pcm, RATE, cancelled=lambda: False), outcome)
            self.assertEqual(vad.reset.call_count, 2)

    def test_modified_detector_is_rejected_before_native_load(self):
        fake_sherpa = SimpleNamespace(VadModelConfig=Mock(), VoiceActivityDetector=Mock())
        with TemporaryDirectory() as directory:
            path = Path(directory) / "silero_vad.onnx"
            path.write_bytes(b"corrupt")
            with patch.dict("sys.modules", {"sherpa_onnx": fake_sherpa}), patch("speech_detection.MODEL", path):
                with self.assertRaisesRegex(ValueError, "Speech detector checksum mismatch"):
                    SpeechDetector()._load()
        fake_sherpa.VoiceActivityDetector.assert_not_called()

    def test_uncertain_take_skips_decode_and_retry_uses_original_bytes_and_rate(self):
        pcm = b"same recording"
        window = SimpleNamespace(
            model="sensevoice", model_dir=None, language="en", engine=object(),
            speech_detector=Mock(), closing=Event(), number_review_dir=None, model_paths={},
            alternate_recognizer=None, mandarin_review_dir=None, mandarin_recognizer=None,
        )
        window.speech_detector.check.return_value = SpeechDecision.REVIEW
        with patch("dictation_window.decode", return_value="One.") as decode:
            self.assertEqual(DictationWindow.transcribe(window, pcm, 48_000), RecordingToReview(pcm, 48_000))
            decode.assert_not_called()
            self.assertEqual(DictationWindow.transcribe(window, pcm, 48_000, check_speech=False)[0], "One.")
            self.assertIs(decode.call_args.args[1], pcm)
            self.assertEqual(decode.call_args.args[2], 48_000)
        window.speech_detector.check.assert_called_once()


if __name__ == "__main__":
    unittest.main()
