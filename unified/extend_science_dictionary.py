#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Build the verified mathematics and physics word tables from pinned glossaries."""

from argparse import ArgumentParser
from collections import Counter, defaultdict
from csv import DictReader
from io import TextIOWrapper
import json
from pathlib import Path
import re
from zipfile import ZipFile

from build_dictionary import HAN, dictionary_rows, reading_validator
from expand_dictionary import word_key
from prepare import HERE, digest, save, verify


VERSION = "2026-12-06"
REFERENCE_APK = "d4c7d5245bfac664d1b0387f7f922827bf987aedde0ed028acfafef9d9837055"
ASSETS = "assets/rime/"
LICENSE = "Taiwan Open Government Data License 1.0"
SOURCES = {
    "math": (
        "https://data.gov.tw/dataset/15445",
        "國家教育研究院-數學名詞-兩岸數學學術名詞",
        "naer-math-cn.csv",
        "3618ae747f4e2fd071a9ca0ee825298d29eada1c347cdb8ffa5110ede3c99352",
    ),
    "physics": (
        "https://data.gov.tw/dataset/15274",
        "國家教育研究院-兩岸對照名詞-物理學學術名詞",
        "naer-physics-cn.csv",
        "fabe4c6b2917f2ba8a587b3c1a1e8eae907a6ed8ef477eac047a5af5a9f172f9",
    ),
}
EDITORIAL_MATH = {
    "二范数": "er fan shu",
    "施密特正交化": "shi mi te zheng jiao hua",
    "方差齐性": "fang cha qi xing",
    "柯西施瓦茨不等式": "ke xi shi wa ci bu deng shi",
    "泰勒展开": "tai le zhan kai",
    "拉格朗日乘子": "la ge lang ri cheng zi",
    "散度定理": "san du ding li",
}


def installed_words(apk, expected_sha256=REFERENCE_APK):
    """Read only public dictionaries packaged in the pinned QA APK."""
    stock, characters, raw_codes = set(), defaultdict(set), defaultdict(set)
    verify(apk, expected_sha256)
    with ZipFile(apk) as package:
        for name in package.namelist():
            if not name.startswith(ASSETS):
                continue
            if name.endswith(".dict.yaml"):
                with TextIOWrapper(package.open(name), encoding="utf-8-sig") as source:
                    for columns in dictionary_rows(source):
                        word = columns[0]
                        stock.add(word_key(word))
                        if len(columns) < 2:
                            continue
                        notation = columns[1]
                        if name == ASSETS + "cn_dicts/8105.dict.yaml":
                            if len(word) == 1 and re.fullmatch(r"[a-z]+", notation):
                                characters[word].add(notation)
                        elif (2 <= len(word) <= 9 and HAN.fullmatch(word) and
                              re.fullmatch(r"[a-z]+(?: [a-z]+)+", notation)):
                            raw_codes[word].add(notation)
            elif name.endswith(".txt") and re.search(r"/(?:suishen_.*|melt_eng)\.txt$", name):
                with TextIOWrapper(package.open(name), encoding="utf-8-sig") as source:
                    stock.update(word_key(line.split("\t", 1)[0]) for line in source
                                 if "\t" in line and not line.startswith("#"))
    validate = reading_validator(characters)
    phrases = {}
    for word, codes in raw_codes.items():
        valid = {code for code in codes if validate(word, code) == code}
        if len(valid) == 1:
            phrases[word] = next(iter(valid))
    return stock, characters, phrases, validate


def inferred_reading(word, characters, phrases):
    """Cover every ambiguous character with a known phrase pronunciation.

    Each suffix retains the readings for its fewest-piece decompositions.
    Keep a bounded witness set to distinguish unique from conflicting readings.
    """
    paths = {len(word): (0, {""})}
    for start in reversed(range(len(word))):
        best = len(word) + 1
        readings = set()
        for end in range(start + 1, len(word) + 1):
            tail = paths.get(end)
            if tail is None or tail[0] + 1 > best:
                continue
            fragment = word[start:end]
            if len(fragment) > 1:
                pronunciation = phrases.get(fragment)
            elif len(characters[fragment]) == 1:
                pronunciation = next(iter(characters[fragment]))
            else:
                pronunciation = None
            if not pronunciation:
                continue
            if tail[0] + 1 < best:
                best = tail[0] + 1
                readings.clear()
            for suffix in tail[1]:
                readings.add(f"{pronunciation} {suffix}".rstrip())
                if len(readings) >= 2:
                    break
        if readings:
            paths[start] = best, set(sorted(readings)[:2])
    full = paths.get(0)
    return next(iter(full[1])) if full and len(full[1]) == 1 else None


def candidates(path):
    with path.open(encoding="utf-8-sig", newline="") as source:
        rows = DictReader(source)
        if not {"英文名稱", "中國大陸譯名"} <= set(rows.fieldnames or ()):
            raise ValueError(f"Missing expected columns in {path}")
        for row in rows:
            form = row["中國大陸譯名"].strip()
            if row["英文名稱"].strip() and 3 <= len(form) <= 10 and HAN.fullmatch(form):
                yield form


def source_notice(section):
    url, title, _, _ = SOURCES[section]
    return (
        f"# 國家教育研究院 / National Academy for Educational Research, 2015. {title}.\n"
        f"# {url}\n"
        f"# Source data available under {LICENSE}: https://data.gov.tw/license\n"
        "# Suishen Input adapted the Mainland Chinese headwords as Pinyin entries.\n"
    )


def build(apk, data, output, exclusions):
    stock, characters, phrases, validate = installed_words(apk)
    previous = len(stock)
    output.mkdir(parents=True, exist_ok=True)
    statistics = {}
    tables = []
    excluded = set(exclusions.read_text(encoding="utf-8").splitlines()) if exclusions else set()
    unused_exclusions = excluded.copy()
    for section, (source_url, title, filename, checksum) in SOURCES.items():
        path = data / filename
        verify(path, checksum)
        ordered = set(candidates(path))
        if section == "math":
            ordered.update(EDITORIAL_MATH)
        metrics = Counter()
        selected = {}
        for word in sorted(ordered):
            key = word_key(word)
            if key in stock:
                metrics["previously_installed"] += 1
            elif word in excluded:
                unused_exclusions.discard(word)
                metrics["excluded_after_candidate_tests"] += 1
            elif not all(char in characters for char in word):
                metrics["unknown_character"] += 1
            else:
                editorial = EDITORIAL_MATH.get(word) if section == "math" else None
                code = editorial or inferred_reading(word, characters, phrases)
                if not code or validate(word, code) != code:
                    metrics["unresolved_reading"] += 1
                    continue
                selected[word] = code
                stock.add(key)
        name = f"suishen_expansion_science_{section}"
        table = output / f"{name}.dict.yaml"
        header = [
            "# Rime dictionary",
            source_notice(section).rstrip(),
            "---", f"name: {name}", f'version: "{VERSION}"', "sort: by_weight",
            "columns: [text, code, weight]", "...",
        ]
        save(table, "\n".join(header + [f"{word}\t{code}\t1" for word, code in selected.items()]) + "\n")
        tables.append({
            "name": name, "words": len(selected), "sha256": digest(table),
            "source": source_url, "source_title": title, "source_sha256": checksum,
            "license": LICENSE, "weight": 1,
        })
        statistics[section] = dict(metrics, retained=len(selected), eligible_word_forms=len(ordered))
    if unused_exclusions:
        raise ValueError(f"Exclusions not present in the inputs: {sorted(unused_exclusions)}")
    manifest = {
        "version": VERSION, "base_apk_sha256": REFERENCE_APK, "net_new_forms": len(stock) - previous,
        "reviewed_math_entries": EDITORIAL_MATH, "candidate_exclusions": sorted(excluded),
        "processing": statistics, "tables": tables,
    }
    assert manifest["net_new_forms"] == sum(row["words"] for row in tables)
    save(output / "science.json", json.dumps(manifest, ensure_ascii=False, indent=2) + "\n")
    print(json.dumps(statistics, ensure_ascii=False))


if __name__ == "__main__":
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--apk", type=Path, required=True, help="Pinned beta.96 QA APK")
    parser.add_argument("--sources", type=Path, required=True, help="Directory with the listed NAER CSV snapshots")
    parser.add_argument("--output", type=Path, default=HERE / "dictionaries")
    parser.add_argument("--exclusions", type=Path, help="Optional vetted list of candidate-regression exclusions")
    args = parser.parse_args()
    build(args.apk, args.sources, args.output, args.exclusions)
