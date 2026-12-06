#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Add unambiguous QWERTY neighbor substitutions to a frozen spelling table."""

import argparse
from hashlib import sha256
import json
from pathlib import Path
import re
from zipfile import ZipFile

from build_english_continuation import CORPUS_SHA, SOURCE as CORPUS_URL
from build_english_exact import DICTIONARY, ENABLE_SHA, MIN_SENTENCES, count_words, table_rows
from prepare import digest, verify


BASE_SHA = "4368945d16b9ef10f49846d1a90805c53a52c2981d95bb5626f148f68205dc72"
SPELLING = "english_spelling.tsv"
PREFIXES = "english_prefix.tsv"
ENGLISH_DICTIONARIES = ("en_dicts/en.dict.yaml", "en_dicts/en_ext.dict.yaml", DICTIONARY)
KEY_ROWS = ("qwertyuiop", "asdfghjkl", "zxcvbnm")
ROW_OFFSETS = (0, 1, 3)  # Half-key units, from the left edge of the first row.
KEY_POSITIONS = {
    key: (row, ROW_OFFSETS[row] + 2 * column)
    for row, keys in enumerate(KEY_ROWS)
    for column, key in enumerate(keys)
}
NEIGHBORS = {
    key: tuple(
        other for other, (y2, x2) in KEY_POSITIONS.items()
        if key != other and abs(y - y2) <= 1 and abs(x - x2) <= 2
    )
    for key, (y, x) in KEY_POSITIONS.items()
}
PLAIN = re.compile("[a-z]+")
CORRECTION = re.compile("[a-z]{5,18}")
MAX_TARGET_WORDS = 4000


def typo_keys(word):
    for position, letter in enumerate(word):
        for neighbor in NEIGHBORS[letter]:
            yield word[:position] + neighbor + word[position + 1:]


def vocabulary(reference, enable):
    stock, forms = set(), set()
    with ZipFile(reference) as package:
        for dictionary in ENGLISH_DICTIONARIES:
            for surface, code, *_ in table_rows(package, dictionary):
                word = surface.casefold()
                if PLAIN.fullmatch(word):
                    stock.add(word)
                for form in (word, code.casefold()):
                    alias = form.replace("'", "").replace("’", "")
                    if PLAIN.fullmatch(alias):
                        forms.add(alias)
    with ZipFile(enable) as archive:
        standard = set(archive.read("WORD.LST").decode("ascii").splitlines())
    return stock, forms, standard


def refine(reference, enable, corpus, manifest, output):
    for path, sha in ((reference, BASE_SHA), (enable, ENABLE_SHA), (corpus, CORPUS_SHA)):
        verify(path, sha)
    summary = json.loads(manifest.read_bytes())
    with ZipFile(reference) as package:
        for name in (SPELLING, PREFIXES):
            actual = sha256(package.read("assets/rime/lua/" + name)).hexdigest()
            if actual != summary["assets"][name]:
                raise ValueError(f"The manifest differs from the signed reference's {name}")
        spelling = dict(table_rows(package, "lua/" + SPELLING))
        prefixes = {prefix for prefix, *_ in table_rows(package, "lua/" + PREFIXES)}
    stock, forms, standard = vocabulary(reference, enable)
    known = forms | standard
    protected = (known | spelling.keys() | prefixes
                 | {word[:length] for word in forms for length in range(5, min(19, len(word)))})
    eligible = {word for word in stock & standard if CORRECTION.fullmatch(word)}
    support = count_words(corpus, eligible)
    frequent = sorted((word for word, count in support.items() if count >= MIN_SENTENCES),
                      key=lambda word: (-support[word], word))[:MAX_TARGET_WORDS]
    proposals = {
        typo: word
        for word in frequent
        for typo in typo_keys(word) if typo not in protected
    }
    # Even an uncommon valid word can make a proposed correction ambiguous.
    ambiguous = {
        typo for word in known if CORRECTION.fullmatch(word)
        for typo in typo_keys(word) if typo in proposals and proposals[typo] != word
    }
    additions = {typo: word for typo, word in proposals.items() if typo not in ambiguous}
    used_as_written = count_words(corpus, additions.keys())
    additions = {
        typo: word for typo, word in additions.items()
        if support[word] >= 50 * used_as_written[typo]
    }
    output.mkdir(parents=True, exist_ok=False)
    table = output / SPELLING
    rows = sorted((spelling | additions).items())
    table.write_text(
        "# Tatoeba CC0, reviewed crate-ci/typos (MIT), and unambiguous QWERTY neighbors.\n"
        + "".join(f"{typo}\t{word}\n" for typo, word in rows),
        encoding="utf-8", newline="\n",
    )
    summary["assets"][SPELLING] = digest(table)
    details = {
        "baseline_apk_sha256": BASE_SHA,
        "frequency_corpus": {"url": CORPUS_URL, "sha256": CORPUS_SHA, "fold": "train"},
        "layout": list(KEY_ROWS),
        "row_offsets_half_keys": list(ROW_OFFSETS),
        "min_distinct_training_sentences": MIN_SENTENCES,
        "min_target_to_typo_ratio": 50,
        "max_target_words": MAX_TARGET_WORDS,
        "ambiguous_keys_excluded": len(ambiguous),
        "new_corrections": len(additions),
        "new_target_words": len(set(additions.values())),
    }
    summary["neighbor_corrections"] = details
    (output / "english_model.json").write_text(
        json.dumps(summary, indent=2, sort_keys=True) + "\n", encoding="utf-8", newline="\n",
    )
    print(json.dumps(details, indent=2), flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("reference", type=Path, help="signed beta.128 QA APK")
    parser.add_argument("enable", type=Path, help="pinned ENABLE2K archive")
    parser.add_argument("corpus", type=Path, help="pinned Tatoeba English export")
    parser.add_argument("manifest", type=Path, help="beta.128 english_model.json")
    parser.add_argument("output", type=Path, help="directory to create for the refined tables")
    refine(**vars(parser.parse_args()))
