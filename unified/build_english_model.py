#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Build the small offline English typing tables."""

import argparse
import bz2
from collections import Counter, defaultdict
from io import TextIOWrapper
import json
from pathlib import Path
import re
from zipfile import ZipFile

from build_dictionary import dictionary_rows
from prepare import HERE, ICE_ROOT, UPSTREAM, digest, save, verify


SOURCE = "https://downloads.tatoeba.org/exports/per_language/eng/eng_sentences_CC0.tsv.bz2"
CORPUS_SHA = "c2e2edd063a31cbbc8e416a4858225e934bbb0afff485031821e59f230ccf1ca"
TOKEN = re.compile(r"[A-Za-z]+(?:['’][A-Za-z]+)?")
PLAIN = re.compile(r"[a-z]{3,20}")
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


def swaps(unigrams, stock):
    alternatives = defaultdict(set)
    for word, count in unigrams.items():
        if count < 30 or word not in stock or not PLAIN.fullmatch(word):
            continue
        for i in range(len(word) - 1):
            mistyped = word[:i] + word[i + 1] + word[i] + word[i + 2:]
            if mistyped not in stock and not unigrams[mistyped]:
                alternatives[mistyped].add(word)
    # Ambiguous edits and any attested existing spelling stay untouched.
    return {mistyped: next(iter(words)) for mistyped, words in alternatives.items() if len(words) == 1}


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


def write_tables(corpus, ice, output):
    verify(corpus, CORPUS_SHA)
    verify(ice, UPSTREAM["rime-ice"])
    unigrams, next_words, sentences = read_corpus(corpus)
    stock = vocabulary(ice)
    fixes = swaps(unigrams, stock)
    prefixes = completions(unigrams, stock)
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
        "distinct_sentences": sentences, "continuation_contexts": len(continuations),
        "unambiguous_swaps": len(fixes), "completion_prefixes": len(prefixes),
        "assets": {name: digest(output / name) for name in files},
    }
    save(output / "english_model.json", json.dumps(summary, sort_keys=True, indent=2) + "\n")
    print(json.dumps(summary, indent=2))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--corpus", type=Path, required=True)
    parser.add_argument("--rime-ice", type=Path, required=True)
    parser.add_argument("--output", type=Path, default=HERE / "keyboard")
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    write_tables(args.corpus, args.rime_ice, args.output)
