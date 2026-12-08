#!/usr/bin/env python3
"""Download and verify the public Android build inputs."""

import argparse
from contextlib import suppress
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
from urllib.request import Request, urlopen

from build_next_word_pack import TOKENIZER, UPSTREAM as ENGLISH_MODEL_UPSTREAM, build_index
from prepare import (
    ENGLISH_MODEL_FILES, HERE, ICE_REVISION, MIXED_SPEECH_FILES, PRECISION_ENGLISH_FILES,
    TRANSLATION_MODELS, UPSTREAM, verify,
)


TRIME = "https://github.com/osfans/trime"
SHERPA = "https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.3"
FOXLET = "https://github.com/yinvoke/foxlet-translate/releases/download/v0.5.0"
SENSEVOICE = (
    "https://huggingface.co/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/"
    "resolve/2365baeacb507f821a0c8120fcee3d484dba7a07"
)
X_ASR = (
    "https://huggingface.co/csukuangfj/sherpa-onnx-x-asr-zipformer-transducer-zh-en-punct-int8-2026-06-03/"
    "resolve/ce812cc05d858539a68dd42e86f4fd7a9ce1acf0"
)
PARAKEET = (
    "https://huggingface.co/csukuangfj/sherpa-onnx-nemo-parakeet-tdt-0.6b-v2-int8/"
    "resolve/84b478d541cdbf0c296a7ab5f1e20a6f8f998114"
)
INPUTS = {
    "source": ("trime-source.zip", f"{TRIME}/archive/refs/tags/v3.3.13.zip"),
    "apk": ("trime-arm64.apk", f"{TRIME}/releases/download/v3.3.13/"
                             "com.osfans.trime-v3.3.13-0-gb5cad1a4-arm64-v8a-release.apk"),
    "rime-ice": ("rime-ice.zip", f"https://api.github.com/repos/iDvel/rime-ice/zipball/{ICE_REVISION}"),
    "aar": ("sherpa-static-2.0.3.aar", f"{SHERPA}/sherpa-onnx-static-link-onnxruntime-2.0.3.aar"),
    "english-runtime": ("onnxruntime-android-1.23.2.aar", "https://repo.maven.apache.org/maven2/com/microsoft/"
                         "onnxruntime/onnxruntime-android/1.23.2/onnxruntime-android-1.23.2.aar"),
    "model.int8.onnx": ("sensevoice/model.int8.onnx", f"{SENSEVOICE}/model.int8.onnx"),
    "tokens.txt": ("sensevoice/tokens.txt", f"{SENSEVOICE}/tokens.txt"),
    "silero_vad.onnx": ("vad/silero_vad.onnx", "https://github.com/k2-fsa/sherpa-onnx/"
                                            "releases/download/asr-models/silero_vad.onnx"),
    "foxlet": ("foxlet/foxlet-v0.5.0.aar", f"{FOXLET}/foxlet-v0.5.0.aar"),
    "foxlet-license": ("foxlet/LICENSE", "https://raw.githubusercontent.com/yinvoke/foxlet-translate/v0.5.0/LICENSE"),
    "mozilla-license": ("foxlet/MPL-2.0.txt", "https://raw.githubusercontent.com/mozilla/firefox-translations-models/main/LICENSE"),
}


def download(path, url, expected):
    if path.is_file():
        verify(path, expected)
        print(f"Verified {path.name}", flush=True)
        return
    path.parent.mkdir(parents=True, exist_ok=True)
    print(f"Downloading {path.name}", flush=True)
    request = Request(url, headers={"User-Agent": "SuishenInput-Build"})
    temporary = None
    try:
        with tempfile.NamedTemporaryFile(dir=path.parent, suffix=".download", delete=False) as output:
            temporary = Path(output.name)
            with urlopen(request, timeout=45) as response:
                shutil.copyfileobj(response, output, 1024 * 1024)
        verify(temporary, expected)
        temporary.replace(path)
    finally:
        if temporary is not None:
            with suppress(FileNotFoundError):
                temporary.unlink()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--cache", type=Path, default=Path("unified-inputs"))
    parser.add_argument("--build-dir", type=Path, default=Path("build"))
    parser.add_argument("--enhancement-dir", type=Path, help="write optional offline enhancement ZIPs")
    parser.add_argument("--mixed-speech", action="store_true", help="also download and package X-ASR")
    parser.add_argument("--precision-english", action="store_true", help="also download and package Parakeet v2 INT8")
    parser.add_argument("--english-next", action="store_true", help="also download and package English context suggestions")
    parser.add_argument("--grammar-model", type=Path, help="also package a verified Wanxiang .gram file")
    args = parser.parse_args()
    if args.mixed_speech and not args.enhancement_dir:
        parser.error("--mixed-speech requires --enhancement-dir")
    if args.precision_english and not args.enhancement_dir:
        parser.error("--precision-english requires --enhancement-dir")
    if args.english_next and not args.enhancement_dir:
        parser.error("--english-next requires --enhancement-dir")
    if args.grammar_model and not args.enhancement_dir:
        parser.error("--grammar-model requires --enhancement-dir")
    cache = args.cache.resolve()
    for key, (relative, url) in INPUTS.items():
        try:
            download(cache / relative, url, UPSTREAM[key])
        except (OSError, ValueError) as error:
            parser.exit(1, f"{relative}: {error}\n")
    for pair in TRANSLATION_MODELS:
        folder = cache / "foxlet" / f"{pair['from']}-{pair['to']}"
        for model in pair["files"]:
            try:
                download(folder / model["name"], model["url"], model["sha256"])
            except (OSError, ValueError) as error:
                parser.exit(1, f"{model['name']}: {error}\n")
    enhancements = ["--enhancement-dir", str(args.enhancement_dir.resolve())] if args.enhancement_dir else []
    if args.grammar_model:
        enhancements += ["--grammar-model", str(args.grammar_model.resolve())]
    if args.mixed_speech:
        mixed = cache / "x-asr"
        for name, entry in MIXED_SPEECH_FILES.items():
            try:
                download(mixed / name, f"{X_ASR}/{name}", entry["sha256"])
            except (OSError, ValueError) as error:
                parser.exit(1, f"{name}: {error}\n")
        enhancements += ["--mixed-model-dir", str(mixed)]
    if args.precision_english:
        folder = cache / "parakeet-v2"
        for name, entry in PRECISION_ENGLISH_FILES.items():
            try:
                download(folder / name, f"{PARAKEET}/{name}", entry["sha256"])
            except (OSError, ValueError) as error:
                parser.exit(1, f"{name}: {error}\n")
        enhancements += ["--precision-english-dir", str(folder)]
    if args.english_next:
        folder = cache / "english-next"
        tokenizer = folder / "tokenizer.json"
        index = folder / "english-tokens.bin"
        try:
            download(tokenizer, f"{ENGLISH_MODEL_UPSTREAM}/tokenizer.json", TOKENIZER["sha256"])
            download(folder / "model.int8.onnx", f"{ENGLISH_MODEL_UPSTREAM}/onnx/decoder_model_quantized.onnx",
                     ENGLISH_MODEL_FILES["model.int8.onnx"]["sha256"])
            index.write_bytes(build_index(tokenizer, HERE / "keyboard/english_continuation.tsv"))
            verify(index, ENGLISH_MODEL_FILES[index.name]["sha256"])
        except (OSError, ValueError) as error:
            parser.exit(1, f"english-next: {error}\n")
        enhancements += ["--english-model-dir", str(folder)]
    subprocess.run([sys.executable, str(Path(__file__).with_name("prepare.py")),
                    "--trime-source", str(cache / INPUTS["source"][0]),
                    "--trime-apk", str(cache / INPUTS["apk"][0]),
                    "--rime-ice", str(cache / INPUTS["rime-ice"][0]),
                    "--voice-aar", str(cache / INPUTS["aar"][0]),
                    "--english-runtime", str(cache / INPUTS["english-runtime"][0]),
                    "--vad-model", str(cache / INPUTS["silero_vad.onnx"][0]),
                    "--model-dir", str(cache / "sensevoice"),
                    "--foxlet-dir", str(cache / "foxlet"),
                    "--build-dir", str(args.build_dir.resolve()), *enhancements], check=True)


if __name__ == "__main__":
    main()
