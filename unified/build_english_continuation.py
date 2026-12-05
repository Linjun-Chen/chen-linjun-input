#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Build an offline continuation table from a pinned Tatoeba English export."""

import argparse
import bz2
from collections import Counter, defaultdict
from hashlib import sha256
import heapq
import re
from pathlib import Path
from sys import intern

from build_english_model import FORMULAS
from prepare import HERE, digest, verify


SOURCE = "https://downloads.tatoeba.org/exports/per_language/eng/eng_sentences.tsv.bz2"
CORPUS_SHA = "00e8f4618f4eadc799a55956af237ed70fdcbd7163151c81711971d71ef40302"
TOKEN = re.compile(r"(?<![\w'’@./-])[a-z]+(?:'[a-z]+)?(?![\w'’@/_-])")
WHITESPACE = re.compile(r"[ \t]+")
MAX_CONTEXT = 4
FOLD_SEED = b"suishen-english-fold-v1:"
ROW_LIMITS = (10_000, 85_000, 80_000, 30_000)
MIN_CONTINUATIONS = 2
MIN_CONTEXT_MASS = 5
MIN_WORD_FREQUENCY = 10
BACKOFF_STRENGTH = 12


def sentences(export):
    with bz2.open(export, "rt", encoding="utf-8") as source:
        for line in source:
            identifier, language, text = line.rstrip("\r\n").split("\t", 2)
            if language == "eng":
                yield identifier, text.casefold().replace("’", "'")


def segments(text):
    words = []
    end = 0
    for match in TOKEN.finditer(text):
        word = match[0]
        if words and (len(word) > 20 or not WHITESPACE.fullmatch(text[end:match.start()])):
            yield tuple(words)
            words.clear()
        end = match.end()
        if len(word) <= 20:
            words.append(intern(word))
    if words:
        yield tuple(words)


def fingerprint(phrases):
    # Quotation, punctuation and spacing variants share a fold.
    return sha256(FOLD_SEED + " ".join(word for phrase in phrases for word in phrase).encode()).digest()[:16]


def partition(key):
    return {0: "validation", 1: "test"}.get(key[0] % 32, "train")


def tally(export):
    counts = [defaultdict(Counter) for _ in range(MAX_CONTEXT)]
    seen = set()
    vocabulary = Counter()
    for _, text in sentences(export):
        phrases = tuple(segments(text))
        key = fingerprint(phrases)
        if not phrases or key in seen or partition(key) != "train":
            continue
        seen.add(key)
        for phrase in phrases:
            vocabulary.update(phrase)
            for index in range(1, len(phrase)):
                for size in range(1, min(index, MAX_CONTEXT) + 1):
                    counts[size - 1][phrase[index - size:index]][phrase[index]] += 1
    return counts, vocabulary, len(seen)


def read_table(raw):
    return {tuple(context.split()): tuple(choices) for context, *choices in
            (line.split("\t") for line in raw.decode("utf-8").splitlines() if line and not line.startswith("#"))}


def ranked_table(counts, vocabulary, baseline):
    result = dict(baseline)
    for size, (contexts, row_limit) in enumerate(zip(counts, ROW_LIMITS, strict=True), 1):
        # Keep recurring continuations and prefer contexts with more evidence
        # when they reach the table's size budget.
        supported = (
            (-mass, context) for context, options in contexts.items()
            if (mass := sum(n for word, n in options.items()
                            if n >= MIN_CONTINUATIONS and vocabulary[word] >= MIN_WORD_FREQUENCY)) >= MIN_CONTEXT_MASS
        )
        for _, context in heapq.nsmallest(row_limit, supported):
            options = contexts[context]
            choices = {word for word, n in options.items()
                       if n >= MIN_CONTINUATIONS and vocabulary[word] >= MIN_WORD_FREQUENCY}
            if size > 1:
                shorter = context[1:]
                choices.update(result.get(shorter, ()))
                lower = counts[size - 2].get(shorter, {})
                mass = sum(lower.values())
                # Give the shorter context more weight when the longer context
                # has many different continuations.
                strength = BACKOFF_STRENGTH * (1 + min(len(options), 25) / 25)
                sorted_choices = sorted(choices, key=lambda word: (
                    -(options[word] + (strength * lower.get(word, 0) / mass if mass else 0)), word))
            else:
                sorted_choices = sorted(choices, key=lambda word: (-options[word], word))
            result[context] = tuple(sorted_choices[:3])
    for context, words in FORMULAS.items():
        tokens = tuple(context.split())
        result[tokens] = tuple(dict.fromkeys((*words, *result.get(tokens, ()))))[:3]
    return result


def table_bytes(table):
    rows = (" ".join(context) + "\t" + "\t".join(words) for context, words in table.items())
    return (
        "# English next-word frequencies derived from Tatoeba contributors (CC BY 2.0 FR and CC0).\n"
        "# Attribution, corpus checksum and rebuild instructions are in ENGLISH-CONTINUATION.md.\n"
        + "\n".join(sorted(rows)) + "\n"
    ).encode("utf-8")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("corpus", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    verify(args.corpus, CORPUS_SHA)
    baseline = read_table((HERE / "keyboard/english_next.tsv").read_bytes())
    counts, vocabulary, sentence_count = tally(args.corpus)
    table = ranked_table(counts, vocabulary, baseline)
    with args.output.open("xb") as output:
        output.write(table_bytes(table))
    print(f"{sentence_count} training sentences; {len(table)} contexts; SHA-256 {digest(args.output)}")


if __name__ == "__main__":
    main()
