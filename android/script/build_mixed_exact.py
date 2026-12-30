#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Derive the unambiguous mixed-code index from the shipped Rime tables. No user data."""
import argparse
import hashlib
import re
from pathlib import Path

TABLES = {
    'rime_ice': [('n', 'en_dicts/cn_en'), ('e', 'suishen_expansion_mixed_full'), ('s', 'suishen_mixed')],
    'double_pinyin_flypy': [('n', 'en_dicts/cn_en_flypy'), ('e', 'suishen_expansion_mixed_flypy')],
}

def catalog(folder, layout):
    words = {}
    for source, name in TABLES[layout]:
        for line in (folder / (name+'.txt')).read_text(encoding='utf-8-sig').splitlines():
            if not line or line.startswith('#') or '\t' not in line:
                continue
            text, key = line.split('\t')[:2]
            if not re.fullmatch('[a-z]{3,48}', key):
                continue
            if not (re.search('[A-Za-z]', text) and re.search('[\u4e00-\u9fff]', text)):
                continue
            words.setdefault(key, {}).setdefault(text, source)
    result = {}
    for key, labels in sorted(words.items()):
        if len(labels) == 1:
            text, source = next(iter(labels.items()))
            if not re.search(r'["\\\x00-\x1f]', text):
                result[key] = source + text
    return result

def generate(folder):
    lines = ['-- SPDX-License-Identifier: GPL-3.0-or-later',
             '-- Generated from public keyboard tables by script/build_mixed_exact.py.',
             '-- n: cn_en, e: suishen_expansion_mixed, s: suishen_mixed.',
             'return {']
    for layout in TABLES:
        lines.append('    '+layout+' = {')
        for code, value in catalog(folder, layout).items():
            lines.append('        ["'+code+'"] = "'+value+'",')
        lines.append('    },')
    lines.append('}')
    return ('\n'.join(lines)+'\n').encode('utf-8')

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('rime_assets', type=Path)
    parser.add_argument('output', type=Path)
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    data = generate(args.rime_assets)
    if args.check:
        if args.output.read_bytes() != data:
            raise SystemExit('Outdated mixed-code index')
    else:
        with args.output.open('xb') as out:
            out.write(data)
    print(hashlib.sha256(data).hexdigest())

if __name__ == '__main__':
    main()
