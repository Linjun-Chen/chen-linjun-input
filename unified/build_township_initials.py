#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Build a guarded full-Pinyin abbreviation table for bundled townships."""

from argparse import ArgumentParser
from collections import defaultdict
import json
from pathlib import Path
import re
from zipfile import ZipFile

from build_exact_dictionary import RIME, TOWNSHIP_SOURCE, existing_catalog, stock_dictionary, township_rows
from prepare import digest, save


TABLE = "suishen_township_initials.txt"
MANIFEST = "township-initials.json"
CODE = re.compile(r"[bpmfdtnlgkhjqxzcsryw]{4,8}")
RESERVED_TABLES = {
    "suishen_exact_words_full.txt", "suishen_exact_prefix_full.txt",
    "suishen_reviewed_initials.txt", "suishen_mixed.txt", "suishen_expansion_mixed_full.txt",
}


def reserved_codes(apk):
    reserved = set()
    for name in apk.namelist():
        if not name.startswith(RIME):
            continue
        relative = name.removeprefix(RIME)
        is_short_index = relative.startswith("lua/short_word_data/")
        if relative not in RESERVED_TABLES and not is_short_index:
            continue
        for line in apk.read(name).decode("utf-8").splitlines():
            if line and not line.startswith("#"):
                fields = line.split("\t")
                code = fields[0 if is_short_index else 1]
                if CODE.fullmatch(code):
                    reserved.add(code)
    return reserved


def aliases(rows, full_codes, reserved):
    by_key = defaultdict(set)
    for name, reading in rows:
        syllables = reading.split()
        key = "".join(part[0] for part in syllables)
        if CODE.fullmatch(key):
            by_key[key].add((name, "".join(syllables)))
    for key, places in sorted(by_key.items()):
        if len(places) != 1 or key in reserved:
            continue
        name, full = next(iter(places))
        if full_codes.get(name) == full:
            yield key, name


def generate(apk_path, snapshot, output):
    with ZipFile(apk_path) as apk:
        _, readings = stock_dictionary(apk)
        catalog, _, _ = existing_catalog(apk)
        reserved = reserved_codes(apk)
    places = township_rows(snapshot, set(), readings)
    entries = list(aliases(places, catalog["full"], reserved))
    if not entries:
        raise ValueError("The township abbreviation table is empty")
    output.mkdir(parents=True, exist_ok=True)
    table = output / TABLE
    header = "# Rime table\n# coding: utf-8\n# Township names from modood and contributors, WTFPL-2.0.\n"
    save(table, header + "".join(f"{place}\t{code}\t1\n" for code, place in entries))
    manifest = dict(source=TOWNSHIP_SOURCE, baseline_apk_sha256=digest(apk_path),
                    file=TABLE, sha256=digest(table), count=len(entries))
    save(output / MANIFEST, json.dumps(manifest, ensure_ascii=False, indent=2) + "\n")
    return manifest


if __name__ == "__main__":
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--prior-apk", required=True, type=Path)
    parser.add_argument("--townships", required=True, type=Path)
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    print(generate(args.prior_apk, args.townships, args.output)["count"], "township abbreviations")
