#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Build separately removable vocabulary batches against the published dictionary."""

import argparse
from collections import defaultdict
from io import TextIOWrapper
import json
from pathlib import Path
import re
import shutil
import unicodedata
from zipfile import ZipFile

from build_dictionary import (
    HAN, THUOCL, THUOCL_TABLES, WANXIANG, WANXIANG_TABLES, cedict_rows, dictionary_rows,
    read_stock, reading_validator, select, thuocl_rows, wanxiang_rows,
)
from prepare import HERE, ICE_ROOT, digest, save, verify


VERSION = "2026-11-30"
DAILY_REVIEW = HERE / "dictionaries/reviewed_daily_phrases.txt"
CEDICT_REVIEW = HERE / "dictionaries/reviewed_cedict_words.txt"
CEDICT_URL = "https://www.mdbg.net/chinese/export/cedict/cedict_1_0_ts_utf-8_mdbg.txt.gz"
CEDICT_SHA256 = "aba81874375dfbb580537dc1e1f19604e90781e26baed33efd9dc5e331b1fe5a"
CASSOTIS = "94532d843ab8621b2ecc4d6e511fd297f34c416b"
CASSOTIS_ROOT = f"https://raw.githubusercontent.com/shenmin/cassotis-lexicon/{CASSOTIS}"
WANXIANG_ROOT = f"https://raw.githubusercontent.com/amzxyz/rime-wanxiang-data/{WANXIANG}"
MIAOB_ROOT = "https://raw.githubusercontent.com/cobola/miaob-dictionary/2c7725a0e89d44648b115d424a959f521b25f8c1"
CASSOTIS_TABLES = {
    "daily": ("manifests/curated_daily_phrases.tsv", "947c1774e180e01e67f964404584b6d1ff2cca3551719f8a5e60c2d11075764b"),
    "names": ("manifests/vertical/people_names.tsv", "dcd3c74b7b13e1f0a178ea0f0f19be888b1f1ebf8fb6e9fbc157ae680e0d740e"),
    "idioms": ("manifests/vertical/idioms_allusions.tsv", "5d172678f8e070e31a725cbaa9f781902a0ad465d38722b5e7eb1ad071958580"),
    "computing": ("manifests/vertical/computing.tsv", "89c6cbce50c367220ef5e5c5ff4d5f5b80e6bf950d88a70b4ca7e7adf11dfb1a"),
    "proper": ("manifests/vertical/proper_nouns.tsv", "c2e5fbef588fd6d9dd719311b6a54a9c2f35a8d146430ec78a0621ccfa88bc6b"),
}
TOPIC_CAPS = {"diming": 7_000, "yixue": 6_500, "yaopin": 3_500, "huaxue": 8_000, "wuzhong": 6_000}
# A small lift for reviewed lists avoids burying exact phrases behind initial-only
# guesses. The broad topic lists keep their lowest weight and learn on selection.
REVIEWED_WEIGHTS = {"names": 100, "computing": 100, "idioms": 200}
MIXED_CHUNK = re.compile(r"[A-Za-z]+|[\u3400-\u9fff]")
MIXED_SCHEMES = {"full": "en_dicts/cn_en.txt", "flypy": "en_dicts/cn_en_flypy.txt"}


def rows(path, skip_imports=False):
    with path.open(encoding="utf-8-sig") as source:
        imported = False
        for line in source:
            if skip_imports and line.startswith("# BEGIN "):
                imported = True
            elif skip_imports and line.startswith("# END "):
                imported = False
            elif not imported and line.strip() and not line.startswith("#"):
                yield line.rstrip("\r\n").split("\t")


def word_key(word):
    return "".join(unicodedata.normalize("NFKC", word).casefold().split())


def reviewed_words(path):
    return {word for line in path.read_text(encoding="utf-8").splitlines()
            if not line.startswith("#") for word in line.split()}


def baseline(ice):
    stock, chars = read_stock(ice)
    public = HERE / "dictionaries"
    manifest = json.loads((public / "index.json").read_text(encoding="utf-8"))
    for table in manifest["tables"]:
        path = public / (table["name"] + ".dict.yaml")
        verify(path, table["sha256"])
        with path.open(encoding="utf-8") as source:
            stock.update(row[0] for row in dictionary_rows(source))
    codes = {scheme: set() for scheme in MIXED_SCHEMES}
    with ZipFile(ice) as archive:
        for name in ("melt_eng.dict.yaml", "en_dicts/en.dict.yaml", "en_dicts/en_ext.dict.yaml"):
            with TextIOWrapper(archive.open(ICE_ROOT + name), encoding="utf-8-sig") as source:
                stock.update(row[0] for row in dictionary_rows(source))
        for scheme, name in MIXED_SCHEMES.items():
            with TextIOWrapper(archive.open(ICE_ROOT + name), encoding="utf-8-sig") as source:
                for line in source:
                    if line.startswith("#") or not line.strip():
                        continue
                    word, code, *_ = line.rstrip("\r\n").split("\t")
                    stock.add(word)
                    codes[scheme].add(code.lower())
        with TextIOWrapper(archive.open(ICE_ROOT + "double_pinyin_flypy.schema.yaml"), encoding="utf-8-sig") as source:
            schema = source.read()
    for word, code, _ in rows(HERE / "keyboard/suishen_mixed.txt"):
        stock.add(word)
        codes["full"].add(code.lower())
    return {word_key(word) for word in stock}, chars, codes, schema


def split_reading(word, raw, chars):
    """Recover word-level syllables from the curator's compact Pinyin."""
    code = raw.lower().replace(" ", "").replace("'", "").replace("ü", "v")
    paths = {0: [()]}
    for char in word:
        advanced = defaultdict(list)
        for start, readings in paths.items():
            for syllable in sorted(chars[char]):
                if code.startswith(syllable, start):
                    group = advanced[start + len(syllable)]
                    group.extend((path + (syllable,) for path in readings[:2]))
                    del group[2:]
        paths = advanced
    final = paths.get(len(code), [])
    return " ".join(final[0]) if len(final) == 1 else None


def unambiguous(candidates):
    readings = defaultdict(dict)
    for word, code, weight in candidates:
        readings[word][code] = max(readings[word].get(code, 0), weight)
    return {word: next(iter(variants.items())) for word, variants in readings.items() if len(variants) == 1}


def xiaohe_algebra(schema):
    # Apply Rime Ice's pinned primary spelling rules, excluding alternate derivations.
    rules = re.findall(r"(?m)^    - (erase|xform|xlit)/([^/]+)/([^/\n]*)/?(?:\s+#.*)?$",
                       schema.partition("\nspeller:")[2])
    if not rules or rules[-1][0] != "xlit":
        raise ValueError("Missing Xiaohe spelling algebra")
    operations = []
    for kind, pattern, replacement in rules:
        if kind == "xlit":
            operations.append(str.maketrans(pattern, replacement))
        else:
            replacement = re.sub(r"\$(\d+)", lambda match: r"\g<" + match[1] + ">", replacement)
            operations.append((re.compile(pattern), replacement))

    def encode(syllable):
        for rule in operations:
            if isinstance(rule, dict):
                syllable = syllable.translate(rule)
            else:
                pattern, replacement = rule
                syllable = pattern.sub(replacement, syllable)
        return syllable if re.fullmatch("[a-z]{2}", syllable) else None

    return encode


def build_mixed(path, stock, occupied, validate, to_xiaohe, chars):
    outputs = {scheme: [] for scheme in MIXED_SCHEMES}
    with path.open(encoding="utf-8-sig") as source:
        for row in dictionary_rows(source):
            word, notation = row[:2]
            key = word_key(word)
            chunks = MIXED_CHUNK.findall(word)
            latin = [chunk for chunk in chunks if chunk.isascii()]
            parts = notation.split("'")
            if (key in stock or "".join(chunks) != word or len(latin) != 1 or
                    len(latin[0]) < 2 or len(chunks) < 3 or len(chunks) != len(parts)):
                continue
            full, double = [], []
            for char, raw in zip(chunks, parts):
                if char.isascii():
                    code = short = char if char.lower() == raw.lower() else None
                else:
                    code = validate(char, raw) if char in chars else None
                    short = to_xiaohe(code) if code else None
                if not code or not short:
                    break
                full.append(code)
                double.append(short)
            else:
                codes = {"full": "".join(full), "flypy": "".join(double)}
                if any(code.lower() in occupied[scheme] for scheme, code in codes.items()):
                    continue
                for scheme, code in codes.items():
                    occupied[scheme].add(code.lower())
                    outputs[scheme].append((word, code))
                stock.add(key)
    return outputs


def build(args):
    stock, chars, occupied, schema = baseline(args.rime_ice)
    baseline_size = len(stock)
    validate = reading_validator(chars)
    inputs = {
        "previous_index.json": {
            "sha256": digest(HERE / "dictionaries/index.json"), "version": "2026-11-28",
        },
        "rime-ice.zip": {"sha256": digest(args.rime_ice)},
        DAILY_REVIEW.name: {"sha256": digest(DAILY_REVIEW)},
        CEDICT_REVIEW.name: {"sha256": digest(CEDICT_REVIEW)},
    }
    tables = []

    def pin(path, sha256, url):
        verify(path, sha256)
        inputs[path.name] = {"sha256": sha256, "source": url}
        return path

    def include(word):
        return HAN.fullmatch(word) and word_key(word) not in stock and all(char in chars for char in word)

    def emit(batch, origin, category, selected):
        if not selected:
            raise ValueError(f"No eligible terms in {batch}")
        name = f"suishen_expansion_{batch}"
        path = args.output / (name + ".dict.yaml")
        weight = REVIEWED_WEIGHTS.get(category, 1)
        heading = ["# Rime dictionary", f"# Source: {origin}. See licenses/suishen-dictionary/SOURCES.md.",
                   "---", f"name: {name}", f'version: "{VERSION}"', "sort: by_weight",
                   "columns: [text, code, weight]", "..."]
        save(path, "\n".join(heading + [f"{word}\t{code}\t{weight}" for word, code in selected]) + "\n")
        tables.append({"name": name, "sha256": digest(path), "words": len(selected),
                       "source": origin, "category": category, "weight": weight})
        stock.update(word_key(word) for word, _ in selected)

    daily_phrases = reviewed_words(DAILY_REVIEW)
    curated = {}
    for name, (source, sha256) in CASSOTIS_TABLES.items():
        path = pin(args.inputs / f"cassotis-{name}.tsv", sha256, f"{CASSOTIS_ROOT}/{source}")
        minimum_score = .55 if name == "idioms" else .65
        curated[name] = [
            (row[0], float(row[2]), row[3] if len(row) >= 4 else "")
            for row in rows(path, skip_imports=True)
            if len(row) >= 3 and include(row[0]) and float(row[2]) >= minimum_score
            and (name != "idioms" or 4 <= len(row[0]) <= 8)
            and (name != "daily" or row[0] in daily_phrases)
        ]
    _, _, minimum, sha256 = THUOCL_TABLES["lishimingren"]
    historical = pin(args.thuocl / "lishimingren.txt", sha256,
                     f"https://raw.githubusercontent.com/thunlp/THUOCL/{THUOCL}/data/THUOCL_lishimingren.txt")
    named = list(thuocl_rows(historical, include, minimum))
    idioms = pin(args.inputs / "miaob-idioms.json",
                 "92dbbad6a7741cb295e3b5cb09e4b8f588818abe4e2c51b728aaddb0709f9da6",
                 f"{MIAOB_ROOT}/idiom-dict.json")
    fixed_phrases = {word for word in json.loads(idioms.read_text(encoding="utf-8"))
                     if 4 <= len(word) <= 8 and include(word)}
    needed = {word for word, _ in named}
    needed.update(word for group in curated.values() for word, _, notation in group if not notation)
    needed.update(fixed_phrases)
    base = pin(args.inputs / "wanxiang-base.pinned.yaml",
               "6623a4828c417d76590b203f1ecb338f8a4b88632ede897fb1da4a78e3923893",
               f"{WANXIANG_ROOT}/dicts/jichu.dict.yaml")
    corroborated = unambiguous(wanxiang_rows(base, needed.__contains__, validate))

    def annotation(word):
        if word in corroborated:
            return corroborated[word][0]
        if all(len(chars[char]) == 1 for char in word):
            return " ".join(next(iter(chars[char])) for char in word)
        return None

    for name in ("names", "idioms", "computing", "proper", "daily"):
        verified = []
        for word, score, notation in curated[name]:
            code = split_reading(word, notation, chars) if notation else annotation(word)
            if code and include(word):
                verified.append((word, code, score))
        if name == "daily" and daily_phrases != {word for word, _, _ in verified}:
            missing = daily_phrases - {word for word, _, _ in verified}
            raise ValueError(f"Reviewed phrases do not match the pinned sources: {sorted(missing)}")
        emit(f"cassotis_{name}", "Cassotis Lexicon", name, select(verified, set(), len(verified)))
    verified = [(word, code, freq) for word, freq in named if include(word) and (code := annotation(word))]
    emit("thuocl_names", "THUOCL", "historical_names", select(verified, set(), 900))
    matched = ((word, *corroborated[word]) for word in fixed_phrases if word in corroborated and include(word))
    emit("miaob_idioms", "Miaob Dictionary", "idioms", select(matched, set(), 1_200))
    for name, cap in TOPIC_CAPS.items():
        category, _, sha256 = WANXIANG_TABLES[name]
        filename = name + ".dict.yaml"
        topic = pin(args.wanxiang / filename, sha256, f"{WANXIANG_ROOT}/dicts/{filename}")
        eligible = unambiguous(wanxiang_rows(topic, include, validate))
        candidates = ((word, code, weight) for word, (code, weight) in eligible.items())
        if name == "diming":
            candidates = ((word, code, (word.endswith(("市", "县", "区", "州", "旗")), weight))
                          for word, code, weight in candidates)
        emit(f"wanxiang_{name}", "Wanxiang Pinyin", category, select(candidates, set(), cap))

    recent = pin(args.cedict, CEDICT_SHA256, CEDICT_URL)
    reviewed = reviewed_words(CEDICT_REVIEW)
    verified = unambiguous(
        (word, code, int(idiom))
        for word, code, idiom in cedict_rows(recent, reviewed.__contains__, validate)
        if include(word)
    )
    if reviewed != verified.keys():
        raise ValueError(f"Reviewed CC-CEDICT words do not match the pinned source: {sorted(reviewed - verified.keys())}")
    emit("cedict_recent", "CC-CEDICT contributors and MDBG (CC BY-SA 4.0)", "words_and_phrases",
         [(word, code) for word, (code, _) in sorted(verified.items())])

    mix = pin(args.inputs / "wanxiang-mixed.pinned.yaml",
              "7985fcbb897da478c0a5836be464a0ec411bc5181ef6858df0876016de6e69cd",
              f"{WANXIANG_ROOT}/dicts/mixed.dict.yaml")
    mixed = build_mixed(mix, stock, occupied, validate, xiaohe_algebra(schema), chars)
    specs = {}
    for scheme, entries in mixed.items():
        filename = f"suishen_expansion_mixed_{scheme}.txt"
        path = args.output / filename
        heading = ["# Rime table", "# coding: utf-8", f"#@/db_name\t{filename}", "#@/db_type\ttabledb",
                   "# Wanxiang Pinyin contributors, CC BY 4.0. See licenses/suishen-dictionary/SOURCES.md."]
        entries_with_aliases = [
            f"{word}\t{alias}\t1" for word, code in sorted(entries)
            for alias in sorted({code, code.lower()})
        ]
        save(path, "\n".join(heading + entries_with_aliases) + "\n")
        specs[scheme] = {"file": filename, "sha256": digest(path), "words": len(entries)}
    added = len(stock) - baseline_size
    if added != sum(table["words"] for table in tables) + len(mixed["full"]) or added < 30_000:
        raise ValueError(f"Expected at least 30,000 distinct new forms, found {added}")
    license_file = pin(args.inputs / "cassotis-LICENSE.txt",
                       "28a9529c7d0bb4dc51f4bf5c116a3d16ef247a052f7591466768ddf563fd1cf5",
                       f"{CASSOTIS_ROOT}/LICENSE")
    pin(args.inputs / "miaob-LICENSE.txt", digest(license_file), f"{MIAOB_ROOT}/LICENSE")
    shutil.copyfile(license_file, args.output / "Cassotis-CC-BY-SA-4.0.txt")
    report = {"version": VERSION, "previous_distinct_forms": baseline_size, "net_new_forms": added,
              "inputs": inputs, "tables": tables, "mixed": specs}
    save(args.output / "expansion.json", json.dumps(report, indent=2, sort_keys=True) + "\n")
    print(json.dumps({"net_new_forms": added, "tables": tables, "mixed": specs}, indent=2))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for flag in ("rime-ice", "inputs", "wanxiang", "thuocl"):
        parser.add_argument(f"--{flag}", type=Path, required=True)
    parser.add_argument("--cedict", type=Path, required=True, help="CC-CEDICT snapshot from 2026-11-30")
    parser.add_argument("--output", type=Path, default=HERE / "dictionaries")
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    build(args)
