#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Generate additional science terms from pinned NAER open glossaries."""

from argparse import ArgumentParser
from collections import Counter, defaultdict
from csv import DictReader
from importlib.metadata import version
import json
from pathlib import Path
from typing import NamedTuple
from unicodedata import normalize
from zipfile import ZipFile

from build_dictionary import HAN
from expand_dictionary import word_key, xiaohe_algebra
from extend_science_dictionary import LICENSE, inferred_reading, installed_words
from prepare import HERE, digest, save, verify


BASE_APK_SHA = "58f3c69fe56a5ebf43191907c7d04237c8d499a09f500404df3cb5dc303cab57"
SNAPSHOT = "2026-12-06"
OPENCC_VERSION = "1.1.9"
MANIFEST_NAME = "science-supplement.json"
MAINLAND = "中國大陸譯名"
CHINESE = "中文名稱"
ENGLISH = "英文名稱"


class Glossary(NamedTuple):
    section: str
    dataset: int
    title: str
    filename: str
    sha256: str
    column: str

    @property
    def url(self):
        return f"https://data.gov.tw/dataset/{self.dataset}"


# Process explicit Mainland forms before deriving any simplified-script forms.
SOURCES = (
    Glossary("math", 15445, "國家教育研究院-數學名詞-兩岸數學學術名詞", "naer-math-cn.csv",
             "3618ae747f4e2fd071a9ca0ee825298d29eada1c347cdb8ffa5110ede3c99352", MAINLAND),
    Glossary("math", 15444, "國家教育研究院-數學名詞-兩岸中小學教科書學術名詞", "naer-math-schools-cn.csv",
             "eb064e1273ae37896b092bc6555aef1c9ee8d1ca5aa108ead27f6ecec3144dc4", MAINLAND),
    Glossary("physics", 15274, "國家教育研究院-兩岸對照名詞-物理學學術名詞", "naer-physics-cn.csv",
             "fabe4c6b2917f2ba8a587b3c1a1e8eae907a6ed8ef477eac047a5af5a9f172f9", MAINLAND),
    Glossary("physics", 15318, "國家教育研究院-物理學名詞-兩岸中小學教科書學術名詞", "naer-physics-schools-cn.csv",
             "267d083919ddb8a005e2eaef2de3dbdfb6007c43f9d56557574999cb9c6430d1", MAINLAND),
    Glossary("physics", 15320, "國家教育研究院-物理學名詞-高中含以下物理學學術名詞", "naer-physics-highschool.csv",
             "f4b3b3f2667c5b5c52df18f2d714881efe0cac570e5447da6a18468783bd1de3", CHINESE),
    Glossary("physics", 15317, "國家教育研究院-物理學學術名詞", "naer-physics-all.csv",
             "deab126282e3ef5cd67274622049198af38f61cdb04a1e617aab850832c2b1c6", CHINESE),
    Glossary("math", 15443, "國家教育研究院-數學學術名詞", "naer-math-all.csv",
             "7d87046b66433e4e9331065473b7b1d3f03cddfab4540e3b2315239ad47e802c", CHINESE),
)


def source_rows(source, root):
    path = root / source.filename
    verify(path, source.sha256)
    with path.open(encoding="utf-8-sig", newline="") as data:
        rows = DictReader(data)
        if not {ENGLISH, source.column} <= set(rows.fieldnames or ()):
            raise ValueError(f"{path} lacks the required glossary columns")
        for row in rows:
            english = " ".join(normalize("NFKC", row[ENGLISH] or "").casefold().split())
            if not english:
                continue
            for element in normalize("NFKC", row[source.column] or "").split(";"):
                form = element.strip()
                if HAN.fullmatch(form):
                    yield english, form
                    continue
                prefix, opening, notation = form.partition("[")
                optional, closing, suffix = notation.partition("]")
                if (opening and closing and len(optional) <= 2 and HAN.fullmatch(prefix)
                        and HAN.fullmatch(optional) and (not suffix or HAN.fullmatch(suffix))):
                    yield english, prefix + optional + suffix
                    yield english, prefix + suffix


def select_words(apk, sources, exclusions, mainland_script, regional_script):
    stock, characters, phrases, validate = installed_words(apk, BASE_APK_SHA)
    with ZipFile(apk) as archive:
        encode = xiaohe_algebra(archive.read("assets/rime/double_pinyin_flypy.schema.yaml").decode("utf-8"))
    named_mainland = defaultdict(set)
    tables = defaultdict(dict)
    statistics = {}
    unused = exclusions.copy()
    for source in SOURCES:
        result = Counter()
        convert = mainland_script if source.column == MAINLAND else regional_script
        for english, raw in sorted(set(source_rows(source, sources))):
            result["source_forms"] += 1
            form = convert(raw)
            if source.column == MAINLAND:
                named_mainland[source.section, english].add(form)
            else:
                mainland = named_mainland[source.section, english]
                if mainland and form not in mainland:
                    result["alternate_with_mainland_form"] += 1
                    continue
            if not 3 <= len(form) <= 10 or not HAN.fullmatch(form):
                result["unsupported_length_or_shape"] += 1
                continue
            key = word_key(form)
            if key in stock:
                result["existing_or_in_batch"] += 1
                continue
            if form in exclusions:
                unused.discard(form)
                result["held_back_after_review"] += 1
                continue
            if any(char not in characters for char in form):
                result["unknown_character"] += 1
                continue
            code = inferred_reading(form, characters, phrases)
            if not code or validate(form, code) != code or not all(encode(part) for part in code.split()):
                result["unresolved_reading"] += 1
                continue
            tables[source.section][form] = code
            stock.add(key)
            result["retained"] += 1
        statistics[str(source.dataset)] = dict(result)
    if unused:
        raise ValueError(f"Exclusions absent from source glossaries: {sorted(unused)}")
    return tables, statistics


def build(apk, sources, output, exclusions_file):
    from opencc import OpenCC
    if version("opencc") != OPENCC_VERSION:
        raise RuntimeError(f"Building this snapshot requires OpenCC {OPENCC_VERSION}")
    exclusions = set()
    if exclusions_file:
        exclusions = set(json.loads(exclusions_file.read_text(encoding="utf-8"))["excluded_from_release"])
    mainland_script = OpenCC("tw2s.json").convert
    regional_script = OpenCC("tw2sp.json").convert
    tables, counts = select_words(apk, sources, exclusions, mainland_script, regional_script)
    output.mkdir(parents=True, exist_ok=True)
    entries = []
    for section, words in sorted(tables.items()):
        name = f"suishen_expansion_academic_{section}"
        table = output / f"{name}.dict.yaml"
        header = ["# Rime dictionary", "# National Academy for Educational Research (國家教育研究院), 2015."]
        for source in SOURCES:
            if source.section == section:
                header.append(f"# {source.title} ({source.url}, snapshot {SNAPSHOT}).")
        header.extend((
            f"# Data released under {LICENSE}: https://data.gov.tw/license",
            "# Suishen Input derives simplified-script headwords and Pinyin from the open data.",
            f"# Script conversion uses OpenCC {OPENCC_VERSION}: https://github.com/BYVoid/OpenCC",
            "---", f"name: {name}", f'version: "{SNAPSHOT}"',
            "sort: by_weight", "columns: [text, code, weight]", "...",
        ))
        rows = [f"{form}\t{code}\t1" for form, code in sorted(words.items())]
        save(table, "\n".join(header + rows) + "\n")
        entries.append(dict(name=name, words=len(words), sha256=digest(table), weight=1))
    manifest = dict(
        version=SNAPSHOT, base_apk_sha256=BASE_APK_SHA, net_new_forms=sum(entry["words"] for entry in entries),
        conversion=dict(tool="OpenCC", version=OPENCC_VERSION,
                        mainland_forms="tw2s.json", regional_forms="tw2sp.json"),
        sources=[dict(source._asdict(), url=source.url, license=LICENSE, processing=counts[str(source.dataset)])
                 for source in SOURCES],
        excluded_from_release=sorted(exclusions), tables=entries,
    )
    save(output / MANIFEST_NAME, json.dumps(manifest, ensure_ascii=False, indent=2) + "\n")
    print(json.dumps(dict(tables=entries, processing=counts), ensure_ascii=False), flush=True)


if __name__ == "__main__":
    cli = ArgumentParser(description=__doc__)
    cli.add_argument("--apk", required=True, type=Path, help="Pinned beta.97 QA APK")
    cli.add_argument("--sources", required=True, type=Path, help="Directory of pinned NAER CSV snapshots")
    cli.add_argument("--output", type=Path, default=HERE / "dictionaries")
    cli.add_argument("--exclusions", type=Path, help="Release manifest listing forms held back after candidate checks")
    args = cli.parse_args()
    build(args.apk, args.sources, args.output, args.exclusions)
