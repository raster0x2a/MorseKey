"""Compile MeCab IPADIC into the read-only MK01 format used by KanaConverter."""

import argparse
import csv
import re
import struct
from collections import defaultdict
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[1] / "app/src/main/assets"
PENALTIES = {
    "Noun.name": 3000,
    "Noun.place": 2450,
    "Noun.org": 3500,
    "Noun.proper": 1800,
    "Suffix": 900,
    "Prefix": 900,
    "Noun.number": 1800,
}


def read_words(source):
    """Group surface forms by reading and retain the lowest cost per POS."""
    words = defaultdict(dict)
    for path in sorted(source.glob("*.csv")):
        if path.stem in ("Symbol", "Filler"):
            continue
        penalty = PENALTIES.get(path.stem, 0)
        with path.open(encoding="euc_jp", errors="replace", newline="") as stream:
            for row in csv.reader(stream):
                if len(row) < 13:
                    continue
                surface, tag, right, cost = row[:4]
                reading = row[11]
                if not re.fullmatch("[ァ-ヶー]{1,32}", reading) or "\ufffd" in surface:
                    continue
                if not surface or len(surface.encode()) > 120:
                    continue
                if tag != right:
                    raise ValueError(f"Different left and right POS IDs in {path}")
                # One byte per kana, with 127 reserved for the long vowel mark.
                key = bytes(127 if c == "ー" else ord(c) - 0x30A0 for c in reading)
                score = int(cost) + penalty
                if len(reading) == 1 and re.search("[一-龯]", surface):
                    score += 2600
                if "人名" in row[5:8]:
                    score += 1200
                if row[9] not in ("*", "基本形", "連用形", "連用タ接続"):
                    score += 700
                item = (surface, int(tag))
                words[key][item] = min(words[key].get(item, 32767), score)
    if not words:
        raise ValueError("No usable dictionary entries found")
    return words


def read_matrix(source):
    with (source / "matrix.def").open(encoding="ascii") as stream:
        n, m = map(int, next(stream).split())
        if n != m:
            raise ValueError("The connection cost matrix must be square")
        matrix = bytearray(n * n * 2)
        for row in stream:
            prev, cur, value = map(int, row.split())
            struct.pack_into(">h", matrix, (prev * n + cur) * 2, value)
    return n, matrix


def compile_dictionary(source):
    notice = (source / "COPYING").read_bytes()
    words = read_words(source)
    n, matrix = read_matrix(source)
    data = bytearray()
    offsets = []
    count = 0
    for key in sorted(words):
        offsets.append(len(data))
        entries = sorted(words[key].items(), key=lambda x: (x[1], x[0]))[:48]
        data += bytes([len(key)]) + key + bytes([len(entries)])
        for (surface, tag), cost in entries:
            value = surface.encode()
            data += struct.pack(">HhB", tag, cost, len(value)) + value
            count += 1

    ASSETS.mkdir(exist_ok=True, parents=True)
    (ASSETS / "IPADIC-COPYING.txt").write_bytes(notice)
    with (ASSETS / "kana.mkd").open("wb") as stream:
        stream.write(struct.pack(">4sII", b"MK01", n, len(offsets)))
        stream.write(matrix)
        stream.write(struct.pack(f">{len(offsets)}I", *offsets))
        stream.write(data)
    print(f"{len(offsets)} readings, {count} entries")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path, help="Directory containing mecab-ipadic")
    compile_dictionary(parser.parse_args().source)
