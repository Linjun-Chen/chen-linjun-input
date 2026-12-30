#!/usr/bin/env python3
# SPDX-License-Identifier: MIT
"""Check extracted mobile build inputs and optionally prepare the real offline-pack tests.

Uses only the standard library. Validates hashes, never extracts or executes files.
Use SHA256SUMS.txt to check the downloaded source ZIP separately before extracting it.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import re
import stat
import sys


def expect(condition, message):
    if not condition:
        raise ValueError(message)


def digest(path):
    info = path.lstat()
    expect(stat.S_ISREG(info.st_mode) and not (getattr(info, "st_file_attributes", 0)
           & stat.FILE_ATTRIBUTE_REPARSE_POINT), f"Expected a plain file: {path.name}")
    sha = hashlib.sha256()
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            sha.update(block)
    return sha.hexdigest()


def member(folder, name):
    p = PurePosixPath(name)
    expect(name == p.as_posix() and name not in ("", ".") and not p.is_absolute()
           and not {"", ".", ".."}.intersection(p.parts) and not re.search(r"[:\\\x00-\x1f]", name),
           "Unexpected relative path")
    local = folder.joinpath(*p.parts)
    expect(local.resolve(strict=True) == local and local.is_file(), "Expected a local file")
    return local


def index(path):
    return json.loads(path.read_text(encoding="utf-8"))


def verify(root, catalog):
    source = index(member(root, "SOURCE.json"))
    expect(source["schema"] == 1 and source["root"] == "android"
           and source["versionCode"] == catalog["channels"]["test"]["versionCode"]
           and source["versionName"] == "1.0.0-beta." + str(catalog["beta"])
           and digest(root / "SOURCE.json") == catalog["source"]["manifestSha256"],
           "Source and catalog differ. Use the matching release tag.")
    files = source["files"]
    expect(isinstance(files, dict) and "app/src/main/assets/enhancements-v1.json" in files
           and "gradlew" in files, "Incomplete project")
    seen = set()
    for name, expected in files.items():
        expect(os.path.normcase(name) not in seen, "Duplicate file")
        seen.add(os.path.normcase(name))
        expect(digest(member(root, "android/" + name)) == expected, f"Hash mismatch: {name}")
    return source


def fixture(root, folder, catalog, out):
    items = index(member(root, "android/app/src/main/assets/enhancements-v1.json"))
    expect(catalog["schema"] == 1 and set(catalog["assets"]) == set(items), "Different pack list")
    lines = []
    for kind, spec in items.items():
        expect(re.fullmatch("[a-z-]+", kind), "Invalid pack type")
        entry = catalog["assets"][kind]
        expect(entry["file"] == "suishen-" + kind + "-v1.zip", "Unexpected pack name")
        path = member(folder, entry["file"])
        expect(not re.search(r"[\r\n\t]", str(path)) and path.stat().st_size == entry["size"]
               and digest(path) == entry["sha256"], f"Check the pack: {kind}")
        for name, meta in spec.items():
            expect(re.fullmatch(r"(?:(?:en-zh-Hans|zh-Hans-en)/)?[A-Za-z0-9_-][A-Za-z0-9_.-]*", name) and ".." not in name and
                   re.fullmatch("[a-f0-9]{64}", meta["sha256"]) and type(meta["size"]) is int
                   and meta["size"] > 0, "Invalid model entry")
            lines.append("\t".join((kind, name, str(meta["size"]), meta["sha256"], str(path))))
    with out.open("x", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines) + "\n")
    return len(lines)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path, help="Folder containing SOURCE.json and android/")
    parser.add_argument("--packs", type=Path, help="Folder with all eight verified ZIP files")
    parser.add_argument("--fixture", type=Path, help="A new private TSV outside the repository")
    args = parser.parse_args()
    if bool(args.packs) != bool(args.fixture):
        parser.error("Use --packs and --fixture together")
    checkout = Path(__file__).resolve().parents[1]
    root = args.source.resolve(strict=True)
    source = verify(root, index(checkout / "downloads/catalog-v1.json"))
    print(source["versionName"], "verified listed build inputs:", len(source["files"]))
    if args.packs:
        expect(not args.fixture.resolve().is_relative_to(checkout)
               and not args.fixture.resolve().is_relative_to(root),
               "Keep local fixture paths outside the checkout and extracted project")
        count = fixture(root, args.packs.resolve(strict=True),
                        index(checkout / "downloads/packs-v1.json"), args.fixture)
        print("Verified packs. Private fixture entries:", count)


if __name__ == "__main__":
    try:
        main()
    except (OSError, KeyError, ValueError, TypeError) as error:
        sys.exit("Input check failed: " + str(error))
