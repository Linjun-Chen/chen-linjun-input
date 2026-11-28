#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Rebuild the bundled Chinese dictionaries from public source snapshots."""

import argparse
from collections import defaultdict
import gzip
from io import TextIOWrapper
import json
from pathlib import Path
import re
import shutil
import unicodedata
from zipfile import ZipFile

from prepare import HERE, ICE_REVISION, ICE_ROOT, UPSTREAM, digest, save, verify


WANXIANG = "264df876c77ebafd59949bc5aa9b516f4a66543b"
WANXIANG_BASE = "6ab77371f1ba72154e74645965e53a287ce3cb39"
THUOCL = "a30ce79d895d01ab5132a5c74c29703ff7efb4cc"
VERSION = "2026-11-28"
HAN = re.compile(r"[\u3400-\u9fff\U00020000-\U000323af]{2,16}")
CEDICT_LINE = re.compile(r"\S+ (\S+) \[([^]]+)\] /(.*)/")
REDIRECT = re.compile(r"^(?:(?:archaic|old|erroneous) )?variant of\b|^see\b|^used in\b", re.I)
IDIOM = re.compile(r"\((?:idiom|saying|proverb)\)", re.I)
RARE = re.compile(r"\((?:archaic|obsolete|dialect|Cantonese|Taiwanese)\)", re.I)
TONES = str.maketrans("üǖǘǚǜ", "vvvvv")
PLACE_SUFFIX = ("省", "市", "县", "区", "镇", "街道", "乡", "村", "社区", "群岛", "水库", "山脉")

# Each cap applies to new word forms after filtering against the complete installed base.
WANXIANG_TABLES = {
    "mingren": ("public_figures", 13_000, "e5bc0651d2f16e5d5d675366f074cfc09069985180970764f1411f09dacd9b5f"),
    "yiren": ("performers", 8_000, "877d5c7c143de34c3c09cbd044eb9fa90303bb5ede43cb5ddabdbafda2653e75"),
    "diming": ("places", 22_000, "0f4a7ec6e9fd715431b0ecd8531d4ffb527e35aaf6c897fceaaeae6daf34997c"),
    "yixue": ("medicine", 8_000, "4a604c55811cd4f5adbccd6f21034f2fa194ba838e58e4eae7af0323c7d1ef79"),
    "yaopin": ("medicines", 6_000, "29cdecad239896a78287275a49e2bef9dc1ff10b6e63f93b4cf98bbea045c6e5"),
    "huaxue": ("chemistry", 7_500, "f460c245698c6ab0313806d42320f46a9dee1873e53e602270ce2abf46241c25"),
    "wuzhong": ("species", 8_500, "80e525cf9c970c84daef888408543bf5572355f26f6f4ea153e678269f71d552"),
}
THUOCL_TABLES = {
    "chengyu": ("idioms", 1_600, 1, "c339d5d6e37d4f8ecdcb82f2a02b7fdfc66796f0a5215155f2aff8a77e89a7eb"),
    "IT": ("technology", 2_500, 10, "e8cd42c9f5559735fa3bfb91515cbe051f991efd4a803038a1d5c0da85af3526"),
    "caijing": ("finance", 800, 3, "68e63d2009e59c6f388eeaa789d19b6a681657de3e8e56cc3479b21cd8548542"),
    "law": ("law", 1_200, 3, "8ef1a5f41052ac95dedde88b167c5031a43b3e0211bf128b6125736cc76ef7b2"),
    "car": ("automotive", 700, 3, "58ffd756b89e8574852bc72c254276a1d7fa8821342eb3cbf3be73ca33ab921c"),
    "food": ("food", 1_200, 3, "084caa96ad4f976720003e9420097ba7cb5ddbb17f9f8c8f76bc4b8e0cc777fd"),
    "medical": ("medicine", 2_300, 3, "a01f39f1677af0b6a620bbc68bf293e8e436f06248b74adb625cd61d9ad7bbcd"),
    "lishimingren": ("historical_names", 1_800, 3, "d0e5094016e6db8c55d363dc022f48f7b1753cf6d07e216f63cf522ce8e53605"),
}


def dictionary_rows(lines):
    for line in lines:
        if line.strip() == "...":
            break
    else:
        raise ValueError("Missing Rime dictionary header")
    for line in lines:
        line = line.rstrip("\r\n")
        if line and not line.startswith("#"):
            yield line.split("\t")


def read_stock(ice):
    stock = set()
    readings = defaultdict(set)
    verify(ice, UPSTREAM["rime-ice"])
    with ZipFile(ice) as archive:
        def read(name):
            return TextIOWrapper(archive.open(ICE_ROOT + name + ".dict.yaml"), encoding="utf-8-sig")

        with read("rime_ice") as source:
            base = source.read()
        imports = re.findall(r"(?m)^  - (cn_dicts/[^\s#]+)", base)
        stock.update(row[0] for row in dictionary_rows(iter(base.splitlines())))
        for name in imports:
            with read(name) as source:
                for row in dictionary_rows(source):
                    stock.add(row[0])
                    if name == "cn_dicts/8105" and len(row) >= 2 and len(row[0]) == 1 and re.fullmatch("[a-z]+", row[1]):
                        readings[row[0]].add(row[1])
    with (HERE / "keyboard/suishen_collocations.dict.yaml").open(encoding="utf-8") as source:
        stock.update(row[0] for row in dictionary_rows(source))
    return stock, readings


def reading_validator(readings):
    syllables = set().union(*readings.values())

    def validate(word, notation):
        notation = notation.lower().replace("u:", "v").translate(TONES)
        notation = "".join(
            char for char in unicodedata.normalize("NFD", notation) if not unicodedata.combining(char)
        )
        parts = [re.sub(r"[0-5]$", "", piece) for piece in notation.split()]
        parts = [re.sub(r"^([jqxy])v", r"\1u", piece) for piece in parts]
        if len(parts) != len(word) or not all(part in syllables for part in parts):
            return None
        if any(char in readings and part not in readings[char] for char, part in zip(word, parts)):
            return None
        return " ".join(parts)

    return validate


def wanxiang_rows(path, include, validate):
    with path.open(encoding="utf-8-sig") as source:
        for row in dictionary_rows(source):
            if len(row) == 3 and row[2].isdecimal() and include(row[0]):
                word, notation, weight = row
                if code := validate(word, notation):
                    yield word, code, int(weight)


def cedict_rows(path, include, validate):
    with gzip.open(path, "rt", encoding="utf-8-sig") as source:
        for line in source:
            match = CEDICT_LINE.fullmatch(line.rstrip("\r\n"))
            if match is None:
                continue
            word, notation, gloss = match.groups()
            if not include(word) or all(REDIRECT.match(sense) or RARE.search(sense) for sense in gloss.split("/")):
                continue
            if code := validate(word, notation):
                yield word, code, bool(IDIOM.search(gloss))


def thuocl_rows(path, include, minimum):
    with path.open(encoding="utf-8-sig") as source:
        for line in source:
            fields = line.rstrip("\r\n").split("\t")
            if len(fields) == 2:
                word, frequency = map(str.strip, fields)
                if frequency.isdecimal() and int(frequency) >= minimum and include(word):
                    yield word, int(frequency)


def select(rows, stock, cap):
    best = {}
    for word, code, score in rows:
        if word not in stock and (word not in best or (score, code) > best[word]):
            best[word] = (score, code)
    chosen = sorted(best, key=lambda word: (best[word][0], word), reverse=True)[:cap]
    stock.update(chosen)
    return sorted((word, best[word][1]) for word in chosen)


def build(args):
    stock, readings = read_stock(args.rime_ice)
    baseline_size = len(stock)
    validate = reading_validator(readings)
    inputs = {
        "rime-ice.zip": {
            "sha256": UPSTREAM["rime-ice"],
            "source": f"https://github.com/iDvel/rime-ice/tree/{ICE_REVISION}",
        },
    }

    def pin(key, path, sha256, source):
        verify(path, sha256)
        inputs[key] = {"sha256": sha256, "source": source}
        return path

    def include(word):
        return word not in stock and HAN.fullmatch(word) is not None

    cc = list(cedict_rows(pin(
        "cedict.gz", args.cedict, "9cd65ffb82cad0ce6fa014b873ca379d833d24f751c81d5e08b5ececd8716bb5",
        "https://www.mdbg.net/chinese/dictionary?page=cc-cedict",
    ), include, validate))
    thu = {}
    for name, (_, _, minimum, sha256) in THUOCL_TABLES.items():
        raw = pin(f"thuocl/{name}.txt", args.thuocl / f"{name}.txt", sha256,
                  f"https://raw.githubusercontent.com/thunlp/THUOCL/{THUOCL}/data/THUOCL_{name}.txt")
        thu[name] = list(thuocl_rows(raw, include, minimum))

    needed = {word for word, _, _ in cc}
    needed.update(word for rows in thu.values() for word, _ in rows)
    corroborated = defaultdict(dict)
    base = pin(
        "wanxiang-base/jichu.dict.yaml", args.wanxiang_base,
        "03a5b20f5c573471f46076d4a98d518f06e3b21303748c91a70b000e685d5b39",
        f"https://raw.githubusercontent.com/amzxyz/rime-wanxiang/{WANXIANG_BASE}/dicts/jichu.dict.yaml",
    )
    for word, code, weight in wanxiang_rows(base, needed.__contains__, validate):
        corroborated[word][code] = max(corroborated[word].get(code, 0), weight)

    def annotated(rows):
        for word, frequency in rows:
            known = corroborated.get(word, {})
            if len(known) == 1:
                yield word, next(iter(known)), frequency
            elif all(len(readings.get(char, ())) == 1 for char in word):
                yield word, " ".join(next(iter(readings[char])) for char in word), frequency

    tables = {"thuocl": {}, "cedict": {}, "wanxiang": {}}
    for name, (category, cap, _, _) in THUOCL_TABLES.items():
        tables["thuocl"][category] = select(annotated(thu[name]), stock, cap)

    def cc_score(word, code):
        freq = corroborated.get(word, {}).get(code, 0)
        return (freq > 0, len(word) >= 3, freq)

    tables["cedict"]["idioms"] = select(
        ((word, code, cc_score(word, code)) for word, code, idiom in cc if idiom), stock, 4_000
    )

    for name, (category, cap, sha256) in WANXIANG_TABLES.items():
        filename = f"{name}.dict.yaml"
        raw = pin(f"wanxiang/{filename}", args.wanxiang / filename, sha256,
                  f"https://raw.githubusercontent.com/amzxyz/rime-wanxiang-data/{WANXIANG}/dicts/{filename}")
        rows = wanxiang_rows(raw, include, validate)
        if category == "places":
            ranked = ((word, code, (len(word) >= 3 and word.endswith(PLACE_SUFFIX), weight))
                      for word, code, weight in rows)
        elif category in ("public_figures", "performers"):
            ranked = ((word, code, (3 <= len(word) <= 6, weight)) for word, code, weight in rows)
        else:
            ranked = rows
        tables["wanxiang"][category] = select(ranked, stock, cap)

    tables["cedict"]["words_and_phrases"] = select(
        ((word, code, cc_score(word, code)) for word, code, idiom in cc if not idiom), stock, 13_000
    )
    licenses = {
        "thuocl": "THUOCL (MIT), with pronunciation data from Wanxiang (CC BY 4.0) and Rime Ice (GPL-3.0)",
        "wanxiang": "Wanxiang Pinyin contributors, CC BY 4.0",
        "cedict": "CC-CEDICT contributors and MDBG, CC BY-SA 4.0. Adapted from CC-CEDICT.",
    }
    specs = []
    for source, groups in tables.items():
        name = f"suishen_public_{source}"
        version = f'\"{VERSION}\"'
        lines = ["# Rime dictionary", f"# {licenses[source]}", "# Details: licenses/suishen-dictionary/SOURCES.md",
                 "---", f"name: {name}", f"version: {version}", "sort: by_weight",
                 "columns: [text, code, weight]", "..."]
        for group, rows in groups.items():
            lines.append(f"# category: {group}")
            lines.extend(f"{word}\t{code}\t1" for word, code in rows)
        path = args.output / f"{name}.dict.yaml"
        save(path, "\n".join(lines) + "\n")
        specs.append({"name": name, "sha256": digest(path),
                      "categories": {category: len(rows) for category, rows in groups.items()}})

    for key, folder, sha256, source in (
        ("THUOCL-MIT.txt", args.thuocl, "db4b8cca414db4cf487b933d07a0514f77caf44f9f3d392f2bc9d7ba0d511c58",
         f"https://raw.githubusercontent.com/thunlp/THUOCL/{THUOCL}/LICENSE"),
        ("Wanxiang-CC-BY-4.0.txt", args.wanxiang, "9e5f1b3c610b9c2da5c313bf81d577a7d1acec686bdb0384edefa6df0f90cd94",
         f"https://raw.githubusercontent.com/amzxyz/rime-wanxiang-data/{WANXIANG}/LICENSE"),
    ):
        raw = pin(f"licenses/{key}", folder / "LICENSE", sha256, source)
        shutil.copyfile(raw, args.output / key)

    report = {"version": VERSION, "base_distinct_words": baseline_size, "new_distinct_words": len(stock) - baseline_size,
              "inputs": inputs, "tables": specs}
    save(args.output / "index.json", json.dumps(report, indent=2, sort_keys=True) + "\n")
    print(json.dumps({key: report[key] for key in ("new_distinct_words", "tables")}, indent=2))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for arg in ("rime-ice", "cedict", "wanxiang", "wanxiang-base", "thuocl"):
        parser.add_argument(f"--{arg}", type=Path, required=True)
    parser.add_argument("--output", type=Path, default=HERE / "dictionaries")
    build(parser.parse_args())
