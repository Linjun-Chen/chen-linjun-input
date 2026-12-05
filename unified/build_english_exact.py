#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Expand a frozen release's English dictionary from ENABLE and Tatoeba."""

import argparse
from collections import Counter
from pathlib import Path
from zipfile import ZipFile

from build_english_continuation import CORPUS_SHA, fingerprint, partition, segments, sentences
from prepare import digest, verify


BASE_SHA = "8e95c9448e117d9475731d343b1847d9279bb8b3088e146499e0a7a18408e8d8"
ENABLE_SHA = "44e2dd5c16c14336e8d4075a2f625af55a47cbb8b9f9ebcb7fcc3b5b1e1f0e5e"
DICTIONARY = "en_dicts/suishen_english_exact.dict.yaml"
MIN_SENTENCES = 24


def table_rows(package, name):
    data = package.read("assets/rime/" + name).decode("utf-8-sig")
    return (line.split("\t") for line in data.splitlines() if "\t" in line and not line.startswith("#"))


def eligible_words(reference, enable):
    with ZipFile(enable) as archive:
        words = set(archive.read("WORD.LST").decode("ascii").splitlines())
    with ZipFile(reference) as package:
        forms = {
            row[0].casefold()
            for name in ("en_dicts/en.dict.yaml", "en_dicts/en_ext.dict.yaml", DICTIONARY)
            for row in table_rows(package, name)
        }
        spelling = dict(table_rows(package, "lua/english_spelling.tsv"))
    return {
        word for word in words - forms
        if 2 <= len(word) <= 17 and word.isascii() and word.isalpha() and word.islower()
        and spelling.get(word, word) == word
    }


def count_words(corpus, eligible):
    counts = Counter()
    seen = set()
    for _, text in sentences(corpus):
        phrases = tuple(segments(text))
        matched = {word for phrase in phrases for word in phrase} & eligible
        if not matched:
            continue
        key = fingerprint(phrases)
        if key in seen or partition(key) != "train":
            continue
        seen.add(key)
        counts.update(matched)
    return counts


def expanded_table(reference, words):
    with ZipFile(reference) as package:
        original = package.read("assets/rime/" + DICTIONARY).decode("utf-8-sig").replace("\r\n", "\n")
    header, body = original.split("...\n", 1)
    if 'version: "2026-12-02"' not in header:
        raise ValueError("Unexpected reference dictionary version")
    header = header.replace('version: "2026-12-02"', 'version: "2026-12-05"')
    rows = body.splitlines()
    rows.extend(f"{word}\t{word}" for word in words)
    return (header + "...\n" + "\n".join(sorted(rows, key=str.casefold)) + "\n").encode()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("reference", type=Path, help="signed beta.81 ARM64 APK")
    parser.add_argument("enable", type=Path, help="pinned ENABLE2K archive")
    parser.add_argument("corpus", type=Path, help="pinned Tatoeba English export")
    parser.add_argument("output", type=Path, help="path for a new Rime YAML table")
    args = parser.parse_args()
    verify(args.reference, BASE_SHA)
    verify(args.enable, ENABLE_SHA)
    verify(args.corpus, CORPUS_SHA)
    counts = count_words(args.corpus, eligible_words(args.reference, args.enable))
    words = {word for word, count in counts.items() if count >= MIN_SENTENCES}
    with args.output.open("xb") as output:
        output.write(expanded_table(args.reference, words))
    print(f"{len(words)} additions; SHA-256 {digest(args.output)}")


if __name__ == "__main__":
    main()
