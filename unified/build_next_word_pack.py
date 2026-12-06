#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Prepare the small, deterministic lookup index for the pinned DistilGPT2 model."""
import argparse
from hashlib import sha256
import json
from pathlib import Path
import re
from struct import pack

REVISION = "a41c10485c18a64b6606729b6a082330cbd8f49e"
UPSTREAM = f"https://huggingface.co/Xenova/distilgpt2/resolve/{REVISION}"
MODEL = {"size": 83502375, "sha256": "1d3ab4d7e08ca9b8ea9a42dda13a05b7ff0f1b0c9bdc4f6eba27e7f0ceff8431"}
TOKENIZER = {"size": 2107653, "sha256": "cda20b8ca044949aa07ac4078420c80d1a57139d5f9f33700e46fb2d891e7c66"}
WHOLE_WORD = re.compile(r"[a-z]+(?:'[a-z]+)?", re.ASCII)


def byte_alphabet():
    # GPT-2 maps visible bytes to themselves and puts the remainder beyond Latin-1.
    visible = set(range(33, 127)) | set(range(161, 173)) | set(range(174, 256))
    extra = 256
    alphabet = {}
    for value in range(256):
        code = value if value in visible else extra
        alphabet[value] = chr(code)
        extra += value not in visible
    return alphabet


def checked(path, record):
    data = path.read_bytes()
    if len(data) != record["size"] or sha256(data).hexdigest() != record["sha256"]:
        raise ValueError(f"Unexpected model input: {path.name}")
    return data


def build_index(tokenizer, table):
    spec = json.loads(checked(tokenizer, TOKENIZER))
    model = spec["model"]
    vocab = model["vocab"]
    if model["type"] != "BPE" or len(vocab) != 50257 or spec["pre_tokenizer"]["add_prefix_space"]:
        raise ValueError("Unexpected DistilGPT2 tokenizer")
    alphabet = byte_alphabet()
    inverse = {char: value for value, char in alphabet.items()}
    words = {
        word
        for line in table.read_text(encoding="utf-8").splitlines()
        if not line.startswith("#") and "\t" in line
        for word in line.split("\t")[1:]
        if WHOLE_WORD.fullmatch(word)
    }
    data = bytearray(b"SEN1")
    data.extend(pack(">256H", *(vocab[alphabet[value]] for value in range(256))))
    data.extend(pack(">I", len(model["merges"])))
    for pair in model["merges"]:
        left, right = pair.split(" ") if isinstance(pair, str) else pair
        data.extend(pack(">HHH", vocab[left], vocab[right], vocab[left + right]))
    candidates = []
    for token, identifier in sorted(vocab.items(), key=lambda item: item[1]):
        if not token.startswith(alphabet[32]):
            continue
        try:
            word = bytes(inverse[char] for char in token[1:]).decode("ascii").lower()
        except UnicodeDecodeError:
            continue
        if word in words:
            encoded = word.encode("ascii")
            candidates.append(pack(">HB", identifier, len(encoded)) + encoded)
    if len(candidates) < 10000:
        raise ValueError("English continuation vocabulary is unexpectedly small")
    data.extend(pack(">I", len(candidates)))
    data.extend(b"".join(candidates))
    return bytes(data)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("tokenizer", type=Path)
    parser.add_argument("table", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    data = build_index(args.tokenizer, args.table)
    args.output.write_bytes(data)
    print(f"{len(data)} bytes, SHA-256 {sha256(data).hexdigest()}")


if __name__ == "__main__":
    main()
