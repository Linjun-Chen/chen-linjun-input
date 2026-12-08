#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Generate additional academic terms from pinned NAER open glossaries."""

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


SNAPSHOT = "2026-12-06"
OPENCC_VERSION = "1.1.9"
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
SCIENCE_SOURCES = (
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

ENGINEERING_SOURCES = (
    Glossary("computing", 15406, "國家教育研究院-資訊名詞-兩岸中小學教科書學術名詞", "naer-computing-cn.csv",
             "25f0919ddbb645befb4146ba26bbe9ed663a0d4edbfd6a923876d88099ab02d3", MAINLAND),
    Glossary("materials", 15263, "國家教育研究院-材料科學名詞-兩岸材料科學學術名詞", "naer-materials-cn.csv",
             "f531b9a38d8089ef830fe0b5d04ebf79503a5ac71062846e81f7d27e3897183a", MAINLAND),
    Glossary("computing", 15407, "國家教育研究院-資訊名詞-高中含以下資訊學術名詞", "naer-computing-highschool.csv",
             "9931846343405436c5487a1c491a75c7522d93436d75722816cf2e23a6dc10fc", CHINESE),
    Glossary("mechanisms", 15449, "國家教育研究院-機構與機器原理學術名詞", "naer-mechanisms.csv",
             "1d50045862c2f50527a0b3afdd93fe24cbc0cb3e13784fe94d56b3ee0a4222ef", CHINESE),
    Glossary("communications", 15398, "國家教育研究院-通訊工程學術名詞", "naer-communications.csv",
             "62afa4db11fc9c522dd64276a406a6c902b561c05ed31b9321a1844734ebece8", CHINESE),
)


REFERENCE_SOURCES = (
    Glossary("management", 15440, "國家教育研究院-管理學學術名詞", "naer-management.csv",
             "2f323ca6b4cf2a5a83dc01b1b044551c809e73f2f025858fd0b69c7b99e2bf4d", MAINLAND),
    Glossary("geography", 15271, "國家教育研究院-兩岸對照名詞-地理學學術名詞", "naer-geography-cn.csv",
             "951b7a5889cdeb9f7344db140c7f0aa44b119809d0241d639bcbadad65b29b8b", MAINLAND),
    Glossary("geology", 15272, "國家教育研究院-兩岸對照名詞-地質學學術名詞", "naer-geology-cn.csv",
             "08aeaa3fab3b8700013aa2d4bab1e0426c3c18f43c3dd892ded63bc90e57f1de", MAINLAND),
    Glossary("accounting", 15404, "國家教育研究院-會計學學術名詞", "naer-accounting.csv",
             "46eaea4143811919253f94cd86062dcd49a9376bbe8ee85ac8c514a5d00a9869", CHINESE),
    Glossary("administration", 15262, "國家教育研究院-行政學學術名詞", "naer-administration.csv",
             "8faf844b2393fbb27f432a8a5df8e4194c6e64c8a0c7754b0a6242a7b2e4f05b", CHINESE),
    Glossary("astronomy", 15166, "國家教育研究院-天文學學術名詞", "naer-astronomy.csv",
             "d25406ed93f8c8e9d07b7073904d882c87f5d833d62fd970e5c4faab7c6eebd7", CHINESE),
    Glossary("geography", 15251, "國家教育研究院-地理學學術名詞", "naer-geography.csv",
             "db6c3c22a2fe0547d35b4748b208d0889f8e8b2945a4b95738212c744192c51b", CHINESE),
    Glossary("geology", 15255, "國家教育研究院-地質學學術名詞", "naer-geology.csv",
             "46ec9b2b4540e4999a14a62a7e27fbadad4f9b65f4e8ae08b8076c26a0485dc2", CHINESE),
    Glossary("scientists", 15216, "國家教育研究院-生命科學名詞-科學家譯名", "naer-scientists.csv",
             "9031d2025e6212e3511034a48d6dc9cfaaccb8f3b48f47d1bd77f6c72ac569ea", CHINESE),
)


MECHANICS_SOURCES = (
    Glossary("mechanics", 14708, "國家教育研究院-力學學術名詞", "naer-mechanics.csv",
             "67a144265e311d94b73b0b363f10725855d246aeb248a66890e311cc394a5c2c", CHINESE),
)

HUMANITIES_SOURCES = (
    Glossary("education", 15367, "國家教育研究院-教育學學術名詞", "naer-education.csv",
             "6a72f8970c4e86999f53063866625df6852b93158b4a425b2a4bd0cab3b87d45", CHINESE),
    Glossary("library", 15419, "國家教育研究院-圖書館學與資訊科學學術名詞", "naer-library.csv",
             "0306e6b40dd61ee40fa3eb968702c491e9cde8203ab5efeb4d3bf609ab212838", CHINESE),
    Glossary("musicians", 15335, "國家教育研究院-音樂名詞-音樂家", "naer-musicians.csv",
             "b5347eb3f8f6ae1e4dcfebfdde105e7ea9b9b68140d89b1e3edbe5d27ea0b077", CHINESE),
    Glossary("physicists", 15319, "國家教育研究院-物理學名詞-物理相關科學家", "naer-physicists.csv",
             "53beaa43682e43b6942f0750c570d58d292206c04202cb04815343f5bfe5871d", CHINESE),
    Glossary("psychology", 15167, "國家教育研究院-心理學學術名詞", "naer-psychology.csv",
             "d603fce3628389aa849c73f1af4104653357e715fb82946e35b67507d992f166", CHINESE),
    Glossary("sports", 15466, "國家教育研究院-體育學術名詞", "naer-sports.csv",
             "25c53d01d8fc20ce9929f78889dd6484956c7f74e0c0bfef9a316aa537e0674b", CHINESE),
)


STATISTICS_MEDIA_PLACES_SOURCES = (
    Glossary("places", 15211, "國家教育研究院-外國地名譯名", "naer-places.csv",
             "bd681cce187515e379ec591add4dbbdf0a097cfc1977c35550c0c68c3ca13081", CHINESE),
    Glossary("media", 15403, "國家教育研究院-新聞傳播學學術名詞", "naer-media.csv",
             "526b771cf0b1ef17b7e5a8a85bf7925fb7276b32765d8b7d2f79924c6eb24290", CHINESE),
    Glossary("statistics", 15370, "國家教育研究院-統計學學術名詞", "naer-statistics.csv",
             "5ea44726a32289b625df85d67efb1d15ee18f3abe50a228225e817d9ec871b9f", CHINESE),
)

ECONOMICS_ELECTRICAL_SOURCES = (
    Glossary("electrical", 15417, "國家教育研究院-電工學名詞-兩岸電工學學術名詞",
             "naer-electrical-cn.csv", "63d3be7f4096676e05331bf9f09a62329ebd26f8f10fe582b37c4cfc5e711b39", MAINLAND),
    Glossary("economics", 15405, "國家教育研究院-經濟學學術名詞",
             "naer-economics.csv", "6c6f605a05ed30c9c11dadd1df5a4de3d7ca621a49b70f64669a847fc6d1eea9", CHINESE),
)


CIVIL_SOCIAL_SOURCES = (
    Glossary("civil", 14709, "國家教育研究院-土木工程學術名詞", "naer-civil-engineering.csv",
             "24e453f390b538623d83c712ee069e51e88396021463d9e1d46d483530f0dda6", CHINESE),
    Glossary("sociology", 15321, "國家教育研究院-社會學學術名詞", "naer-sociology.csv",
             "b46ea9eb41f2a48262b752027365d43cf5153fbfb3fa49c41a2e28744a4a5bd4", CHINESE),
)


class Batch(NamedTuple):
    base_apk_sha: str
    manifest_name: str
    table_prefix: str
    glossaries: tuple[Glossary, ...]
    snapshot: str = SNAPSHOT


BATCHES = {
    "science": Batch("58f3c69fe56a5ebf43191907c7d04237c8d499a09f500404df3cb5dc303cab57",
                     "science-supplement.json", "suishen_expansion_academic", SCIENCE_SOURCES),
    "engineering": Batch("d49a109476bf391abff80995ad30846ee73cf3dbb103867fef76caaf992a08b8",
                         "engineering.json", "suishen_expansion_engineering", ENGINEERING_SOURCES),
    "reference": Batch("c3a9ec1bb4b89561ea8aad1e244b59707e39100f1505564a9a315ff415f3681d",
                       "reference-terms.json", "suishen_expansion_reference", REFERENCE_SOURCES, "2026-12-07"),
    "mechanics": Batch("ae07b6215e86e9f776fd4f9818253d16ea1245baa547a27738d889d9e0d29cd1",
                       "mechanics-terms.json", "suishen_expansion_academic", MECHANICS_SOURCES, "2026-12-07"),
    "humanities": Batch("8d62afdf5cd77038a1f1a6ddaec5917a3e51539ced76feeca46747374162a748",
                        "names-and-humanities.json", "suishen_expansion_reference", HUMANITIES_SOURCES, "2026-12-07"),
    "statistics-media-places": Batch(
        "491014b3f3c24c560a8bde64a3d6dbb4f878573a8ef1afdb135488a3368179c2",
        "statistics-media-places.json", "suishen_expansion_reference", STATISTICS_MEDIA_PLACES_SOURCES, "2026-12-07",
    ),
    "economics-electrical": Batch(
        "23a3f8f895f7ac53d39ce80084decce84dd3c53e3b59d8a1311766c0b92378d7",
        "economics-electrical.json", "suishen_expansion_reference", ECONOMICS_ELECTRICAL_SOURCES, "2026-12-08",
    ),
    "civil-social": Batch(
        "6474deaecd6cadc311549740a971a7035d02838a1087f3c2c78b3e353b4f4466",
        "civil-social.json", "suishen_expansion_reference", CIVIL_SOCIAL_SOURCES, "2026-12-08",
    ),
}


def source_rows(source, root):
    path = root / source.filename
    verify(path, source.sha256)
    with path.open(encoding="utf-8-sig", newline="") as data:
        rows = DictReader(data)
        if not {ENGLISH, source.column} <= set(rows.fieldnames or ()):
            raise ValueError(f"{path} lacks the required glossary columns")
        for row in rows:
            english = " ".join(normalize("NFKC", row[ENGLISH] or "").casefold().split())
            if source.section == "computing":
                # One school list appends acronyms such as {=LBA} to the same English term.
                english = english.partition("{=")[0].rstrip()
            if not english:
                continue
            for element in normalize("NFKC", row[source.column] or "").split(";"):
                form = "".join(element.split()) if source.section == "computing" else element.strip()
                if HAN.fullmatch(form):
                    yield english, form
                    continue
                prefix, opening, notation = form.partition("[")
                optional, closing, suffix = notation.partition("]")
                if (opening and closing and len(optional) <= 2 and HAN.fullmatch(prefix)
                        and HAN.fullmatch(optional) and (not suffix or HAN.fullmatch(suffix))):
                    yield english, prefix + optional + suffix
                    yield english, prefix + suffix


def select_words(apk, sources, exclusions, mainland_script, regional_script, batch):
    stock, characters, phrases, validate = installed_words(apk, batch.base_apk_sha)
    with ZipFile(apk) as archive:
        encode = xiaohe_algebra(archive.read("assets/rime/double_pinyin_flypy.schema.yaml").decode("utf-8"))
    named_mainland = defaultdict(set)
    tables = defaultdict(dict)
    statistics = {}
    unused = exclusions.copy()
    for source in batch.glossaries:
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


def build(apk, sources, output, exclusions_file, batch):
    from opencc import OpenCC
    if version("opencc") != OPENCC_VERSION:
        raise RuntimeError(f"Building this snapshot requires OpenCC {OPENCC_VERSION}")
    exclusions = set()
    if exclusions_file:
        exclusions = set(json.loads(exclusions_file.read_text(encoding="utf-8"))["excluded_from_release"])
    mainland_script = OpenCC("tw2s.json").convert
    regional_script = OpenCC("tw2sp.json").convert
    tables, counts = select_words(apk, sources, exclusions, mainland_script, regional_script, batch)
    output.mkdir(parents=True, exist_ok=True)
    entries = []
    for section, words in sorted(tables.items()):
        name = f"{batch.table_prefix}_{section}"
        table = output / f"{name}.dict.yaml"
        header = ["# Rime dictionary", "# National Academy for Educational Research (國家教育研究院), 2015."]
        for source in batch.glossaries:
            if source.section == section:
                header.append(f"# {source.title} ({source.url}, snapshot {batch.snapshot}).")
        header.extend((
            f"# Data released under {LICENSE}: https://data.gov.tw/license",
            "# Suishen Input derives simplified-script headwords and Pinyin from the open data.",
            f"# Script conversion uses OpenCC {OPENCC_VERSION}: https://github.com/BYVoid/OpenCC",
            "---", f"name: {name}", f'version: "{batch.snapshot}"',
            "sort: by_weight", "columns: [text, code, weight]", "...",
        ))
        rows = [f"{form}\t{code}\t1" for form, code in sorted(words.items())]
        save(table, "\n".join(header + rows) + "\n")
        entries.append(dict(name=name, words=len(words), sha256=digest(table), weight=1))
    manifest = dict(
        version=batch.snapshot, base_apk_sha256=batch.base_apk_sha, net_new_forms=sum(entry["words"] for entry in entries),
        conversion=dict(tool="OpenCC", version=OPENCC_VERSION,
                        mainland_forms="tw2s.json", regional_forms="tw2sp.json"),
        sources=[dict(source._asdict(), url=source.url, license=LICENSE, processing=counts[str(source.dataset)])
                 for source in batch.glossaries],
        excluded_from_release=sorted(exclusions), tables=entries,
    )
    save(output / batch.manifest_name, json.dumps(manifest, ensure_ascii=False, indent=2) + "\n")
    print(json.dumps(dict(tables=entries, processing=counts), ensure_ascii=False), flush=True)


if __name__ == "__main__":
    cli = ArgumentParser(description=__doc__)
    cli.add_argument("--batch", choices=BATCHES, default="science", help="Pinned glossary batch to rebuild")
    cli.add_argument("--apk", required=True, type=Path, help="Pinned QA APK for the selected batch")
    cli.add_argument("--sources", required=True, type=Path, help="Directory of pinned NAER CSV snapshots")
    cli.add_argument("--output", type=Path, default=HERE / "dictionaries")
    cli.add_argument("--exclusions", type=Path, help="Release manifest listing forms held back after candidate checks")
    args = cli.parse_args()
    build(args.apk, args.sources, args.output, args.exclusions, BATCHES[args.batch])
