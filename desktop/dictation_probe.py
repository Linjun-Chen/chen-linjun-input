#!/usr/bin/env python3
# SPDX-License-Identifier: MIT
"""Decode a local recording using the same offline models as the Android keyboard."""

import argparse
from array import array
from pathlib import Path
import re
import sys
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


def decode(engine, pcm):
    samples = array("h")
    samples.frombytes(pcm)
    if sys.byteorder != "little":
        samples.byteswap()
    if not any(abs(sample) > 1 for sample in samples):
        return ""
    stream = engine.create_stream()
    stream.accept_waveform(RATE, [sample / 32768.0 for sample in samples])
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


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("wav", type=Path)
    parser.add_argument("--model-dir", type=Path, required=True, help="Directory holding the extracted Android model files")
    parser.add_argument("--model", choices=MODELS, default="sensevoice")
    parser.add_argument("--language", choices=("auto", "zh", "en"), default="auto", help="SenseVoice language")
    args = parser.parse_args()
    try:
        pcm = recording(args.wav)
        engine = recognizer(args.model_dir, args.model, args.language)
        print(decode(engine, pcm))
    except (ImportError, OSError, ValueError, wave.Error) as error:
        parser.exit(1, f"{error}\n")


if __name__ == "__main__":
    main()
