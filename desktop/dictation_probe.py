#!/usr/bin/env python3
# SPDX-License-Identifier: MIT
"""Decode a local recording using the same offline models as the Android keyboard."""

import argparse
from array import array
from base64 import b64decode
from functools import cache
from hashlib import file_digest
import json
from locale import getencoding
from math import sqrt
from pathlib import Path
import re
from shutil import which
from subprocess import CalledProcessError, TimeoutExpired, run
import sys
from tempfile import TemporaryDirectory
import wave


RATE = 16_000
NUMBER_REVIEW_SECONDS = {"zh": 18, "auto": 18, "en": 12}
MULTIPLIER_MODEL = "number-review"
# The pinned X-ASR encoder has a finite positional context. Keep the existing
# complete-utterance path through the verified safe duration.
X_ASR_DIRECT_SECONDS = 40
WINDOW_SECONDS = 24
MANDARIN_REVIEW_MODEL = "mandarin-review"
MANDARIN_REVIEW_SECONDS = 15
# csukuangfj/sherpa-onnx-nemo-parakeet-tdt-0.6b-v2-int8, revision 84b478d541cdbf0c296a7ab5f1e20a6f8f998114.
PARAKEET_MODEL = "parakeet-v2"
PARAKEET_FILES = {
    "encoder.int8.onnx": "92a10bd9c23936ea0566c29f963bc57c2a5df4261b6a8921c39abea66557ca8b",
    "decoder.int8.onnx": "4d097bae3bac5c96018d5293ba39f1b657296102b142affda40378f38b020f41",
    "joiner.int8.onnx": "77a29f3e5ac7d37074e0af465391b80f314015d5b97f0f90c6c7767f1d56f428",
    "tokens.txt": "ec182b70dd42113aff6c5372c75cac58c952443eb22322f57bbd7f53977d497d",
}
# csukuangfj/sherpa-onnx-funasr-nano-int8-2025-12-30, revision 6f16bd378457e13f36ccf3910df9017f96c346fb.
MANDARIN_REVIEW_FILES = {
    "encoder_adaptor.int8.onnx": "f36dea2e30fbc33b5db1d7a7265cc976c5e5586c77b042d5adb1ad27c72db422",
    "llm.int8.onnx": "dfbf9aa3be41bccc257587f151e15c63fbe1b549f2b517f5ccd5bdce3bf4322a",
    "embedding.int8.onnx": "95e61cd0c9c3b9543339a4cf973c95c116815e745ccc1e0285cbd81f76d18644",
    "Qwen3-0.6B/merges.txt": "8831e4f1a044471340f7c0a83d7bd71306a5b867e95fd870f74d0c5308a904d5",
    "Qwen3-0.6B/vocab.json": "ca10d7e9fb3ed18575dd1e277a2579c16d108e32f27439684afa0e10b1440910",
    "Qwen3-0.6B/tokenizer.json": "aeb13307a71acd8fe81861d94ad54ab689df773318809eed3cbe794b4492dae4",
}
MODELS = {
    "sensevoice": ("model.int8.onnx", "tokens.txt"),
    "x-asr": (
        "encoder-epoch-99-avg-1.int8.onnx",
        "decoder-epoch-99-avg-1.onnx",
        "joiner-epoch-99-avg-1.int8.onnx",
        "tokens.txt",
    ),
    PARAKEET_MODEL: tuple(PARAKEET_FILES),
}


def recognizer(directory, model, language, *, use_itn=True):
    from sherpa_onnx import OfflineRecognizer

    files = MODELS["sensevoice"] if model == MULTIPLIER_MODEL else MODELS[model]
    paths = [directory / name for name in files]
    for path in paths:
        if not path.is_file():
            raise FileNotFoundError(f"Missing model file: {path}")
    common = dict(tokens=str(paths[-1]), num_threads=4, sample_rate=RATE, provider="cpu")
    if model == MULTIPLIER_MODEL:
        return OfflineRecognizer.from_zipformer_ctc(model=str(paths[0]), **common)
    if model == "sensevoice":
        return OfflineRecognizer.from_sense_voice(
            model=str(paths[0]), language=language, use_itn=use_itn, **common,
        )
    encoder, decoder, joiner = map(str, paths[:3])
    if model == PARAKEET_MODEL:
        if language != "en":
            raise ValueError("Parakeet v2 requires English recognition.")
        for path in paths:
            with path.open("rb") as source:
                if file_digest(source, "sha256").hexdigest() != PARAKEET_FILES[path.name]:
                    raise ValueError(f"English speech pack checksum mismatch: {path.name}")
        return OfflineRecognizer.from_transducer(
            encoder=encoder, decoder=decoder, joiner=joiner, model_type="nemo_transducer",
            decoding_method="greedy_search", **common,
        )
    return OfflineRecognizer.from_transducer(
        encoder=encoder, decoder=decoder, joiner=joiner, decoding_method="modified_beam_search", **common,
    )


def decode_window(engine, samples, rate):
    if len(samples) < rate // 10 or max(samples) - min(samples) <= 2:
        return ""
    stream = engine.create_stream()
    stream.accept_waveform(rate, [sample / 32768.0 for sample in samples])
    engine.decode_stream(stream)
    text = re.sub(r"<\|[^|]*\|>", "", stream.result.text).strip()
    # A recognizer can add a full stop even when it found no words.
    return "" if text in (".", "。") else text


def pause_window_ends(samples, rate, *, window_seconds=WINDOW_SECONDS, search_seconds=9, target_seconds=15):
    """Prefer a sustained pause and keep each decoder window bounded."""
    start = 0
    step = rate // 50
    while len(samples) - start > window_seconds * rate:
        limit = min(start + window_seconds * rate, len(samples) - 5 * rate)
        search_start = start + search_seconds * rate
        levels = [
            sqrt(sum(sample * sample for sample in samples[at:at + step]) / step) / 32768
            for at in range(search_start, limit - step + 1, step)
        ]
        quiet = max(.004, min(.018, sorted(levels)[len(levels) // 5] * 1.8))
        pause_start, pauses = 0, []
        for index in range(len(levels) + 1):
            if index < len(levels) and levels[index] <= quiet:
                continue
            if index - pause_start >= 16:
                pauses.append(search_start + (pause_start + index) * step // 2)
            pause_start = index + 1

        if pauses:
            target = start + target_seconds * rate
            start = min(pauses, key=lambda end: abs(end - target))
        else:
            # A fallback seam keeps the recognizer usable for uninterrupted speech.
            choices = range(len(levels) - 3 * rate // step, len(levels))
            nearest = min(choices, key=lambda index: (levels[index], -index))
            start = search_start + nearest * step + step // 2
        yield start
    yield len(samples)


def decode(engine, pcm, rate=RATE, *, model="sensevoice", language="auto", cancelled=None):
    samples = array("h")
    samples.frombytes(pcm)
    if sys.byteorder != "little":
        samples.byteswap()
    windows = {}
    if model == MANDARIN_REVIEW_MODEL:
        direct_limit = MANDARIN_REVIEW_SECONDS * rate
        windows = dict(window_seconds=MANDARIN_REVIEW_SECONDS, search_seconds=5, target_seconds=10)
    elif model == "x-asr":
        direct_limit = X_ASR_DIRECT_SECONDS * rate
    elif model == PARAKEET_MODEL or (model == "sensevoice" and language == "zh"):
        direct_limit = WINDOW_SECONDS * rate
    else:
        direct_limit = len(samples)
    if cancelled is not None and cancelled():
        return ""
    if len(samples) <= direct_limit:
        return decode_window(engine, samples, rate)

    parts = []
    start = 0
    for end in pause_window_ends(samples, rate, **windows):
        if cancelled is not None and cancelled():
            return ""
        part = decode_window(engine, samples[start:end], rate)
        start = end
        if not part:
            continue
        if parts:
            tail, head = parts[-1][-1], part[0]
            if head.isascii() and head.isalnum() and tail.isascii() and (tail.isalnum() or tail in ".,!?:"):
                parts.append(" ")
        parts.append(part)
    return "".join(parts)


def recording(path):
    with wave.open(str(path), "rb") as source:
        if (source.getnchannels(), source.getsampwidth(), source.getframerate()) != (1, 2, RATE):
            raise ValueError("Use a mono 16 kHz, 16-bit PCM WAV file")
        samples = source.getnframes()
        pcm = source.readframes(samples)
        if len(pcm) != samples * 2:
            raise ValueError("Recording ended before its declared sample count")
    return pcm


def format_transcript(text):
    return preview_transcript(text)[0]


def number_review_decoder(directory, model, language, pcm, rate=RATE, *, alternate_engine=None):
    languages = {"sensevoice": ("zh", "auto", "en"), MULTIPLIER_MODEL: ("zh", "auto")}
    if (directory is None or language not in languages.get(model, ())
            or not 0 < len(pcm) <= 2 * rate * NUMBER_REVIEW_SECONDS[language]):
        return None

    review_language = "auto" if language == "en" else language

    def rehear():
        try:
            alternate = (alternate_engine(directory, model, review_language) if alternate_engine is not None
                         else recognizer(directory, model, review_language, use_itn=False))
            return decode(alternate, pcm, rate, model=model)
        except (OSError, RuntimeError, ValueError):
            return ""

    return rehear


def number_review_decoders(directory, model, language, pcm, rate=RATE, *, multiplier_directory=None,
                           speech_review_directory=None, alternate_engine=None):
    if model == "x-asr":
        directory, model, language = speech_review_directory, "sensevoice", "auto"
    elif model == PARAKEET_MODEL:
        directory, model, language = speech_review_directory, "sensevoice", "en"
    rehear = number_review_decoder(directory, model, language, pcm, rate, alternate_engine=alternate_engine)
    multiplier = number_review_decoder(multiplier_directory, MULTIPLIER_MODEL, language, pcm, rate) if rehear else None
    return rehear, multiplier


def letter_review_decoder(directory, primary_model, pcm, rate=RATE, *, alternate_engine=None):
    if primary_model not in ("sensevoice", PARAKEET_MODEL):
        return None
    return _formula_review_decoder(directory, "x-asr", "auto", pcm, rate, alternate_engine)


def energy_review_decoder(directory, primary_model, language, pcm, rate=RATE, *, alternate_engine=None):
    if primary_model == PARAKEET_MODEL or language == "zh":
        return None
    return _formula_review_decoder(directory, PARAKEET_MODEL, "en", pcm, rate, alternate_engine)


def _formula_review_decoder(directory, model, language, pcm, rate, alternate_engine):
    if directory is None or not 0 < len(pcm) <= 2 * rate * 8:
        return None

    def rehear():
        try:
            load = alternate_engine if alternate_engine is not None else recognizer
            engine = load(directory, model, language)
            return decode(engine, pcm, rate, model=model, language=language)
        except (OSError, RuntimeError, ValueError):
            return ""

    return rehear


def mandarin_review_recognizer(directory, *, cancelled):
    from sherpa_onnx import OfflineRecognizer

    for name, expected in MANDARIN_REVIEW_FILES.items():
        if cancelled():
            return None
        with (directory / name).open("rb") as source:
            if file_digest(source, "sha256").hexdigest() != expected:
                raise ValueError(f"Unexpected Mandarin review model file: {name}")
    if cancelled():
        return None
    return OfflineRecognizer.from_funasr_nano(
        encoder_adaptor=str(directory / "encoder_adaptor.int8.onnx"),
        llm=str(directory / "llm.int8.onnx"), embedding=str(directory / "embedding.int8.onnx"),
        tokenizer=str(directory / "Qwen3-0.6B"), num_threads=4, sample_rate=RATE, provider="cpu",
        language="", itn=True, max_new_tokens=512, temperature=1e-6, seed=42, hotwords="",
    )


def mandarin_review_decoder(directory, model, language, pcm, rate=RATE, *, cancelled,
                            load_engine=mandarin_review_recognizer):
    if directory is None or model != "sensevoice" or language != "zh" or not pcm:
        return None

    def rehear():
        engine = load_engine(directory, cancelled=cancelled)
        if engine is None:
            return ""
        return decode(engine, pcm, rate, model=MANDARIN_REVIEW_MODEL, cancelled=cancelled)

    return cache(rehear)


class TranscriptFormatter:
    """Compile the shared formatter once for one desktop session."""

    def __init__(self):
        self.classes = None
        self.command = None

    def prepare(self):
        if self.command is not None:
            return
        java, javac = which("java"), which("javac")
        if not java or not javac:
            raise FileNotFoundError("Install JDK 21 and add java and javac to PATH to use formatting")
        desktop = Path(__file__).resolve().parent
        root = desktop.parent
        editor = root / "unified/src/unified"
        folder = TemporaryDirectory(prefix="suishen-dictation-")
        classes = Path(folder.name)
        try:
            hints = classes / "VoicePhraseHints.java"
            source = (root / "voice" / hints.name).read_text(encoding="utf-8")
            hints.write_text(source.replace("package local.rime.voice;", "package com.osfans.trime.unified;"),
                             encoding="utf-8")
            sources = (hints, editor / "DictationEditor.java", editor / "SpokenFormula.java", editor / "MandarinReview.java",
                       desktop / "DictationPreview.java")
            run([javac, "-encoding", "UTF-8", "-d", classes, *sources], check=True, capture_output=True, timeout=30)
        except BaseException:
            folder.cleanup()
            raise
        self.classes = folder
        self.command = [java, "-cp", classes, "com.osfans.trime.unified.DictationPreview"]

    def _run_preview(self, mode, transcripts, *arguments):
        return run(
            [*self.command, mode, *arguments], input=transcripts.encode("utf-8"),
            check=True, capture_output=True, timeout=10,
        ).stdout

    def review(self, mode, transcripts):
        formatted, encoded_formulas, eligible, multiplier, letter, *choices = self._run_preview(mode, transcripts).splitlines()
        terms = {}
        for choice in choices:
            index, label = choice.split(b"\t", 1)
            terms[int(index)] = b64decode(label, validate=True).decode("utf-8")
        formulas = tuple(b64decode(item, validate=True).decode("utf-8")
                         for item in encoded_formulas.split(b",") if item)
        return (
            b64decode(formatted, validate=True).decode("utf-8"),
            formulas,
            eligible == b"true",
            multiplier == b"true",
            letter == b"true",
            terms,
        )

    def preview_choices(self, text, rehear=None, rehear_multiplier=None, rehear_letter=None, rehear_energy=None):
        self.prepare()
        formatted, formulas, eligible, multiplier, letter, terms = self.review("--review", text)
        if letter and rehear_letter is not None:
            spoken = rehear_letter()
            if spoken:
                formatted, formulas, _, _, _, _ = self.review("--review-letter", text + "\0" + spoken)
        if (not formulas and rehear_energy is not None
                and self._run_preview("--can-review-energy", text).strip() == b"true"):
            spoken = rehear_energy()
            if spoken:
                formatted, formulas, _, _, _, _ = self.review("--review-energy", text + "\0" + spoken)
        if not formulas and eligible:
            for listen in (rehear_multiplier if multiplier else None, rehear):
                if formulas:
                    break
                spoken = listen() if listen is not None else ""
                if spoken:
                    formatted, formulas, _, _, _, _ = self.review("--review-number", text + "\0" + spoken)
        return formatted, formulas, {} if formulas else terms

    def preview_with_terms(self, text, rehear=None, rehear_multiplier=None, rehear_letter=None, rehear_energy=None):
        formatted, formulas, terms = self.preview_choices(text, rehear, rehear_multiplier, rehear_letter, rehear_energy)
        return formatted, formulas[0] if formulas else None, terms

    def preview(self, text, rehear=None, rehear_multiplier=None, rehear_letter=None, rehear_energy=None):
        formatted, suggested, _ = self.preview_with_terms(text, rehear, rehear_multiplier, rehear_letter, rehear_energy)
        return formatted, suggested

    def apply_terms(self, text, accepted):
        self.prepare()
        return self._run_preview("--apply-terms", text, *map(str, sorted(accepted))).decode("utf-8")

    def can_review_mandarin(self, text):
        self.prepare()
        return self._run_preview("--can-review-mandarin", text).strip() == b"true"

    def review_mandarin(self, text, spoken):
        self.prepare()
        formatted, _, _, _, _, terms = self.review("--review-mandarin", text + "\0" + spoken)
        return formatted, terms

    def apply_mandarin(self, text, spoken, accepted):
        self.prepare()
        return self._run_preview("--apply-mandarin", text + "\0" + spoken, *map(str, sorted(accepted))).decode("utf-8")

    def close(self):
        if self.classes is not None:
            self.classes.cleanup()
            self.classes = None
            self.command = None


def preview_transcript(text, rehear=None, rehear_multiplier=None, rehear_letter=None, rehear_energy=None):
    formatter = TranscriptFormatter()
    try:
        return formatter.preview(text, rehear, rehear_multiplier, rehear_letter, rehear_energy)
    finally:
        formatter.close()

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("wav", type=Path)
    parser.add_argument("--model-dir", type=Path, required=True, help="Directory holding the extracted Android model files")
    parser.add_argument("--number-review-dir", type=Path, help="Optional extracted Mandarin number review model")
    parser.add_argument("--review-speech-model-dir", type=Path, help="Optional SenseVoice folder to review other models")
    parser.add_argument("--letter-review-model-dir", type=Path, help="Optional X-ASR model folder for letter subscripts")
    parser.add_argument("--energy-review-model-dir", type=Path, help="Optional precision English model for energy units")
    parser.add_argument("--model", choices=MODELS, default="sensevoice")
    parser.add_argument("--language", choices=("auto", "zh", "en"), help="Recognition language")
    parser.add_argument("--format", action="store_true", help="Preview the original and formatted transcript with JDK 21")
    args = parser.parse_args()
    language = args.language or ("en" if args.model == PARAKEET_MODEL else "auto")
    try:
        pcm = recording(args.wav)
        engine = recognizer(args.model_dir, args.model, language)
        raw = decode(engine, pcm, model=args.model, language=language)
        if args.format:
            reviews = number_review_decoders(args.model_dir, args.model, language, pcm,
                                             multiplier_directory=args.number_review_dir,
                                             speech_review_directory=args.review_speech_model_dir)
            letter = letter_review_decoder(args.letter_review_model_dir, args.model, pcm)
            energy = energy_review_decoder(args.energy_review_model_dir, args.model, language, pcm)
            formatted, suggested = preview_transcript(raw, *reviews, letter, energy)
            output = {"raw": raw, "formatted": formatted}
            if suggested is not None:
                output["formula_suggestion"] = suggested
            print(json.dumps(output, ensure_ascii=False))
        else:
            print(raw)
    except CalledProcessError as error:
        detail = error.stderr.decode(getencoding(), errors="replace").strip()
        parser.exit(1, f"Could not preview the transcript. {detail}\n")
    except TimeoutExpired:
        parser.exit(1, "The local formatter did not respond in time.\n")
    except (ImportError, OSError, RuntimeError, ValueError, wave.Error) as error:
        parser.exit(1, f"{error}\n")


if __name__ == "__main__":
    main()
