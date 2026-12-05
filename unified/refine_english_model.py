#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Refine English spelling and prefix ordering using pinned public sources."""

import argparse
from collections import defaultdict
import csv
from hashlib import sha256
import json
from pathlib import Path
from zipfile import ZipFile

from build_english_exact import DICTIONARY, ENABLE_SHA, MIN_SENTENCES, count_words, table_rows
from build_english_continuation import CORPUS_SHA, SOURCE as CORPUS_URL
from build_english_model import PLAIN
from prepare import digest, verify


BASE_SHA = "f8b4e6344040e187fd465b26741666daae236261a59ec081138ba9cc2bdd2d50"
TYPOS_REVISION = "60a2afeaf487a76eaa8b72f1dae230838b6cd720"
TYPOS_URL = (
    f"https://raw.githubusercontent.com/crate-ci/typos/{TYPOS_REVISION}/"
    "crates/typos-dict/assets/words.csv"
)
TYPOS_SHA = "d4a22be2afef7a55e3b4ec1f90c92ec17f40767725b46f4c103214337f11b041"
SPELLING = "english_spelling.tsv"
PREFIXES = "english_prefix.tsv"


def near_spelling(input_word, target):
    if abs(len(input_word) - len(target)) > 2:
        return False
    previous = list(range(len(target) + 1))
    for i, source_char in enumerate(input_word, 1):
        current = [i]
        for j, target_char in enumerate(target, 1):
            current.append(min(current[j - 1] + 1, previous[j] + 1,
                               previous[j - 1] + (source_char != target_char)))
        previous = current
    return previous[-1] <= 2


def documented_pairs(path, vocabulary, dictionary, prefixes, spelling):
    options = defaultdict(set)
    with path.open(encoding="utf-8", newline="") as source:
        for key, *choices in csv.reader(source):
            if len(key) >= 5 and PLAIN.fullmatch(key) and key not in vocabulary:
                options[key].update(choices)
    protected = spelling.keys() | prefixes.keys()
    pairs = {}
    for key, choices in options.items():
        if key not in protected and len(choices) == 1:
            target, = choices
            if target in dictionary and PLAIN.fullmatch(target) and near_spelling(key, target):
                pairs[key] = target
    return pairs


def updated_prefixes(prefixes, vocabulary, counts):
    ranked = dict(prefixes)
    for prefix, choices in prefixes.items():
        if len(prefix) < 5 or prefix in vocabulary or len(choices) < 2:
            continue
        # Favor a word only when the wider corpus gives a clear margin, taking
        # the number of letters saved by a completion into account.
        def effort(word):
            return 10 + len(word) - len(prefix)

        leader = choices[0]
        for word in choices[1:]:
            if counts[word] * effort(leader) > counts[leader] * effort(word):
                leader = word
        previous = choices[0]
        if (leader != previous and counts[leader] >= 40
                and counts[leader] * effort(previous) >= 3 * counts[previous] * effort(leader)):
            ranked[prefix] = [leader, *(word for word in choices if word != leader)]
    return ranked


def refine(reference, enable, corpus, typos, manifest, output):
    for path, sha in ((reference, BASE_SHA), (enable, ENABLE_SHA), (corpus, CORPUS_SHA), (typos, TYPOS_SHA)):
        verify(path, sha)
    summary = json.loads(manifest.read_bytes())
    with ZipFile(reference) as package, ZipFile(enable) as valid_words:
        dictionary = {row[0].casefold() for name in ("en_dicts/en.dict.yaml", "en_dicts/en_ext.dict.yaml", DICTIONARY)
                      for row in table_rows(package, name)}
        # Rime accepts the apostrophe-free code for existing contractions and possessives.
        aliases = {word.replace("'", "") for word in dictionary if "'" in word}
        vocabulary = dictionary | aliases | set(valid_words.read("WORD.LST").decode("ascii").splitlines())
        spelling = dict(table_rows(package, "lua/" + SPELLING))
        prefixes = {prefix: choices for prefix, *choices in table_rows(package, "lua/" + PREFIXES)}
        for name in (SPELLING, PREFIXES):
            if sha256(package.read("assets/rime/lua/" + name)).hexdigest() != summary["assets"][name]:
                raise ValueError(f"Legacy manifest does not match the signed reference's {name}")
    pairs = documented_pairs(typos, vocabulary, dictionary, prefixes, spelling)
    words = pairs.keys() | set(pairs.values()) | {word for options in prefixes.values() for word in options}
    counts = count_words(corpus, words)
    additions = {key: target for key, target in pairs.items()
                 if counts[target] >= MIN_SENTENCES and counts[target] >= 50 * counts[key]}
    refined = updated_prefixes(prefixes, vocabulary, counts)
    output.mkdir(parents=True, exist_ok=False)
    tables = {
        SPELLING: ((key, target) for key, target in sorted((spelling | additions).items())),
        PREFIXES: ((key, *choices) for key, choices in sorted(refined.items())),
    }
    for name, rows in tables.items():
        header = ("# Original Tatoeba CC0 table with reviewed crate-ci/typos pairs (MIT).\n"
                  if name == SPELLING else "# Tatoeba training-corpus English completions.\n")
        path = output / name
        path.write_text(header + "".join("\t".join(row) + "\n" for row in rows), encoding="utf-8", newline="\n")
        summary["assets"][name] = digest(path)
    summary["refinements"] = {
        "baseline_apk_sha256": BASE_SHA,
        "typos": {"url": TYPOS_URL, "sha256": TYPOS_SHA, "license": "MIT"},
        "frequency_corpus": {"url": CORPUS_URL, "sha256": CORPUS_SHA, "fold": "train"},
        "additional_corrections": len(additions),
        "reordered_prefixes": sum(refined[prefix] != choices for prefix, choices in prefixes.items()),
    }
    (output / "english_model.json").write_text(json.dumps(summary, indent=2, sort_keys=True) + "\n",
                                               encoding="utf-8", newline="\n")
    print(json.dumps(summary["refinements"], indent=2))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("reference", type=Path, help="signed beta.82 ARM64 APK")
    parser.add_argument("enable", type=Path, help="pinned ENABLE2K archive")
    parser.add_argument("corpus", type=Path, help="pinned full Tatoeba English export")
    parser.add_argument("typos", type=Path, help="pinned crate-ci/typos words.csv")
    parser.add_argument("manifest", type=Path, help="original beta.82 english_model.json")
    parser.add_argument("output", type=Path, help="directory to create for the refined tables")
    refine(**vars(parser.parse_args()))
