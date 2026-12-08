"""Regression tests for Windows mixed-language dictation windows."""

from array import array
from hashlib import sha256
from pathlib import Path
from shutil import which
from subprocess import CalledProcessError
import sys
from tempfile import TemporaryDirectory
from types import SimpleNamespace
import unittest
from unittest.mock import Mock, patch

from dictation_probe import (
    MANDARIN_REVIEW_MODEL, MODELS, PARAKEET_MODEL, RATE, TranscriptFormatter, decode, decode_window,
    energy_review_decoder, letter_review_decoder, mandarin_review_decoder, number_review_decoder, number_review_decoders,
    pause_window_ends, recognizer,
)


class DictationWindowsTest(unittest.TestCase):
    def test_drops_only_a_decoder_generated_standalone_full_stop(self):
        samples = [204, -204] * (RATE // 2)
        engine = Mock()
        stream = engine.create_stream.return_value
        for raw, expected in ((" . ", ""), ("<|zh|>。", ""), ("句号。", "句号。"),
                              ("Period.", "Period."), ("2.5", "2.5"), ("2²", "2²"), ("²", "²")):
            with self.subTest(raw=raw):
                stream.result.text = raw
                self.assertEqual(decode_window(engine, samples, RATE), expected)

    def test_drops_flat_pcm_even_with_a_nonzero_offset(self):
        engine = Mock()
        for level in (-32768, -1000, 0, 1200, 32767):
            with self.subTest(level=level):
                self.assertEqual(decode_window(engine, [level] * RATE, RATE), "")
        self.assertEqual(decode_window(engine, [600, 599, 601, 600] * (RATE // 4), RATE), "")
        engine.create_stream.assert_not_called()

    def test_prefers_a_phrase_pause_and_keeps_a_decodable_tail(self):
        samples = array("h", [1700]) * (30 * RATE)
        samples[16 * RATE:16 * RATE + RATE // 2] = array("h", [12]) * (RATE // 2)
        self.assertEqual(list(pause_window_ends(samples, RATE)), [16 * RATE + RATE // 4, 30 * RATE])

        just_over_limit = array("h", [1700]) * (24 * RATE + 1)
        ends = list(pause_window_ends(just_over_limit, RATE))
        self.assertEqual(len(ends), 2)
        self.assertGreaterEqual(ends[-1] - ends[0], 5 * RATE)

    def test_bounds_three_minutes_at_capture_rate_without_dropping_samples(self):
        rate = 48_000
        samples = array("h", [1800]) * (180 * rate)
        ends = list(pause_window_ends(samples, rate))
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

    def test_bounds_long_mandarin_without_splitting_short_formulas(self):
        last_direct = array("h", [1800]) * (24 * RATE)
        with patch("dictation_probe.decode_window", return_value="二的平方") as recognize:
            self.assertEqual(decode(object(), last_direct.tobytes(), language="zh"), "二的平方")
            recognize.assert_called_once()
        just_over = last_direct + array("h", [1800])
        with patch("dictation_probe.decode_window", side_effect=["二的平方", "等于四"]) as recognize:
            self.assertEqual(decode(object(), just_over.tobytes(), language="zh"), "二的平方等于四")
        parts = array("h")
        for call in recognize.call_args_list:
            self.assertLessEqual(len(call.args[1]), 24 * RATE)
            parts.extend(call.args[1])
        self.assertEqual(parts, just_over)

    def test_precise_english_checks_model_and_rejects_other_languages(self):
        load = Mock(return_value="English decoder")
        sherpa = SimpleNamespace(OfflineRecognizer=SimpleNamespace(from_transducer=load))
        with TemporaryDirectory() as path, patch.dict(sys.modules, {"sherpa_onnx": sherpa}):
            directory = Path(path)
            files = MODELS[PARAKEET_MODEL]
            hashes = {}
            for name in files:
                (directory / name).write_bytes(name.encode())
                hashes[name] = sha256(name.encode()).hexdigest()
            with patch("dictation_probe.PARAKEET_FILES", hashes):
                with self.assertRaisesRegex(ValueError, "requires English"):
                    recognizer(directory, PARAKEET_MODEL, "zh")
                load.assert_not_called()
                self.assertEqual(recognizer(directory, PARAKEET_MODEL, "en"), "English decoder")
                load.assert_called_once_with(
                    encoder=str(directory / files[0]), decoder=str(directory / files[1]),
                    joiner=str(directory / files[2]), tokens=str(directory / files[3]),
                    num_threads=4, sample_rate=RATE, provider="cpu", model_type="nemo_transducer",
                    decoding_method="greedy_search",
                )
                (directory / files[0]).write_bytes(b"wrong model")
                with self.assertRaisesRegex(ValueError, "checksum mismatch: encoder.int8.onnx"):
                    recognizer(directory, PARAKEET_MODEL, "en")
                load.assert_called_once()

    def test_precise_english_bounds_long_recordings(self):
        samples = array("h", [1800]) * (2 * 24 * RATE + 1)
        with patch("dictation_probe.decode_window", return_value="One.") as recognize:
            output = decode(object(), samples.tobytes(), model=PARAKEET_MODEL, language="en")
        parts = [call.args[1] for call in recognize.call_args_list]
        self.assertEqual(output, " ".join(["One."] * len(parts)))
        self.assertGreater(len(parts), 1)
        self.assertTrue(all(0 < len(part) <= 24 * RATE for part in parts))
        self.assertEqual(b"".join(part.tobytes() for part in parts), samples.tobytes())

    def test_precise_english_can_reuse_existing_formula_recheck_packs(self):
        pcm = bytes(RATE * 2)
        self.assertEqual(number_review_decoders("English pack", PARAKEET_MODEL, "en", pcm), (None, None))
        alternate = Mock(return_value="review decoder")
        with patch("dictation_probe.decode", return_value="One plus one equals two."):
            number, multiplier = number_review_decoders("English pack", PARAKEET_MODEL, "en", pcm,
                                                        speech_review_directory="standard", alternate_engine=alternate)
            letter = letter_review_decoder("mixed", PARAKEET_MODEL, pcm, alternate_engine=alternate)
            alternate.assert_not_called()
            self.assertIsNone(multiplier)
            self.assertEqual(number(), "One plus one equals two.")
            self.assertEqual(letter(), "One plus one equals two.")
        self.assertEqual([call.args for call in alternate.call_args_list],
                         [("standard", "sensevoice", "auto"), ("mixed", "x-asr", "auto")])

    def test_reviews_only_short_sensevoice_audio_when_requested(self):
        pcm = bytes(RATE * 2)
        for model, language, recording in (("x-asr", "zh", pcm), ("sensevoice", "unsupported", pcm),
                                           ("sensevoice", "zh", b""), ("sensevoice", "zh", pcm * 19),
                                           ("sensevoice", "en", pcm * 13)):
            self.assertIsNone(number_review_decoder("models", model, language, recording))
        self.assertIsNotNone(number_review_decoder("models", "sensevoice", "zh", pcm * 18))
        self.assertIsNotNone(number_review_decoder("models", "sensevoice", "auto", pcm * 18))
        self.assertIsNotNone(number_review_decoder("models", "sensevoice", "en", pcm * 12))
        with patch("dictation_probe.recognizer", return_value="alternate") as load, \
                patch("dictation_probe.decode", return_value="两百分之一") as recognize:
            rehear = number_review_decoder("models", "sensevoice", "zh", pcm)
            load.assert_not_called()
            self.assertEqual(rehear(), "两百分之一")
            load.assert_called_once_with("models", "sensevoice", "zh", use_itn=False)
            recognize.assert_called_once_with("alternate", pcm, RATE, model="sensevoice")

    def test_energy_review_uses_short_audio_and_an_independent_offline_model(self):
        pcm = bytes(RATE * 2)
        for directory, model, language, audio in (
                (None, "sensevoice", "en", pcm), ("precision", PARAKEET_MODEL, "en", pcm),
                ("precision", "sensevoice", "zh", pcm), ("precision", "sensevoice", "en", b""),
                ("precision", "sensevoice", "en", pcm * 9)):
            self.assertIsNone(energy_review_decoder(directory, model, language, audio))
        load = Mock(return_value="alternate")
        with patch("dictation_probe.decode", return_value="Energy measurement. One plus one equals two joules.") as recognize:
            rehear = energy_review_decoder("precision", "sensevoice", "auto", pcm * 8, alternate_engine=load)
            load.assert_not_called()
            self.assertEqual(rehear(), "Energy measurement. One plus one equals two joules.")
        load.assert_called_once_with("precision", PARAKEET_MODEL, "en")
        recognize.assert_called_once_with("alternate", pcm * 8, RATE, model=PARAKEET_MODEL, language="en")

    def test_mixed_review_uses_the_optional_local_sensevoice_pack(self):
        pcm = bytes(RATE * 2)
        alternate = Mock(return_value="alternate")
        with patch("dictation_probe.decode", return_value="eight"):
            missing = number_review_decoders("mixed", "x-asr", "en", pcm, multiplier_directory="number")
            self.assertEqual(missing, (None, None))
            mixed, _ = number_review_decoders("mixed", "x-asr", "en", pcm, speech_review_directory="standard",
                                              alternate_engine=alternate)
            english, multiplier = number_review_decoders("standard", "sensevoice", "en", pcm,
                                                         multiplier_directory="number", alternate_engine=alternate)
            self.assertIsNone(multiplier)
            alternate.assert_not_called()
            self.assertEqual(mixed(), "eight")
            self.assertEqual(english(), "eight")
            self.assertEqual([call.args for call in alternate.call_args_list],
                             [("standard", "sensevoice", "auto"), ("standard", "sensevoice", "auto")])

    def test_mandarin_review_uses_complete_short_windows_and_can_cancel(self):
        pcm = array("h", [1800]) * (31 * RATE)
        with patch("dictation_probe.decode_window", return_value="听写") as recognize:
            reviewed = decode(object(), pcm.tobytes(), model=MANDARIN_REVIEW_MODEL)
        parts = [call.args[1] for call in recognize.call_args_list]
        self.assertEqual(reviewed, "听写" * len(parts))
        self.assertTrue(all(0 < len(part) <= 15 * RATE for part in parts))
        self.assertEqual(b"".join(part.tobytes() for part in parts), pcm.tobytes())
        with patch("dictation_probe.decode_window", return_value="听写") as recognize:
            cancel = Mock(side_effect=[False, False, True])
            self.assertEqual(decode(object(), pcm.tobytes(), model=MANDARIN_REVIEW_MODEL, cancelled=cancel), "")
        recognize.assert_called_once()

    def test_mandarin_review_verifies_model_only_on_request_and_reuses_the_result(self):
        with TemporaryDirectory() as path:
            directory = Path(path)
            model_file = directory / "encoder_adaptor.int8.onnx"
            files = {model_file.name: sha256(b"fixture").hexdigest()}
            engine = Mock(return_value="offline")
            sherpa = SimpleNamespace(OfflineRecognizer=SimpleNamespace(from_funasr_nano=engine))
            with (patch.dict(sys.modules, {"sherpa_onnx": sherpa}),
                  patch("dictation_probe.MANDARIN_REVIEW_FILES", files),
                  patch("dictation_probe.decode", return_value="复听测试") as recognize):
                self.assertIsNone(mandarin_review_decoder(None, "sensevoice", "zh", b"data", cancelled=lambda: False))
                self.assertIsNone(mandarin_review_decoder(directory, "sensevoice", "en", b"data",
                                                          cancelled=lambda: False))
                rehear = mandarin_review_decoder(directory, "sensevoice", "zh", b"data", cancelled=lambda: False)
                engine.assert_not_called()
                model_file.write_bytes(b"wrong")
                with self.assertRaisesRegex(ValueError, "Unexpected Mandarin review model file"):
                    rehear()
                engine.assert_not_called()
                model_file.write_bytes(b"fixture")
                self.assertEqual(rehear(), "复听测试")
                self.assertEqual(rehear(), "复听测试")
                engine.assert_called_once()
                recognize.assert_called_once()

    def test_window_reuses_review_model_for_distinct_drafts(self):
        from dictation_window import DictationWindow

        window = DictationWindow.__new__(DictationWindow)
        window.mandarin_engine = None
        directory = Path("review-model")
        alternate = Path("other-model")
        cancelled = Mock(return_value=False)

        def decoder(pcm, selected=directory):
            return mandarin_review_decoder(
                selected, "sensevoice", "zh", pcm, cancelled=cancelled, load_engine=window.mandarin_recognizer,
            )

        with (patch("dictation_window.mandarin_review_recognizer", side_effect=[object(), OSError("missing")]) as load,
              patch("dictation_probe.decode", side_effect=["第一段", "第二段"]) as recognize):
            first = decoder(b"first")
            second = decoder(b"second")
            load.assert_not_called()
            self.assertEqual(first(), "第一段")
            self.assertEqual(second(), "第二段")
            self.assertEqual(first(), "第一段")
            load.assert_called_once_with(directory, cancelled=cancelled)
            self.assertEqual([call.args[1] for call in recognize.call_args_list], [b"first", b"second"])
            self.assertIs(recognize.call_args_list[0].args[0], recognize.call_args_list[1].args[0])
            with self.assertRaises(OSError):
                decoder(b"third", alternate)()
            self.assertEqual(window.mandarin_engine[0], directory)


class DictationFormatterSessionTest(unittest.TestCase):
    def test_multiplier_reread_uses_the_independent_model_first(self):
        original = "算式是16乘以等于16"
        expected = "算式是 16×1=16"
        for eligible, multiplier, first_suggestion in (
                (False, False, None), (True, False, None), (True, True, expected), (True, True, None)):
            with self.subTest(eligible=eligible, multiplier=multiplier, first_suggestion=first_suggestion):
                formatter = TranscriptFormatter()
                offline_review = Mock(return_value=original)
                multiplier_review = Mock(return_value="算式是十六乘一等于十六")
                answers = [(original, (), eligible, multiplier, False, {}),
                           (original, (first_suggestion,) if first_suggestion else (), False, False, False, {}),
                           (original, (expected,), False, False, False, {})]
                with patch.object(formatter, "prepare"), patch.object(formatter, "review", side_effect=answers):
                    _, suggestion = formatter.preview(original, offline_review, multiplier_review)
                self.assertEqual(multiplier_review.call_count, int(multiplier and eligible))
                self.assertEqual(offline_review.call_count, int(eligible and (not multiplier or first_suggestion is None)))
                self.assertEqual(suggestion, expected if multiplier else None)

    @unittest.skipUnless(which("java") and which("javac"), "Requires a JDK")
    def test_letter_review_is_lazy_and_stays_pending_confirmation(self):
        formatter = TranscriptFormatter()
        self.addCleanup(formatter.close)
        rehear = Mock(return_value="Uppercase a subscript lowercase i.")
        raw = "Uppercase A Subscript lowerer K I."
        self.assertEqual(formatter.preview(raw, rehear_letter=rehear), (raw, "Aᵢ"))
        rehear.assert_called_once_with()
        rehear.reset_mock()
        for raw in ("Capital A subscript two.", "Capital A subscript uppercase I.",
                    "Capital G subscript lowercase f.", "Put the uppercase letter Alpha in the label."):
            self.assertIsNone(formatter.preview(raw, rehear_letter=rehear)[1])
        rehear.assert_not_called()

    @unittest.skipUnless(which("java") and which("javac"), "Requires a JDK")
    def test_energy_review_keeps_the_transcript_until_confirmation(self):
        formatter = TranscriptFormatter()
        self.addCleanup(formatter.close)
        raw = "Energy calculation. Eight times seven equals fifty-six gels."
        rehear = Mock(return_value="Energy calculation 8 times 7 equals 56 joules.")
        self.assertEqual(formatter.preview_choices(raw, rehear_energy=rehear),
                         (raw, ("Energy calculation. 8×7=56 J",), {}))
        rehear.assert_called_once_with()
        rehear.reset_mock()
        count = "Gem count. Eight times seven equals fifty-six gels."
        self.assertEqual(formatter.preview_choices(count, rehear_energy=rehear), (count, (), {}))
        rehear.assert_not_called()
        rehear.return_value = "Energy calculation. Eight times seven equals fifty-seven joules."
        self.assertEqual(formatter.preview_choices(raw, rehear_energy=rehear), (raw, (), {}))

    @unittest.skipUnless(which("java") and which("javac"), "Requires a JDK")
    def test_rechecks_a_coefficient_with_numeric_model_when_mixed_model_disagrees(self):
        formatter = TranscriptFormatter()
        self.addCleanup(formatter.close)
        raw = "F lowercase b plus seven equals eleven."
        mixed = Mock(return_value="Four uppercase b plus seven equals eleven.")
        number = Mock(return_value="Four lowercase b plus seven equals eleven.")
        self.assertEqual(formatter.preview(raw, rehear=number, rehear_letter=mixed), (raw, "4b+7=11"))
        mixed.assert_called_once_with()
        number.assert_called_once_with()

    @unittest.skipUnless(which("java") and which("javac"), "Requires a JDK")
    def test_returns_each_grouping_as_a_separate_formula_choice(self):
        formatter = TranscriptFormatter()
        self.addCleanup(formatter.close)
        raw = "50分之7乘16分之9加27分之5的和。"
        original, formulas, terms = formatter.preview_choices(raw)
        self.assertEqual(original, raw)
        self.assertEqual(formulas, ("7/50×(9/16+5/27)", "(7/50×(9/16)+5/27)"))
        self.assertFalse(terms)
        self.assertEqual(formatter.preview(raw), (raw, formulas[0]))

    @unittest.skipUnless(which("java") and which("javac"), "Requires a JDK")
    def test_reviews_each_effective_term_separately_from_the_original(self):
        formatter = TranscriptFormatter()
        self.addCleanup(formatter.close)
        raw = "手机用google drive备份文件。安装说明放到gitthub。"
        formatted, formula, terms = formatter.preview_with_terms(raw)
        self.assertIsNone(formula)
        self.assertEqual(formatted, "手机用 Google Drive 备份文件。安装说明放到gitthub。")
        self.assertEqual(list(terms.values()), ["gitthub → GitHub"])
        self.assertEqual(formatter.apply_terms(raw, terms),
                         "手机用 Google Drive 备份文件。安装说明放到 GitHub。")

        raw = "安装说明放到gitthub。手机每天同步持平快照。"
        formatted, formula, terms = formatter.preview_with_terms(raw)
        self.assertEqual(formatted, raw)
        self.assertIsNone(formula)
        self.assertEqual(list(terms.values()), ["gitthub → GitHub", "持平 → 词频"])
        last_choice = list(terms)[-1]
        self.assertEqual(formatter.apply_terms(raw, {last_choice}), "安装说明放到gitthub。手机每天同步词频快照。")
        self.assertEqual(formatter.apply_terms(raw, terms), "安装说明放到 GitHub。手机每天同步词频快照。")
        self.assertEqual(formatter.preview(raw), (raw, None))

        for guard in ("同步磁平快照时已经开始采样。", "请保留原文，手机每天同步持平快照。",
                      "按安装说明配置罗技鼠标的GHub。"):
            with self.subTest(guard=guard):
                self.assertEqual(formatter.preview_with_terms(guard), (guard, None, {}))

    def test_compiles_once_and_removes_the_session_directory(self):
        formatter = TranscriptFormatter()
        output = SimpleNamespace(stdout=b"MjM0KzU=\n\nfalse\nfalse\nfalse\n")
        with (patch("dictation_probe.which", side_effect=lambda command: command),
              patch("dictation_probe.run", return_value=output) as command):
            try:
                formatter.prepare()
                classes = Path(formatter.classes.name)
                self.assertEqual(formatter.preview("234加5"), ("234+5", None))
                self.assertEqual(formatter.preview("另一次识别"), ("234+5", None))
                self.assertEqual([call.args[0][0] for call in command.call_args_list], ["javac", "java", "java"])
                self.assertTrue(classes.is_dir())
            finally:
                formatter.close()
        self.assertFalse(classes.exists())

    def test_can_retry_after_a_failed_preparation(self):
        formatter = TranscriptFormatter()
        with (patch("dictation_probe.which", side_effect=lambda command: command),
              patch("dictation_probe.run", side_effect=[CalledProcessError(1, "javac"), None]) as command):
            with self.assertRaises(CalledProcessError):
                formatter.prepare()
            failed_classes = command.call_args.args[0][4]
            self.assertFalse(failed_classes.exists())
            try:
                formatter.prepare()
                self.assertIsNotNone(formatter.command)
            finally:
                formatter.close()


if __name__ == "__main__":
    unittest.main()
