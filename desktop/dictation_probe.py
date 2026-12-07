#!/usr/bin/env python3
# SPDX-License-Identifier: MIT
"""Decode a local recording using the same offline models as the Android keyboard."""

import argparse
from array import array
from base64 import b64decode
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
MODELS = {
    "sensevoice": ("model.int8.onnx", "tokens.txt"),
    "x-asr": (
        "encoder-epoch-99-avg-1.int8.onnx",
        "decoder-epoch-99-avg-1.onnx",
        "joiner-epoch-99-avg-1.int8.onnx",
        "tokens.txt",
    ),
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
    return OfflineRecognizer.from_transducer(
        encoder=encoder, decoder=decoder, joiner=joiner, decoding_method="modified_beam_search", **common,
    )


def decode_window(engine, samples, rate):
    if len(samples) < rate // 10 or not any(abs(sample) > 1 for sample in samples):
        return ""
    stream = engine.create_stream()
    stream.accept_waveform(rate, [sample / 32768.0 for sample in samples])
    engine.decode_stream(stream)
    text = re.sub(r"<\|[^|]*\|>", "", stream.result.text).strip()
    # A recognizer can add a full stop even when it found no words.
    return "" if text in (".", "。") else text


def pause_window_ends(samples, rate):
    """Prefer a sustained pause and keep each decoder window bounded."""
    start = 0
    step = rate // 50
    while len(samples) - start > WINDOW_SECONDS * rate:
        limit = min(start + WINDOW_SECONDS * rate, len(samples) - 5 * rate)
        search_start = start + 9 * rate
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
            target = start + 15 * rate
            start = min(pauses, key=lambda end: abs(end - target))
        else:
            # A fallback seam keeps the recognizer usable for uninterrupted speech.
            choices = range(len(levels) - 3 * rate // step, len(levels))
            nearest = min(choices, key=lambda index: (levels[index], -index))
            start = search_start + nearest * step + step // 2
        yield start
    yield len(samples)


def decode(engine, pcm, rate=RATE, *, model="sensevoice", language="auto"):
    samples = array("h")
    samples.frombytes(pcm)
    if sys.byteorder != "little":
        samples.byteswap()
    if model == "x-asr":
        direct_limit = X_ASR_DIRECT_SECONDS * rate
    elif model == "sensevoice" and language == "zh":
        direct_limit = WINDOW_SECONDS * rate
    else:
        direct_limit = len(samples)
    if len(samples) <= direct_limit:
        return decode_window(engine, samples, rate)

    parts = []
    start = 0
    for end in pause_window_ends(samples, rate):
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
    rehear = number_review_decoder(directory, model, language, pcm, rate, alternate_engine=alternate_engine)
    multiplier = number_review_decoder(multiplier_directory, MULTIPLIER_MODEL, language, pcm, rate) if rehear else None
    return rehear, multiplier


def letter_review_decoder(directory, primary_model, pcm, rate=RATE, *, alternate_engine=None):
    if directory is None or primary_model != "sensevoice" or not 0 < len(pcm) <= 2 * rate * 8:
        return None

    def rehear():
        try:
            engine = (alternate_engine(directory, "x-asr", "auto") if alternate_engine is not None
                      else recognizer(directory, "x-asr", "auto"))
            return decode(engine, pcm, rate, model="x-asr")
        except (OSError, RuntimeError, ValueError):
            return ""

    return rehear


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
            sources = (hints, editor / "DictationEditor.java", editor / "SpokenFormula.java",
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
        formatted, suggested, eligible, multiplier, letter, *choices = self._run_preview(mode, transcripts).splitlines()
        terms = {}
        for choice in choices:
            index, label = choice.split(b"\t", 1)
            terms[int(index)] = b64decode(label, validate=True).decode("utf-8")
        return (
            b64decode(formatted, validate=True).decode("utf-8"),
            b64decode(suggested, validate=True).decode("utf-8") or None,
            eligible == b"true",
            multiplier == b"true",
            letter == b"true",
            terms,
        )

    def preview_with_terms(self, text, rehear=None, rehear_multiplier=None, rehear_letter=None):
        self.prepare()
        formatted, suggested, eligible, multiplier, letter, terms = self.review("--review", text)
        if suggested is None and letter and rehear_letter is not None:
            spoken = rehear_letter()
            if spoken:
                formatted, suggested, _, _, _, _ = self.review("--review-letter", text + "\0" + spoken)
        elif eligible:
            for listen in (rehear_multiplier if multiplier else None, rehear):
                if suggested is not None:
                    break
                spoken = listen() if listen is not None else ""
                if spoken:
                    formatted, suggested, _, _, _, _ = self.review("--review-number", text + "\0" + spoken)
        return formatted, suggested, terms if suggested is None else {}

    def preview(self, text, rehear=None, rehear_multiplier=None, rehear_letter=None):
        formatted, suggested, _ = self.preview_with_terms(text, rehear, rehear_multiplier, rehear_letter)
        return formatted, suggested

    def apply_terms(self, text, accepted):
        self.prepare()
        return self._run_preview("--apply-terms", text, *map(str, sorted(accepted))).decode("utf-8")

    def close(self):
        if self.classes is not None:
            self.classes.cleanup()
            self.classes = None
            self.command = None


def preview_transcript(text, rehear=None, rehear_multiplier=None, rehear_letter=None):
    formatter = TranscriptFormatter()
    try:
        return formatter.preview(text, rehear, rehear_multiplier, rehear_letter)
    finally:
        formatter.close()

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("wav", type=Path)
    parser.add_argument("--model-dir", type=Path, required=True, help="Directory holding the extracted Android model files")
    parser.add_argument("--number-review-dir", type=Path, help="Optional extracted Mandarin number review model")
    parser.add_argument("--review-speech-model-dir", type=Path, help="Optional SenseVoice model folder for X-ASR review")
    parser.add_argument("--letter-review-model-dir", type=Path, help="Optional X-ASR model folder for letter subscripts")
    parser.add_argument("--model", choices=MODELS, default="sensevoice")
    parser.add_argument("--language", choices=("auto", "zh", "en"), default="auto", help="SenseVoice language")
    parser.add_argument("--format", action="store_true", help="Preview the original and formatted transcript with JDK 21")
    args = parser.parse_args()
    try:
        pcm = recording(args.wav)
        engine = recognizer(args.model_dir, args.model, args.language)
        raw = decode(engine, pcm, model=args.model, language=args.language)
        if args.format:
            reviews = number_review_decoders(args.model_dir, args.model, args.language, pcm,
                                             multiplier_directory=args.number_review_dir,
                                             speech_review_directory=args.review_speech_model_dir)
            letter = letter_review_decoder(args.letter_review_model_dir, args.model, pcm)
            formatted, suggested = preview_transcript(raw, *reviews, letter)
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
    except (ImportError, OSError, ValueError, wave.Error) as error:
        parser.exit(1, f"{error}\n")


if __name__ == "__main__":
    main()
