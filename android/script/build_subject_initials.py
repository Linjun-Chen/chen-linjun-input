#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Build a read-only full-Pinyin abbreviation index from shipped readings."""
import argparse
import re
from collections import defaultdict, Counter
from pathlib import Path

TABLE = "suishen_subject_initials"
LISTS = (
    "expansion_academic_math", "expansion_science_math", "expansion_reference_math_readings",
    "libremath", "expansion_reference_statistics", "expansion_academic_physics",
    "expansion_science_physics",
)
# The general exact-word catalog includes places and names. Include only
# recognizable families of scientific terms, never that entire table.
ENDINGS = tuple("""
矩阵 定理 公式 曲线 曲面 模型 分布 估计 推断 函数 积分 微分 导数 变换
方程 近似 不等式 算法 归纳法 概率 收敛 收敛域 发散 展开 序列 数列 多项式
空间 基底 向量 泛函 算子 极限 连续性 可微性 可积性 相似性 相关性 稳定性
方差 系数 检验 回归 加速度 动量 角速度 磁场 电场 波长 电压 温度 密度 频率
""".split())
NOTICE = """# Rime table
# coding: utf-8
# Suishen Input, simplified headwords and Pinyin initials from the shipped tables.
# National Academy for Educational Research (2015), https://data.gov.tw/license
# Datasets 15443, 15444, 15445, 15274, 15317, 15318, 15320 and 15370.
# LibreMath and Wanxiang contributors, CC BY 4.0, plus Suishen catalog readings.
# Data sources and adaptations in licenses/suishen-dictionary/subject-initials.md.
"""

def sources(root):
    return [root / "cn_dicts" / ("suishen_" + key + ".dict.yaml") for key in LISTS] + [
        root / "suishen_catalog_readings.dict.yaml"
    ]

def catalog(root):
    by_code = defaultdict(set)
    readings = defaultdict(set)
    syllables = defaultdict(set)
    stats = Counter()
    for path in sources(root):
        general = path.name == "suishen_catalog_readings.dict.yaml"
        for row in path.read_text(encoding="utf-8-sig").splitlines():
            if row.startswith("#") or "\t" not in row:
                continue
            word, pinyin, *_ = row.split("\t")
            if general and not word.endswith(ENDINGS):
                continue
            if not re.fullmatch(r"[\u4e00-\u9fff]{4,9}", word):
                continue
            parts = pinyin.split()
            if len(word) != len(parts) or not all(re.fullmatch("[a-z]+", part) for part in parts):
                stats["bad_reading"] += 1
                continue
            code = "".join(part[0] for part in parts)
            readings[word].add(code)
            if not re.fullmatch("[bcdfghjklmnpqrstvwxyz]+", code):
                stats["vowel"] += 1
                continue
            stats["rows"] += 1
            by_code[code].add(word)
            syllables[word].add(tuple(parts))

    # Mixed spellings take precedence even when the mixed shortcut is off.
    reserved = set()
    for filename in ("suishen_mixed.txt", "suishen_expansion_mixed_full.txt", "en_dicts/cn_en.txt"):
        for line in (root / filename).read_text(encoding="utf-8-sig").splitlines():
            if not line.startswith("#") and "\t" in line:
                reserved.add(line.split("\t")[1])
    # Reserved earlier initials include dialogue, townships and the public index.
    # They take priority even in a short menu or with an earlier option disabled.
    for path in root.glob("*initials.txt"):
        if path.name != TABLE + ".txt":
            for line in path.read_text(encoding="utf-8-sig").splitlines():
                if not line.startswith("#") and "\t" in line:
                    reserved.add(line.split("\t")[1])
    public = (root / "lua/suishen_public_initials_index.lua").read_text(encoding="utf-8")
    reserved.update(re.findall(r"[|]([a-z]{4,8})=", public))
    # For a shared abbreviation, one complete syllable may distinguish a term.
    # Check collisions against every subject spelling, including unique codes.
    expanded = defaultdict(set)
    for key, terms in by_code.items():
        for text in terms:
            for reading in syllables[text]:
                for pos, syllable in enumerate(reading):
                    if len(syllable) >= 2 and re.search("[aeiouv]", syllable):
                        alt = key[:pos] + syllable + key[pos + 1:]
                        expanded[alt].add((key, text))
    output = {}
    for key, terms in sorted(by_code.items()):
        if len(terms) != 1:
            stats["ambiguous"] += 1
            continue
        term, = terms
        if len(readings[term]) != 1:
            stats["variable"] += 1
            continue
        if key in reserved:
            stats["reserved"] += 1
            continue
        output[key] = term
    stats["initials"] = len(output)
    for alt, values in sorted(expanded.items()):
        if len(values) != 1 or alt in reserved:
            continue
        (key, term), = values
        if (len(by_code[key]) > 1 or key in reserved) and len(readings[term]) == 1:
            output[alt] = term
    stats["hints"] = len(output) - stats["initials"]
    output = dict(sorted(output.items()))
    stats["keys"] = len(output)
    return output, dict(stats)

def generate(root):
    entries, stats = catalog(root)
    buckets = defaultdict(list)
    for code, text in entries.items():
        buckets[code[:2]].append(code[2:] + "=" + text)
    lua = [
        "-- Generated by script/build_subject_initials.py from the dictionary readings.",
        "-- See licenses/suishen-dictionary/subject-initials.md for data credits.",
        "return {",
    ]
    for prefix, items in sorted(buckets.items()):
        lua.append('    ["' + prefix + '"] = "|' + "|".join(items) + '|",')
    lua.append("}")
    table = NOTICE + "".join(f"{text}\t{code}\t1\n" for code, text in entries.items())
    return {
        TABLE + ".txt": table.encode(),
        "lua/" + TABLE + "_index.lua": ("\n".join(lua) + "\n").encode(),
    }, stats

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("rime", type=Path)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    files, counts = generate(args.rime)
    for name, data in files.items():
        target = args.rime / name
        if args.check:
            if not target.exists() or target.read_bytes() != data:
                raise SystemExit("Stale asset " + name)
        else:
            target.write_bytes(data)
    print(counts)
