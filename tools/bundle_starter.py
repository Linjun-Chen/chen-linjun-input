#!/usr/bin/env python3
# SPDX-License-Identifier: MIT
"""Attach the three verified core packs to an unsigned Android release before signing.

Builder tool only. Does not use a signing key or access the network.
Run with Python 3.9+ and the official Android SDK zipalign executable.
"""
import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile


KINDS = ("speech", "mixed-speech", "grammar")
ASSETS = "assets/offline-setup-v1/"
CATALOG = "assets/enhancements-v1.json"
RELEASE = "packs-2026-12-v1"


def check(value, reason):
    if not value:
        raise ValueError(reason)


def digest(stream):
    h = hashlib.sha256()
    for block in iter(lambda: stream.read(1024 * 1024), b""):
        h.update(block)
    return h.hexdigest()


def members(archive):
    result = {}
    for item in archive.infolist():
        check(item.filename not in result, "Duplicate ZIP member")
        with archive.open(item) as stream:
            result[item.filename] = digest(stream)
    return result


def validate_pack(path, kind, catalog, model):
    name = "suishen-" + kind + "-v1.zip"
    check(kind in KINDS and catalog["file"] == name and path.name == name, "Wrong pack")
    check(path.is_file() and not path.is_symlink() and path.stat().st_size == catalog["size"], "Pack size mismatch")
    with path.open("rb") as f:
        check(digest(f) == catalog["sha256"], "Pack hash mismatch")
    expected = {kind + "/" + key: entry["sha256"] for key, entry in model.items()}
    with zipfile.ZipFile(path) as z:
        notices = {k for k in z.namelist() if re.fullmatch("notices/[a-zA-Z0-9_.-]+", k)}
        check(1 <= len(notices) <= 8, "Missing license information")
        check(set(z.namelist()) == set(expected) | notices, "Unexpected pack members")
        check(all(0 < z.getinfo(k).file_size <= 131072 for k in notices), "Bad notice length")
        check(all(z.getinfo(kind + "/" + k).file_size == v["size"] for k, v in model.items()), "Model size mismatch")
        actual = members(z)
        check(all(actual[k] == d for k, d in expected.items()), "Pack does not match this APK")


def bundle(apk, packs, output, align, catalog):
    check(output.suffix == ".apk" and not output.exists() and not output.is_symlink(), "Pick a new output APK")
    check(apk.name.endswith("-unsigned.apk") and not apk.is_symlink(), "Use an unsigned release APK")
    check(catalog["schema"] == 1 and catalog["tag"] == RELEASE, "Unknown release")
    with zipfile.ZipFile(apk) as z:
        check(not any(k.startswith(ASSETS) or re.fullmatch(r"META-INF/[^/]+\.(RSA|DSA|EC|SF)", k, re.I)
                      for k in z.namelist()), "Expected an unsigned base APK with no starter content")
        with apk.open("rb") as f:
            f.seek(z.start_dir - 16)
            check(f.read(16) != b"APK Sig Block 42", "Do not modify a signed APK")
        check(z.getinfo(CATALOG).file_size < 1024 * 1024, "Unexpected model index")
        model = json.loads(z.read(CATALOG))
        before = members(z)
    files = []
    for kind in KINDS:
        spec = catalog["assets"][kind]
        path = packs / ("suishen-" + kind + "-v1.zip")
        validate_pack(path, kind, spec, model[kind])
        files.append(path)
        before[ASSETS + path.name] = spec["sha256"]
    output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=output.parent) as tmp:
        copy = Path(tmp) / "base.apk"
        final = Path(tmp) / "aligned.apk"
        shutil.copyfile(apk, copy)
        with zipfile.ZipFile(copy, mode="a", allowZip64=False) as z:
            for p in files:
                entry = zipfile.ZipInfo(ASSETS + p.name, (2026, 12, 29, 0, 0, 0))
                entry.compress_type = zipfile.ZIP_STORED
                entry.external_attr = 0o100644 << 16
                with p.open("rb") as reader, z.open(entry, "w") as writer:
                    shutil.copyfileobj(reader, writer, 1024 * 1024)
        subprocess.run([str(align), "-P", "16", "4", str(copy), str(final)], check=True)
        subprocess.run([str(align), "-c", "-P", "16", "4", str(final)], check=True)
        check(final.stat().st_size < 2 ** 31, "APK too large")
        with zipfile.ZipFile(final) as z:
            check(members(z) == before, "Unexpected APK change")
            check(all(z.getinfo(ASSETS + p.name).compress_type == zipfile.ZIP_STORED for p in files), "Nested compression")
        # Exclusive creation prevents output clobbering even if a second builder raced us.
        with final.open("rb") as f, output.open("xb") as target:
            shutil.copyfileobj(f, target, 1024 * 1024)
        with final.open("rb") as f, output.open("rb") as target:
            expected = digest(f)
            check(expected == digest(target), "Output copy is incomplete")
        return expected


if __name__ == "__main__":
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("unsigned", type=Path)
    ap.add_argument("downloaded_packs", type=Path)
    ap.add_argument("output", type=Path)
    ap.add_argument("--zipalign", required=True, type=Path)
    args = ap.parse_args()
    index = Path(__file__).resolve().parents[1] / "downloads" / "packs-v1.json"
    try:
        value = bundle(args.unsigned, args.downloaded_packs, args.output, args.zipalign.resolve(strict=True),
                       json.loads(index.read_bytes()))
        print("Unsigned starter SHA-256", value)
    except (OSError, ValueError, KeyError, zipfile.BadZipFile, subprocess.SubprocessError) as error:
        sys.exit("Build failed. " + str(error))
