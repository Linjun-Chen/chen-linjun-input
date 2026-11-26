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

from prepare import ICE_REVISION, TRANSLATION_MODELS, UPSTREAM, verify


TRIME = "https://github.com/osfans/trime"
SHERPA = "https://github.com/k2-fsa/sherpa-onnx/releases/download/v1.12.26"
FOXLET = "https://github.com/yinvoke/foxlet-translate/releases/download/v0.5.0"
SENSEVOICE = (
    "https://huggingface.co/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/"
    "resolve/2365baeacb507f821a0c8120fcee3d484dba7a07"
)
INPUTS = {
    "source": ("trime-source.zip", f"{TRIME}/archive/refs/tags/v3.3.13.zip"),
    "apk": ("trime-arm64.apk", f"{TRIME}/releases/download/v3.3.13/"
                             "com.osfans.trime-v3.3.13-0-gb5cad1a4-arm64-v8a-release.apk"),
    "rime-ice": ("rime-ice.zip", f"https://api.github.com/repos/iDvel/rime-ice/zipball/{ICE_REVISION}"),
    "aar": ("sherpa-static.aar", f"{SHERPA}/sherpa-onnx-static-link-onnxruntime-1.12.26.aar"),
    "model.int8.onnx": ("sensevoice/model.int8.onnx", f"{SENSEVOICE}/model.int8.onnx"),
    "tokens.txt": ("sensevoice/tokens.txt", f"{SENSEVOICE}/tokens.txt"),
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
    args = parser.parse_args()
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
    subprocess.run([sys.executable, str(Path(__file__).with_name("prepare.py")),
                    "--trime-source", str(cache / INPUTS["source"][0]),
                    "--trime-apk", str(cache / INPUTS["apk"][0]),
                    "--rime-ice", str(cache / INPUTS["rime-ice"][0]),
                    "--voice-aar", str(cache / INPUTS["aar"][0]),
                    "--model-dir", str(cache / "sensevoice"),
                    "--foxlet-dir", str(cache / "foxlet"),
                    "--build-dir", str(args.build_dir.resolve()), *enhancements], check=True)


if __name__ == "__main__":
    main()
