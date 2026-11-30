#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Generate full-spelling lookup tables from verified Wanxiang source snapshots."""

from argparse import ArgumentParser
from collections import Counter, defaultdict
from hashlib import sha256
from io import TextIOWrapper
import json
from pathlib import Path
import re
from zipfile import ZipFile

from build_dictionary import WANXIANG, WANXIANG_TABLES, dictionary_rows, reading_validator, wanxiang_rows
from expand_dictionary import word_key, xiaohe_algebra
from prepare import digest, save, verify


BASE_REVISION = "92b32292f36285a8ddf98efcfb8b371fddc0b225"
BASE_SHA256 = "f135f743e26f5fc1bba788eae89de0137ccfdbdb4aaebb6579d7c71f77745cf2"
RIME = "assets/rime/"
NAME = "suishen_exact_words"
TOPICS = {
    "diming": ("places", 640, ("自治州", "街道", "苏木", "群岛", "水库", "山脉", "乡", "镇", "村")),
    "wuzhong": ("species", 640, ("鳅", "鲤", "鲷", "鳗", "鳟", "蕨", "蝶", "鸢", "鸥", "鹦鹉", "杜鹃", "睡莲")),
}
EXTENSION_TOPICS = {
    "diming": (
        "transport_and_places", 720,
        ("车站", "客运站", "轨道站", "停车场", "服务区", "渡口", "码头", "港口", "半岛", "河口", "峡谷",
         "海湾", "古镇", "飞机场", "高铁站", "公园", "植物园", "体育馆", "博物馆", "水族馆", "步行街", "林场", "湿地"),
    ),
    "wuzhong": (
        "plants_and_trees", 320,
        ("茉莉", "枫", "桦", "芍药", "玉兰", "木兰", "栎", "蔷薇", "山茶", "杜鹃", "百合", "牡丹",
         "松", "柏", "榆", "杨", "榕", "榉", "槭", "棠", "桑", "柳", "油茶", "栀子", "茶藨子", "茶花", "兰",
         "乌桕", "樟", "柿", "悬铃木", "椴", "槐", "桧", "木槿", "忍冬", "黄栌", "凤凰木", "乌木"),
    ),
}


def stock_dictionary(archive):
    stock = set()
    readings = defaultdict(set)
    for name in archive.namelist():
        if not name.startswith(RIME) or not name.endswith(".dict.yaml"):
            continue
        with TextIOWrapper(archive.open(name), encoding="utf-8-sig") as stream:
            for row in dictionary_rows(stream):
                stock.add(word_key(row[0]))
                if name == RIME + "cn_dicts/8105.dict.yaml" and len(row) > 1:
                    text, code = row[:2]
                    if len(text) == 1 and re.fullmatch("[a-z]+", code):
                        readings[text].add(code)
    for name in archive.namelist():
        if name.startswith(RIME + NAME + "_") and name.endswith(".txt"):
            for row in archive.read(name).decode("utf-8").splitlines():
                if row and not row.startswith("#"):
                    stock.add(word_key(row.split("\t")[0]))
    return stock, readings


def words(paths, rules, stock, readings):
    validator = reading_validator(readings)
    readings_by_word = defaultdict(set)
    by_category = {}
    for label, path in paths.items():
        category, cap, eligible = rules[label]

        def include(word):
            return (3 <= len(word) <= 8 and word_key(word) not in stock and
                    all(char in readings for char in word) and eligible(word))

        rows = {}
        for word, reading, weight in wanxiang_rows(path, include, validator):
            if weight:
                readings_by_word[word].add(reading)
                rows[word, reading] = max(weight, rows.get((word, reading), 0))
        by_category[category] = cap, rows
    return by_category, readings_by_word


def existing_catalog(archive):
    notice = archive.read("assets/licenses/suishen-dictionary/exact-words.json")
    manifest = json.loads(notice)
    tables = {}
    for scheme in ("full", "flypy"):
        name = f"{NAME}_{scheme}.txt"
        contents = archive.read(RIME + name)
        spec = manifest["tables"][scheme]
        if spec != {"file": name, "sha256": sha256(contents).hexdigest()}:
            raise ValueError(f"Existing exact lookup table failed verification: {name}")
        rows = [line.split("\t") for line in contents.decode("utf-8").splitlines()
                if line and not line.startswith("#")]
        tables[scheme] = {word: code for word, code, weight in rows}
        if (not all(weight == "1" for _, _, weight in rows)
                or len(rows) != len(tables[scheme]) or len({code for _, code, _ in rows}) != len(rows)):
            raise ValueError(f"Invalid existing exact lookup rows: {name}")
    total = manifest["net_new_forms"]
    if (tables["full"].keys() != tables["flypy"].keys() or len(tables["full"]) != total
            or sum(manifest["counts"].values()) != total):
        raise ValueError("Existing exact lookup table totals do not agree")
    return tables, Counter(manifest["counts"]), sha256(notice).hexdigest()


def generate(args):
    initial = {"full": {}, "flypy": {}}
    prior_counts = Counter()
    prior_manifest_sha256 = None
    with ZipFile(args.prior_apk) as archive:
        stock, readings = stock_dictionary(archive)
        double = xiaohe_algebra(archive.read(RIME + "double_pinyin_flypy.schema.yaml").decode("utf-8"))
        if args.extend_existing:
            initial, prior_counts, prior_manifest_sha256 = existing_catalog(archive)

    paths = {"jichu": args.wanxiang_base}
    specs = {"jichu": (BASE_REVISION, BASE_SHA256)}
    reviewed = {
        word for line in args.reviewed.read_text(encoding="utf-8").splitlines()
        if not line.startswith("#") for word in line.split()
    }
    rules = {"jichu": ("reviewed", len(reviewed), reviewed.__contains__)}
    exclusions = {}
    if args.exclusions:
        exclusions = json.loads(args.exclusions.read_text(encoding="utf-8"))
        if not isinstance(exclusions, dict) or not all(isinstance(reason, str) and reason for reason in exclusions.values()):
            raise ValueError("Exclusions must map words to reasons")
    topics = EXTENSION_TOPICS if args.extend_existing else TOPICS
    for label, (category, cap, suffixes) in topics.items():
        paths[label] = args.topics / f"{label}.dict.yaml"
        specs[label] = WANXIANG, WANXIANG_TABLES[label][2]
        rules[label] = (category, cap,
                        lambda word, suffixes=suffixes: len(word) >= 4 and word.endswith(suffixes))
    for label, path in paths.items():
        verify(path, specs[label][1])

    by_category, unique = words(paths, rules, stock, readings)
    counts = Counter()
    picked = {}
    occupied = {scheme: set(rows.values()) for scheme, rows in initial.items()}
    for category, (cap, candidates) in by_category.items():
        for word, reading in sorted(candidates, key=lambda row: (-candidates[row], row[0], row[1])):
            if counts[category] == cap:
                break
            if word_key(word) in picked or len(unique[word]) != 1:
                continue
            parts = reading.split()
            syllables = [double(part) for part in parts]
            if any(part is None for part in syllables):
                continue
            codes = {"full": "".join(parts), "flypy": "".join(syllables)}
            if any(len(code) < 6 or code in occupied[scheme] for scheme, code in codes.items()):
                continue
            for scheme, code in codes.items():
                occupied[scheme].add(code)
            picked[word_key(word)] = word, reading, category, codes
            counts[category] += 1
    selected = {row[0] for row in picked.values()}
    if exclusions.keys() - selected:
        raise ValueError("An exclusion did not match a selected word")
    for word in exclusions:
        _, _, category, _ = picked.pop(word_key(word))
        counts[category] -= 1
    if not picked:
        raise ValueError("Exact lookup table is empty")

    args.output.mkdir(parents=True, exist_ok=True)
    source = {}
    for label, (revision, checksum) in specs.items():
        source[label] = {
            "source": f"https://github.com/amzxyz/rime-wanxiang-data/blob/{revision}/dicts/{label}.dict.yaml",
            "sha256": checksum,
            "license": "CC BY 4.0",
        }
    tables = {}
    for scheme in occupied:
        filename = f"{NAME}_{scheme}.txt"
        header = [
            "# Rime table",
            "# coding: utf-8",
            "# Wanxiang Pinyin contributors. Adapted under CC BY 4.0.",
        ]
        entries = [(code, word) for word, code in initial[scheme].items()]
        entries.extend((codes[scheme], word) for word, _, _, codes in picked.values())
        table = sorted(entries)
        rows = [f"{word}\t{code}\t1" for code, word in table]
        save(args.output / filename, "\n".join(header + rows) + "\n")
        tables[scheme] = {"file": filename, "sha256": digest(args.output / filename)}
    inventory = [{"word": word, "reading": reading, "category": category}
                 for word, reading, category, _ in sorted(picked.values())]
    manifest = {
        "source": source,
        "baseline_apk_sha256": digest(args.prior_apk),
        "reviewed_words_sha256": digest(args.reviewed),
        "counts": prior_counts + counts,
        "net_new_forms": len(initial["full"]) + len(picked),
        "tables": tables,
        "exclusions": exclusions,
    }
    if prior_manifest_sha256:
        manifest["extension"] = {
            "prior_manifest_sha256": prior_manifest_sha256, "counts": counts, "net_new_forms": len(picked),
        }
    save(args.output / "exact-words.json", json.dumps(manifest, ensure_ascii=False, indent=2) + "\n")
    return inventory


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--prior-apk", type=Path, required=True)
    parser.add_argument("--wanxiang-base", type=Path, required=True)
    parser.add_argument("--topics", type=Path, required=True)
    parser.add_argument("--reviewed", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--exclusions", type=Path)
    parser.add_argument("--inventory", type=Path)
    parser.add_argument("--extend-existing", action="store_true",
                        help="Keep the verified APK catalog and fill only unused full Pinyin and Xiaohe codes")
    args = parser.parse_args()
    inventory = generate(args)
    if args.inventory:
        save(args.inventory, json.dumps(inventory, ensure_ascii=False, indent=2) + "\n")
    print(f"{len(inventory)} new word forms")


if __name__ == "__main__":
    main()
