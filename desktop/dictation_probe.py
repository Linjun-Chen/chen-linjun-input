#!/usr/bin/env python3
# SPDX-License-Identifier: MIT
"""Decode a local recording using the same offline models as the Android keyboard."""

import argparse
from array import array
import json
from locale import getencoding
from pathlib import Path
import re
from shutil import which
from subprocess import CalledProcessError, TimeoutExpired, run
import sys
from tempfile import TemporaryDirectory
import wave


RATE = 16_000
MODELS = {
    "sensevoice": ("model.int8.onnx", "tokens.txt"),
    "x-asr": (
        "encoder-epoch-99-avg-1.int8.onnx",
        "decoder-epoch-99-avg-1.onnx",
        "joiner-epoch-99-avg-1.int8.onnx",
        "tokens.txt",
    ),
}


def recognizer(directory, model, language):
    from sherpa_onnx import OfflineRecognizer

    paths = [directory / name for name in MODELS[model]]
    for path in paths:
        if not path.is_file():
            raise FileNotFoundError(f"Missing model file: {path}")
    common = dict(tokens=str(paths[-1]), num_threads=4, sample_rate=RATE, provider="cpu")
    if model == "sensevoice":
        return OfflineRecognizer.from_sense_voice(
            model=str(paths[0]), language=language, use_itn=True, **common,
        )
    encoder, decoder, joiner = map(str, paths[:3])
    return OfflineRecognizer.from_transducer(
        encoder=encoder, decoder=decoder, joiner=joiner, decoding_method="modified_beam_search", **common,
    )


def decode(engine, pcm, rate=RATE):
    samples = array("h")
    samples.frombytes(pcm)
    if sys.byteorder != "little":
        samples.byteswap()
    if len(samples) < rate // 10 or not any(abs(sample) > 1 for sample in samples):
        return ""
    stream = engine.create_stream()
    stream.accept_waveform(rate, [sample / 32768.0 for sample in samples])
    engine.decode_stream(stream)
    return re.sub(r"<\|[^|]*\|>", "", stream.result.text).strip()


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


def preview_transcript(text):
    from base64 import b64decode
    java, javac = which("java"), which("javac")
    if not java or not javac:
        raise FileNotFoundError("Install JDK 21 and add java and javac to PATH to use --format")
    desktop = Path(__file__).resolve().parent
    root = desktop.parent
    editor = root / "unified/src/unified"
    with TemporaryDirectory(prefix="suishen-dictation-") as folder:
        classes = Path(folder)
        hints = classes / "VoicePhraseHints.java"
        source = (root / "voice" / hints.name).read_text(encoding="utf-8")
        hints.write_text(source.replace("package local.rime.voice;", "package com.osfans.trime.unified;"),
                         encoding="utf-8")
        sources = (hints, editor / "DictationEditor.java", editor / "SpokenFormula.java",
                   desktop / "DictationPreview.java")
        run([javac, "-encoding", "UTF-8", "-d", classes, *sources], check=True, capture_output=True, timeout=30)
        result = run(
            [java, "-cp", classes, "com.osfans.trime.unified.DictationPreview", "--review"],
            input=text.encode("utf-8"), check=True, capture_output=True, timeout=10,
        )
    output = [b64decode(line, validate=True).decode("utf-8") for line in result.stdout.splitlines()]
    return output[0], output[1] if len(output) == 2 else None


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("wav", type=Path)
    parser.add_argument("--model-dir", type=Path, required=True, help="Directory holding the extracted Android model files")
    parser.add_argument("--model", choices=MODELS, default="sensevoice")
    parser.add_argument("--language", choices=("auto", "zh", "en"), default="auto", help="SenseVoice language")
    parser.add_argument("--format", action="store_true", help="Preview the original and formatted transcript with JDK 21")
    args = parser.parse_args()
    try:
        pcm = recording(args.wav)
        engine = recognizer(args.model_dir, args.model, args.language)
        raw = decode(engine, pcm)
        if args.format:
            formatted, suggested = preview_transcript(raw)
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
