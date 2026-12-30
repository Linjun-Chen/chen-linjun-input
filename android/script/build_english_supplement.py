#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Recreate the public English supplement offline. Python 3.10+, standard library."""
import argparse
import bz2
import re
from collections import Counter
from hashlib import sha256
from pathlib import Path
from zipfile import ZipFile

CORPUS_SHA = "00e8f4618f4eadc799a55956af237ed70fdcbd7163151c81711971d71ef40302"
ENABLE_SHA = "44e2dd5c16c14336e8d4075a2f625af55a47cbb8b9f9ebcb7fcc3b5b1e1f0e5e"
EXPECTED = "93ff714aa24adee65ff303f83a4c24a58243eaf28d869d3732e218a50ee4958e"
PARENT = {
    "en_dicts/en.dict.yaml": "1049164da983c1c5a933d6401df9a8e5f8a378b0c67b102e0f75f0a65226ec44",
    "en_dicts/en_ext.dict.yaml": "c8648c1dc1ad691c77ef29525244d42482b2e8bcabe08355baec241f563306a2",
    "en_dicts/suishen_english_exact.dict.yaml": "4ea3d3f5c07ee7ecbe70a9bfdee0f12c738167dc066d7da93a585a85a904718e",
    "lua/english_spelling.tsv": "7fdaf2160149c333fdf33af535fe6a32848cea6c2cdb17f7e522df8b1e3313d7",
}
TOKEN = re.compile(r"(?<![\w'’@./-])[a-z]+(?:'[a-z]+)?(?![\w'’@/_-])")
FORM = re.compile(r"(?<![\w'-])[a-zA-Z]{5,18}(?![\w'-])")
HEADER = """# Separate, public English data. See source manifest.
---
name: suishen_english_supplement
version: "2026-12-13"
sort: by_weight
...
"""


def require(ok, message):
    if not ok:
        raise ValueError(message)


def verify(path, expected):
    h = sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    require(h.hexdigest() == expected, f"SHA-256 mismatch for {path.name}")


def fingerprint(sentence):
    words = [m[0] for m in TOKEN.finditer(sentence.casefold()) if len(m[0]) <= 20]
    if not words:
        return None
    return sha256(b"suishen-english-fold-v1:" + " ".join(words).encode()).digest()[:16]


def exclude_existing(rime):
    rejected = set()
    for filename, expected in PARENT.items():
        path = rime / filename
        verify(path, expected)
        with path.open(encoding="utf-8-sig") as source:
            for line in source:
                if line.startswith("#") or "\t" not in line:
                    continue
                for item in line.rstrip("\r\n").split("\t")[:2]:
                    if item.isascii() and item.isalpha():
                        rejected.add(item.lower())
    require(len(rejected) == 192376, "Unexpected exclusion count")
    return rejected


def build(rime, enable_zip, corpus, output):
    require(not output.exists(), "Choose an unused output path")
    verify(enable_zip, ENABLE_SHA)
    verify(corpus, CORPUS_SHA)
    ignored = exclude_existing(rime)
    with ZipFile(enable_zip) as z:
        enabled = set(z.read("WORD.LST").decode("ascii").splitlines())
        require(len(enabled) == 173528, "Wrong ENABLE2K release")
    observed = set()
    lowercase, uppercase, internal = Counter(), Counter(), Counter()
    with bz2.open(corpus, "rt", encoding="utf8") as f:
        for line in f:
            _, language, text = line.rstrip("\r\n").split("\t", 2)
            if language != "eng":
                continue
            text = text.replace("’", "'")
            key = fingerprint(text)
            if key is None or key[0] % 32 < 2 or key in observed:
                continue
            observed.add(key)
            lower, title, inside = set(), set(), set()
            for match in FORM.finditer(text):
                raw, pos = match[0], match.start()
                word = raw.lower()
                if word in ignored:
                    continue
                if raw == word and word in enabled:
                    lower.add(word)
                if pos > 1 and text[pos - 1] == " " and text[pos - 2].isalnum():
                    inside.add(word)
                    if raw.istitle():
                        title.add(word)
            lowercase.update(lower)
            uppercase.update(title)
            internal.update(inside)
    require(len(observed) == 1904268, "Wrong number of distinct training documents")
    labels = {word: word for word, n in lowercase.items() if n >= 2}
    require(len(labels) == 16200, "Unexpected ordinary word count")
    for word, n in uppercase.items():
        if n >= 5 and n * 100 >= 95 * internal[word]:
            labels.setdefault(word, word.capitalize())
    require(len(labels) == 17232 and not ignored.intersection(labels), "Inventory mismatch")
    rows = "".join(f"{labels[word]}\t{word}\t1\n" for word in sorted(labels))
    data = (HEADER + rows).encode("utf8")
    require(sha256(data).hexdigest() == EXPECTED, "Output bytes differ from the reference")
    with output.open("xb") as dst:
        dst.write(data)
    verify(output, EXPECTED)
    print(f"{len(labels)} rows, SHA-256 {EXPECTED}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for arg in ("rime_assets", "enable_zip", "tatoeba_bz2", "output"):
        parser.add_argument(arg, type=Path)
    args = parser.parse_args()
    build(args.rime_assets, args.enable_zip, args.tatoeba_bz2, args.output)
