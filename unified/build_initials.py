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

    shards = {letter: [] for letter in INITIALS}
    for code, word, reading in build_index(bundled_rows()):
        shards[code[0]].append(f"{code}\t{word}\t{reading}\n")
    target = profile / "lua/short_word_data"
    target.mkdir(parents=True, exist_ok=True)
    for letter, entries in shards.items():
        (target / f"{letter}.txt").write_text("".join(entries), encoding="utf-8", newline="\n")
    copy2(Path(__file__).with_name("keyboard") / "short_word_filter.lua", target.parent)
    if FILTER not in patch:
        schema.write_text(patch.replace(FILTER_ANCHOR, FILTER_ANCHOR + FILTER), encoding="utf-8", newline="\n")
