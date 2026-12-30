#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Build the negative lookup filter for mixed full syllables and initials.
Only the packaged public readings are used. Run after regenerating that table.
python script/pack-hybrid.py --write  # build
python script/pack-hybrid.py          # verify source pairing, bytes and coverage
"""
import hashlib
import itertools
from pathlib import Path
import re
import sys

LUA = Path(__file__).resolve().parents[1] / "app/src/main/assets/rime/lua"
SOURCE = LUA / "suishen_public_exact_index.lua"
TARGET = LUA / "suishen_data/hybrid.syh"
SIZE = 1 << 20
MODULUS = SIZE * 8 - 15
MARK = r'  hybrid_edition = "[a-f0-9]{16}",\n'


def combinations(reading):
    # Deliberate superset. Each syllable can be full, one letter, or zh/ch/sh.
    parts = reading.split()
    if 4 <= len(parts) <= 8:
        choices = []
        for part in parts:
            forms = {part, part[0]}
            if part[:2] in ("zh", "ch", "sh"):
                forms.add(part[:2])
            choices.append(sorted(forms))
        for v in itertools.product(*choices):
            yield "".join(v)


def positions(code):
    left, right = 0, 0
    for char in code.encode("ascii"):
        left = (left * 131 + char) % MODULUS
        right = (right * 257 + char) % MODULUS
    for _ in range(5):
        yield left >> 3, 1 << (left & 7)
        left = (left + right) % MODULUS


def package(write):
    text = SOURCE.read_text(encoding="utf-8")
    plain = re.sub(MARK, "", text)
    rows = plain.split("  readings = {\n", 1)[1].split("\n  },", 1)[0].splitlines()
    words = set()
    for row in rows:
        match = re.fullmatch(r'    \["[^"]+"\] = "\|(.+)\|",', row)
        assert match, row[:60]
        for item in match[1].split("|"):
            _, value = item.split("=")
            reading = value.removeprefix("+")
            assert re.fullmatch(r"[a-z]+( [a-z]+)*", reading)
            words.add(reading)
    assert len(words) > 1000
    edition = hashlib.sha256("\n".join(sorted(words)).encode("ascii")).hexdigest()[:16]
    expected = plain.replace("return {\n", f'return {{\n  hybrid_edition = "{edition}",\n', 1)
    header = b"SYH1" + edition.encode("ascii")
    bits = bytearray(SIZE)
    count = 0
    for reading in sorted(words):
        for code in combinations(reading):
            for i, bit in positions(code):
                bits[i] |= bit
            count += 1
    result = header + bits
    if write:
        TARGET.write_bytes(result)
        if text != expected:
            SOURCE.write_text(expected, encoding="utf-8", newline="\n")
    else:
        assert text == expected and TARGET.read_bytes() == result, "Rerun pack-hybrid.py --write"
    print(len(words), "distinct readings,", count, "paths including duplicates,", edition, hashlib.sha256(result).hexdigest())


if __name__ == "__main__":
    if sys.argv[1:] not in ([], ["--write"]):
        raise SystemExit("Usage: pack-hybrid.py [--write]")
    package("--write" in sys.argv)
