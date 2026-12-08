"""Derive a conservative whole-word initials index from the bundled lexicon."""

from collections import defaultdict
from pathlib import Path
import re
from shutil import copy2


INITIALS = "bcdfghjklmnpqrstvwxyz"
MIN_WEIGHT = 3000
MIN_LEAD = 3
HAN_WORD = re.compile(r"[\u4e00-\u9fff]{4,8}")
PINYIN = re.compile(r"[a-z]+(?: [a-z]+)*")
SOURCES = ("cn_dicts/base.dict.yaml", "suishen_collocations.dict.yaml")
FILTER_ANCHOR = "    - lua_filter@*suishen_sentence_alternatives\n"
FILTER = "    - lua_filter@*short_word_filter\n"
GLOSSARY_ANCHOR = "    - lua_filter@*suishen_mixed_pinyin_words\n"
GLOSSARY_FILTER = "    - lua_filter@*short_word_filter*glossary\n"
RESERVED_TABLES = {
    "suishen_exact_words_full.txt", "suishen_exact_prefix_full.txt",
    "suishen_reviewed_initials.txt", "suishen_mixed.txt", "suishen_expansion_mixed_full.txt",
}


def dictionary_rows(lines):
    """Read only explicit, fully spelled terms after the Rime dictionary header."""
    lines = iter(lines)
    for line in lines:
        if line.strip() == "...":
            break
    else:
        raise ValueError("Missing Rime dictionary header terminator")
    for line in lines:
        if line.startswith(("#", "\n")):
            continue
        fields = line.rstrip("\r\n").split("\t")
        if len(fields) != 3:
            continue
        word, reading, weight = fields
        if HAN_WORD.fullmatch(word) and PINYIN.fullmatch(reading) and weight.isascii() and weight.isdecimal():
            syllables = reading.split()
            if len(syllables) == len(word):
                yield word, syllables, int(weight)


def build_index(rows):
    groups = defaultdict(dict)
    for word, syllables, weight in rows:
        code = "".join(syllable[0] for syllable in syllables)
        if weight * MIN_LEAD < MIN_WEIGHT or any(letter not in INITIALS for letter in code):
            continue
        reading = "'".join(syllables)
        group = groups[code]
        entry = weight, reading
        if word not in group or entry > group[word]:
            group[word] = entry

    for code, group in sorted(groups.items()):
        ranked = sorted(group.items(), key=lambda item: -item[1][0])
        word, (weight, reading) = ranked[0]
        if weight >= MIN_WEIGHT and (len(ranked) == 1 or weight >= MIN_LEAD * ranked[1][1][0]):
            yield code, word, reading


def install_initials(profile: Path):
    schema = profile / "rime_ice.custom.yaml"
    patch = schema.read_text(encoding="utf-8")
    if patch.count(FILTER_ANCHOR) != 1:
        raise ValueError(f"Unexpected filter order in {schema}")

    def bundled_rows():
        for relative in SOURCES:
            with (profile / relative).open(encoding="utf-8") as data:
                yield from dictionary_rows(data)

    write_shards(profile / "lua/short_word_data", build_index(bundled_rows()))
    copy2(Path(__file__).with_name("keyboard") / "short_word_filter.lua", profile / "lua")
    if FILTER not in patch:
        schema.write_text(patch.replace(FILTER_ANCHOR, FILTER_ANCHOR + FILTER), encoding="utf-8", newline="\n")


def write_shards(target, entries):
    shards = {letter: [] for letter in INITIALS}
    for code, word, reading in entries:
        shards[code[0]].append(f"{code}\t{word}\t{reading}\n")
    target.mkdir(parents=True, exist_ok=True)
    for letter, rows in shards.items():
        (target / f"{letter}.txt").write_text("".join(rows), encoding="utf-8", newline="\n")


def glossary_initials(tables, dictionary_tables, reserved):
    """Keep a code only if it identifies one word and one reading in the bundled tables."""
    def readings(paths):
        for path in paths:
            with path.open(encoding="utf-8") as data:
                for word, syllables, _ in dictionary_rows(data):
                    code = "".join(syllable[0] for syllable in syllables)
                    if all(letter in INITIALS for letter in code):
                        yield code, (word, "'".join(syllables))

    selected = {}
    ambiguous = set(reserved)
    for code, entry in readings(tables):
        if code not in ambiguous and selected.setdefault(code, entry) != entry:
            ambiguous.add(code)
    for code in ambiguous:
        selected.pop(code, None)
    if not selected:
        return
    for code, entry in readings(dictionary_tables):
        if code in selected and selected[code] != entry:
            del selected[code]
    for code, (word, reading) in sorted(selected.items()):
        yield code, word, reading


def install_glossary_initials(profile, tables):
    reserved = set()
    for name in RESERVED_TABLES | {"suishen_township_initials.txt"}:
        path = profile / name
        if path.is_file():
            for line in path.read_text(encoding="utf-8").splitlines():
                if line and not line.startswith("#"):
                    reserved.add(line.split("\t")[1])
    for path in (profile / "lua/short_word_data").glob("*.txt"):
        for line in path.read_text(encoding="utf-8").splitlines():
            reserved.add(line.split("\t", 1)[0])

    dictionaries = [profile / relative for relative in ("rime_ice.dict.yaml", "suishen_collocations.dict.yaml")]
    dictionaries.extend(sorted((profile / "cn_dicts").glob("*.dict.yaml")))
    entries = list(glossary_initials(tables, dictionaries, reserved))
    schema = profile / "rime_ice.custom.yaml"
    patch = schema.read_text(encoding="utf-8")
    if patch.count(GLOSSARY_ANCHOR) != 1:
        raise ValueError(f"Unexpected filter order in {schema}")
    index = profile / "lua/glossary_initials"
    if not entries:
        for letter in INITIALS:
            (index / f"{letter}.txt").unlink(missing_ok=True)
        patch = patch.replace(GLOSSARY_FILTER, "")
    else:
        write_shards(index, entries)
        if GLOSSARY_FILTER in patch:
            return
        patch = patch.replace(GLOSSARY_ANCHOR, GLOSSARY_ANCHOR + GLOSSARY_FILTER)
    schema.write_text(patch, encoding="utf-8", newline="\n")
