#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Build the small offline English typing tables."""

import argparse
import bz2
from collections import Counter, defaultdict
from io import TextIOWrapper
from itertools import chain
import json
from pathlib import Path
import re
from zipfile import ZipFile

from build_dictionary import dictionary_rows
from prepare import HERE, ICE_ROOT, UPSTREAM, digest, save, verify


SOURCE = "https://downloads.tatoeba.org/exports/per_language/eng/eng_sentences_CC0.tsv.bz2"
CORPUS_SHA = "c2e2edd063a31cbbc8e416a4858225e934bbb0afff485031821e59f230ccf1ca"
ENABLE2K = ("https://raw.githubusercontent.com/en-wl/wordlist/"
            "cbd0e208d5ac3786e221166f95e805efaeb2316f/other/enable2k.zip")
ENABLE2K_SHA = "44e2dd5c16c14336e8d4075a2f625af55a47cbb8b9f9ebcb7fcc3b5b1e1f0e5e"
TOKEN = re.compile(r"[A-Za-z]+(?:['’][A-Za-z]+)?")
PLAIN = re.compile(r"[a-z]{3,20}")
# The base word occurs too few times in the pinned corpus for the automatic threshold.
REVIEWED_SWAPS = {"recieve": "receive"}
# Common standalone conversational formulas lack coverage in this CC0 export.
# Keep this list small and use the corpus for the broader vocabulary.
FORMULAS = {
    "all the": ("best",),
    "good to": ("know", "see"),
    "happy to": ("help",),
    "see you": ("later", "soon", "tomorrow"),
    "take": ("care",),
    "you're": ("welcome",),
}


def read_corpus(path):
    unigrams = Counter()
    next_words = defaultdict(Counter)
    seen = set()
    with bz2.open(path, "rt", encoding="utf-8") as source:
        for row in source:
            _, language, sentence, _ = row.rstrip("\r\n").split("\t", 3)
            if language != "eng" or sentence.casefold() in seen:
                continue
            seen.add(sentence.casefold())
            left = []
            previous_end = 0
            for match in TOKEN.finditer(sentence):
                if not sentence[previous_end:match.start()].isspace():
                    left.clear()
                previous_end = match.end()
                word = match[0].lower().replace("’", "'")
                if len(word) > 20:
                    left.clear()
                    continue
                unigrams[word] += 1
                for size in range(1, len(left) + 1):
                    next_words[" ".join(left[-size:])][word] += 1
                left = (left + [word])[-2:]
    return unigrams, next_words, len(seen)


def vocabulary(ice):
    words = set()
    with ZipFile(ice) as archive:
        for filename in ("en_dicts/en.dict.yaml", "en_dicts/en_ext.dict.yaml"):
            with TextIOWrapper(archive.open(ICE_ROOT + filename), encoding="utf-8-sig") as source:
                for row in dictionary_rows(source):
                    words.update(value.strip().lower() for value in row[:2] if value)
    return words


def transpositions(word):
    for index in range(len(word) - 1):
        if word[index] != word[index + 1]:
            yield word[:index] + word[index + 1] + word[index] + word[index + 2:]


def swaps(unigrams, stock):
    alternatives = defaultdict(set)
    for word, count in unigrams.items():
        if count < 30 or word not in stock or not PLAIN.fullmatch(word):
            continue
        for mistyped in transpositions(word):
            if mistyped not in stock and not unigrams[mistyped]:
                alternatives[mistyped].add(word)
    # Ambiguous edits and any attested existing spelling stay untouched.
    return {mistyped: next(iter(words)) for mistyped, words in alternatives.items() if len(words) == 1}


def removals(word, positions):
    return (word[:index] + word[index + 1:] for index in positions)


def omissions(unigrams, stock, valid_words, protected):
    proposals = {}
    for word, count in unigrams.items():
        if count >= 30 and len(word) >= 5 and word in stock and PLAIN.fullmatch(word):
            for typo in removals(word, range(1, len(word) - 1)):
                proposals[typo] = word

    known = stock | unigrams.keys() | valid_words
    literals = (proposals.keys() & valid_words) - stock
    fixes = {typo: word for typo, word in proposals.items() if typo not in known and typo not in protected}

    # Even a rare complete word can make a proposed repair ambiguous.
    for word in known:
        if PLAIN.fullmatch(word):
            for typo in chain(removals(word, range(len(word))), transpositions(word)):
                if typo in fixes and fixes[typo] != word:
                    del fixes[typo]
    return fixes, literals


def completions(unigrams, stock):
    eligible = {word for word, count in unigrams.items()
                if count >= 6 and word in stock and PLAIN.fullmatch(word)}
    endings = (("ies", ("y",)), ("ied", ("y",)), ("ing", ("", "e")), ("ed", ("", "e")),
               ("s", ("",)), ("es", ("",)), ("ly", ("",)))
    by_prefix = defaultdict(Counter)
    for word in sorted(eligible):
        base = next((word[:-len(suffix)] + tail for suffix, tails in endings
                     if word.endswith(suffix) for tail in tails
                     if word[:-len(suffix)] + tail in eligible), word)
        for size in range(3, min(len(word), 13)):
            prefix = word[:size]
            # Back off to an attested base when it still extends the typed prefix.
            # This keeps several forms of one word from filling the visible strip.
            representative = base if base.startswith(prefix) and len(base) > size else word
            mass = unigrams[word] * (4 if representative == word else 3)
            by_prefix[prefix][representative] += mass
    return {prefix: sorted(options, key=lambda word: (-options[word] / (len(word) - len(prefix) + 10), word))[:3]
            for prefix, options in by_prefix.items()}


def write_tables(corpus, ice, enable2k, output):
    verify(corpus, CORPUS_SHA)
    verify(ice, UPSTREAM["rime-ice"])
    verify(enable2k, ENABLE2K_SHA)
    unigrams, next_words, sentences = read_corpus(corpus)
    stock = vocabulary(ice)
    with ZipFile(enable2k) as archive:
        valid_words = set(archive.read("WORD.LST").decode("ascii").lower().splitlines())
    transposed = swaps(unigrams, stock)
    transposed_literals = transposed.keys() & valid_words
    transposed = {typo: word for typo, word in transposed.items() if typo not in transposed_literals}
    for typo, word in REVIEWED_SWAPS.items():
        if word not in stock or typo in stock or typo in unigrams or typo in valid_words or typo not in transpositions(word):
            raise ValueError(f"Invalid reviewed English transposition: {typo} -> {word}")
        transposed.setdefault(typo, word)
        if transposed[typo] != word:
            raise ValueError(f"Conflicting English transposition: {typo}")
    prefixes = completions(unigrams, stock)
    omitted, omitted_literals = omissions(unigrams, stock, valid_words, transposed.keys() | prefixes.keys())
    literals = transposed_literals | omitted_literals
    fixes = transposed | omitted | {word: word for word in literals}
    continuations = {}
    for context, options in next_words.items():
        common = sorted(((-count, word) for word, count in options.items() if count >= 3))
        if common:
            continuations[context] = [word for _, word in common[:3]]
    for context, words in FORMULAS.items():
        continuations[context] = list(dict.fromkeys((*words, *continuations.get(context, ()))))[:3]
    files = {
        "english_spelling.tsv": (f"{key}\t{value}" for key, value in sorted(fixes.items())),
        "english_prefix.tsv": (f"{prefix}\t" + "\t".join(words)
                               for prefix, words in sorted(prefixes.items())),
        "english_next.tsv": (f"{context}\t" + "\t".join(words)
                             for context, words in sorted(continuations.items())),
    }
    for filename, rows in files.items():
        save(output / filename, "# English CC0 text from Tatoeba and authored examples.\n" + "\n".join(rows) + "\n")
    summary = {
        "source": SOURCE, "corpus_sha256": CORPUS_SHA, "ice_sha256": digest(ice), "license": "CC0-1.0",
        "spelling_guard": {"source": ENABLE2K, "sha256": ENABLE2K_SHA, "license": "Public domain",
                           "words": len(valid_words), "credit": "Alan Beale and the ENABLE contributors"},
        "distinct_sentences": sentences, "continuation_contexts": len(continuations),
        "unambiguous_swaps": len(transposed), "unambiguous_omissions": len(omitted),
        "reviewed_swaps": REVIEWED_SWAPS,
        "protected_words": len(literals),
        "completion_prefixes": len(prefixes),
        "assets": {name: digest(output / name) for name in files},
    }
    save(output / "english_model.json", json.dumps(summary, sort_keys=True, indent=2) + "\n")
    print(json.dumps(summary, indent=2))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--corpus", type=Path, required=True)
    parser.add_argument("--rime-ice", type=Path, required=True)
    parser.add_argument("--enable2k", type=Path, required=True, help="the pinned ENABLE2K ZIP")
    parser.add_argument("--output", type=Path, default=HERE / "keyboard")
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    write_tables(args.corpus, args.rime_ice, args.enable2k, args.output)
