#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Build the second pass of Wanxiang topic dictionaries against the full bundled lexicon."""

from argparse import ArgumentParser
from collections import defaultdict
from hashlib import sha256
import json
from pathlib import Path

from build_dictionary import HAN, WANXIANG_TABLES, dictionary_rows, reading_validator, wanxiang_rows
from expand_dictionary import WANXIANG_ROOT, baseline, word_key
from prepare import HERE, digest, save, verify


VERSION = "2026-12-01"
TOPICS = {"diming": 7_800, "yixue": 3_500, "yaopin": 3_000, "huaxue": 4_200, "wuzhong": 5_000}
PREFERRED_ENDINGS = {
    "diming": ("站", "港", "机场", "省", "市", "县", "区", "州", "旗", "镇", "乡", "街道", "社区", "村"),
    "yixue": ("病", "症", "征", "炎", "癌", "损伤", "术", "障碍", "肿瘤", "感染"),
    "yaopin": ("片", "胶囊", "颗粒", "注射液", "口服液", "糖浆", "软膏", "喷雾剂", "滴眼液", "合剂"),
}
PHARMACOPOEIA = "https://www.nmpa.gov.cn/directory/web/nmpa/images/1742899061887079524.pdf"
VERIFIED_MEDICINES = {
    "加味逍遥口服液": PHARMACOPOEIA,
    "加味逍遥丸": PHARMACOPOEIA,
    "奥沙普秦分散片": "https://amr.hainan.gov.cn/himpa/ztzl/fzy/201712/t20171208_1591613.html",
}
OFFICIAL_MEDICINE_ADDITIONS = {
    "大黄䗪虫胶囊": ("da huang zhe chong jiao nang", "https://ylbz.tj.gov.cn/xwzx/tzgg/202412/W020241217555076485828.pdf"),
    "大黄蛰虫胶囊": ("da huang zhe chong jiao nang", "https://ylbz.tj.gov.cn/xwzx/tzgg/202509/W020250930623799595211.pdf"),
}
CHEMISTRY_EXCLUSIONS = {
    "柠檬酸铜水": "https://store.sangon.com/productImage/SDS/A500338/A500338_ZH_S.pdf",
}


def installed_vocabulary(ice):
    words, chars, _, _ = baseline(ice)
    folder = HERE / "dictionaries"
    index = folder / "expansion.json"
    expansion = json.loads(index.read_bytes())
    for table in expansion["tables"]:
        path = folder / f"{table['name']}.dict.yaml"
        verify(path, table["sha256"])
        with path.open(encoding="utf-8") as stream:
            words.update(word_key(row[0]) for row in dictionary_rows(stream))
    return words, chars


def source_order(name, item):
    word, _, frequency = item
    priority = word.endswith(PREFERRED_ENDINGS.get(name, ()))
    tie = sha256(f"{VERSION}:{name}:{word}".encode()).digest()
    return priority, frequency, -len(word), tie


def medicine_homophones(rows):
    patterns = defaultdict(set)
    for word, code, frequency in rows:
        if frequency <= 0:
            continue
        word = word_key(word)
        for index in range(len(word)):
            remaining = word[:index] + word[index + 1:]
            patterns[code, index, remaining].add(word)
    return {word for forms in patterns.values() if len(forms) > 1 for word in forms}


def build(ice, sources, output):
    words, chars = installed_vocabulary(ice)
    previous = len(words)
    validate = reading_validator(chars)

    def valid_form(word):
        return 3 <= len(word) <= 10 and HAN.fullmatch(word) and all(c in chars for c in word)

    readings = defaultdict(set)
    data = {}
    manifest = {
        "version": VERSION, "previous_distinct_forms": previous, "tables": [],
        "chemistry_review": {"excluded_name_fragments": CHEMISTRY_EXCLUSIONS},
        "input_sha256": {
            "rime-ice.zip": digest(ice),
            "index.json": digest(HERE / "dictionaries/index.json"),
            "expansion.json": digest(HERE / "dictionaries/expansion.json"),
        },
    }
    medicines_held = set()
    for name in TOPICS:
        _, _, checksum = WANXIANG_TABLES[name]
        filename = f"{name}.dict.yaml"
        path = sources / filename
        verify(path, checksum)
        candidates = defaultdict(int)
        rows = wanxiang_rows(path, valid_form, validate)
        if name == "yaopin":
            rows = list(rows)
            flagged = medicine_homophones(rows)
            verified = {word: source for word, source in VERIFIED_MEDICINES.items() if word in flagged}
            medicines_held = flagged - verified.keys()
            manifest["medicine_review"] = {
                "rule": "Same full Pinyin and one character differs in the source medicine table",
                "forms_held_in_source": len(medicines_held),
                "verified_spellings": verified,
            }
        for word, pinyin, weight in rows:
            if word_key(word) in words:
                continue
            candidates[word, pinyin] = max(candidates[word, pinyin], weight)
            readings[word_key(word)].add(pinyin)
        data[name] = [(word, pinyin, weight) for (word, pinyin), weight in candidates.items() if weight > 0]
        manifest["input_sha256"][filename] = checksum

    output.mkdir(parents=True, exist_ok=True)
    for name, cap in TOPICS.items():
        chosen = []
        for word, code, _ in sorted(data[name], key=lambda item: source_order(name, item), reverse=True):
            key = word_key(word)
            if key in words or key in medicines_held or key in CHEMISTRY_EXCLUSIONS or len(readings[key]) != 1:
                continue
            chosen.append((word, code))
            words.add(key)
            if len(chosen) == cap:
                break
        if len(chosen) != cap:
            raise ValueError(f"{name}: wanted {cap} checked forms, found {len(chosen)}")
        if name == "yaopin":
            for word, (code, _) in OFFICIAL_MEDICINE_ADDITIONS.items():
                key = word_key(word)
                if key in words or not valid_form(word) or validate(word, code) != code:
                    raise ValueError(f"Invalid official medicine entry: {word}")
                chosen.append((word, code))
                words.add(key)
            manifest["medicine_review"]["official_additions"] = {
                word: {"reading": code, "source": source}
                for word, (code, source) in OFFICIAL_MEDICINE_ADDITIONS.items()
            }

        table = f"suishen_expansion_topics_{name}"
        path = output / f"{table}.dict.yaml"
        header = ["# Rime dictionary", "# Wanxiang Pinyin contributors. Adapted under CC BY 4.0.",
                  "# Source and license: assets/licenses/suishen-dictionary/SOURCES.md.",
                  "---", f"name: {table}", f'version: "{VERSION}"', "sort: by_weight",
                  "columns: [text, code, weight]", "..."]
        save(path, "\n".join(header + [f"{word}\t{code}\t1" for word, code in sorted(chosen)]) + "\n")
        category, _, checksum = WANXIANG_TABLES[name]
        manifest["tables"].append({"name": table, "words": len(chosen), "sha256": digest(path), "category": category,
                                   "source": f"{WANXIANG_ROOT}/dicts/{name}.dict.yaml", "source_sha256": checksum,
                                   "license": "CC BY 4.0", "weight": 1})
    manifest["net_new_forms"] = len(words) - previous
    if manifest["net_new_forms"] != sum(TOPICS.values()) + len(OFFICIAL_MEDICINE_ADDITIONS):
        raise ValueError("Topic count differs from net new normalized forms")
    save(output / "topics.json", json.dumps(manifest, ensure_ascii=False, indent=2) + "\n")
    print(json.dumps({"net_new_forms": manifest["net_new_forms"],
                      "categories": {row["category"]: row["words"] for row in manifest["tables"]}}))


if __name__ == "__main__":
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--rime-ice", type=Path, required=True)
    parser.add_argument("--wanxiang", type=Path, required=True)
    parser.add_argument("--output", type=Path, default=HERE / "dictionaries")
    args = parser.parse_args()
    build(args.rime_ice, args.wanxiang, args.output)
