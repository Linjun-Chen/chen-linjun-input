"""Regression tests for Windows mixed-language dictation windows."""

from array import array
import unittest
from unittest.mock import patch

from dictation_probe import RATE, decode, number_review_decoder, x_asr_window_ends


class DictationWindowsTest(unittest.TestCase):
    def test_prefers_a_phrase_pause_and_keeps_a_decodable_tail(self):
        samples = array("h", [1700]) * (30 * RATE)
        samples[16 * RATE:16 * RATE + RATE // 2] = array("h", [12]) * (RATE // 2)
        self.assertEqual(list(x_asr_window_ends(samples, RATE)), [16 * RATE + RATE // 4, 30 * RATE])

        just_over_limit = array("h", [1700]) * (24 * RATE + 1)
        ends = list(x_asr_window_ends(just_over_limit, RATE))
        self.assertEqual(len(ends), 2)
        self.assertGreaterEqual(ends[-1] - ends[0], 5 * RATE)

    def test_bounds_three_minutes_at_capture_rate_without_dropping_samples(self):
        rate = 48_000
        samples = array("h", [1800]) * (180 * rate)
        ends = list(x_asr_window_ends(samples, rate))
        with patch("dictation_probe.decode_window", return_value="one") as recognize:
            text = decode(object(), samples.tobytes(), rate, model="x-asr")
        pieces = [call.args[1] for call in recognize.call_args_list]
        self.assertTrue(all(0 < len(piece) <= 24 * rate for piece in pieces))
        self.assertEqual([len(piece) for piece in pieces], [b - a for a, b in zip([0, *ends[:-1]], ends)])
        reconstructed = array("h")
        for piece in pieces:
            reconstructed.extend(piece)
        self.assertEqual(reconstructed.tobytes(), samples.tobytes())
        self.assertEqual(text, " ".join(["one"] * len(pieces)))

    def test_keeps_short_mixed_powers_and_existing_sensevoice_route(self):
        for model, seconds in (("x-asr", 24), ("x-asr", 40), ("sensevoice", 40)):
            with self.subTest(model=model):
                pcm = (array("h", [1800]) * (seconds * RATE)).tobytes()
                with patch("dictation_probe.decode_window", return_value="x的平方") as recognize:
                    self.assertEqual(decode(object(), pcm, model=model), "x的平方")
                self.assertEqual(len(recognize.call_args.args[1]), seconds * RATE)
                recognize.assert_called_once()

    def test_joins_recognizer_fragments_without_adding_sentence_punctuation(self):
        pcm = (array("h", [1800]) * (60 * RATE)).tobytes()
        with patch("dictation_probe.decode_window", side_effect=["在 Google", "Drive 同步", "词频"]):
            self.assertEqual(decode(object(), pcm, model="x-asr"), "在 Google Drive 同步词频")

    def test_reviews_only_short_sensevoice_audio_when_requested(self):
        pcm = bytes(RATE * 2)
        for model, language, recording in (("x-asr", "zh", pcm), ("sensevoice", "en", pcm),
                                           ("sensevoice", "zh", b""), ("sensevoice", "zh", pcm * 13)):
            self.assertIsNone(number_review_decoder(None, model, language, recording))
        with patch("dictation_probe.recognizer", return_value="alternate") as load, \
                patch("dictation_probe.decode", return_value="两百分之一") as recognize:
            rehear = number_review_decoder("models", "sensevoice", "zh", pcm)
            load.assert_not_called()
            self.assertEqual(rehear(), "两百分之一")
            load.assert_called_once_with("models", "sensevoice", "zh", use_itn=False)
            recognize.assert_called_once_with("alternate", pcm, RATE, model="sensevoice")


if __name__ == "__main__":
    unittest.main()
