#!/usr/bin/env python3
"""
Builds the compressed, read-only ~120,000-word offline English WordNet 3.1
SQLite dictionary (app/src/main/assets/dictionary.db) from extjwnl-data-wn31 JAR.
"""

import argparse
import os
import re
import sqlite3
import sys
import urllib.request
import zipfile


def split_gloss(gloss: str):
    defs = []
    first_example = ""
    current = []
    in_quotes = False

    for ch in gloss:
        if ch == '"':
            in_quotes = not in_quotes
            current.append(ch)
        elif ch == ';' and not in_quotes:
            part = "".join(current).strip()
            current.clear()
            if len(part) >= 2 and part.startswith('"') and part.endswith('"'):
                if not first_example:
                    first_example = part[1:-1].strip()
            elif part:
                defs.append(part)
        else:
            current.append(ch)

    tail = "".join(current).strip()
    if len(tail) >= 2 and tail.startswith('"') and tail.endswith('"'):
        if not first_example:
            first_example = tail[1:-1].strip()
    elif tail:
        defs.append(tail)

    return "; ".join(defs), first_example


def parse_data_line(line: str):
    bar_idx = line.find(" | ")
    if bar_idx <= 0:
        return None
    header = line[:bar_idx].strip().split(" ")
    if len(header) < 6:
        return None
    offset = header[0]
    try:
        w_cnt = int(header[3], 16)
    except ValueError:
        return None
    words = []
    idx = 4
    for _ in range(w_cnt):
        if idx < len(header):
            words.append(header[idx].replace("_", " "))
        idx += 2
    gloss = line[bar_idx + 3 :].strip()
    definition, example = split_gloss(gloss)
    if not definition:
        return None
    return offset, (words, definition, example)


def load_optional_cmu_ipa():
    ipa_map = {}
    url = "https://raw.githubusercontent.com/menelik3/cmudict-ipa/master/cmudict-0.7b-ipa.txt"
    try:
        req = urllib.request.Request(url, headers={"User-Agent": "ePustak-DictBuilder/1.0"})
        with urllib.request.urlopen(req, timeout=6) as resp:
            if resp.status == 200:
                for raw in resp:
                    line = raw.decode("utf-8", errors="ignore").strip()
                    if not line or line.startswith(";;;"):
                        continue
                    tab_idx = line.find("\t")
                    if tab_idx <= 0:
                        continue
                    word = line[:tab_idx].strip()
                    if word.endswith(")"):
                        continue
                    ipa = line[tab_idx + 1 :].strip().split(",")[0].strip()
                    if ipa:
                        ipa_map[word.lower()] = f"/{ipa}/"
    except Exception:
        pass
    return ipa_map


_NON_ALPHA = re.compile(r"[^a-z]")


def approximate_english_ipa(word: str) -> str:
    clean = _NON_ALPHA.sub("", word.lower())
    if not clean:
        return f"/{word}/"
    s = (
        clean.replace("tion", "ʃən")
        .replace("sion", "ʒən")
        .replace("ough", "oʊ")
        .replace("ight", "aɪt")
        .replace("ph", "f")
        .replace("sh", "ʃ")
        .replace("ch", "tʃ")
        .replace("th", "θ")
        .replace("ng", "ŋ")
        .replace("qu", "kw")
        .replace("ee", "iː")
        .replace("oo", "uː")
        .replace("ea", "iː")
        .replace("ai", "eɪ")
        .replace("ay", "eɪ")
        .replace("oa", "oʊ")
        .replace("ou", "aʊ")
        .replace("ow", "aʊ")
        .replace("ck", "k")
        .replace("c", "k")
        .replace("x", "ks")
        .replace("j", "dʒ")
        .replace("y", "j")
    )
    if len(s) > 2 and s.endswith("e"):
        s = s[:-1]
    return f"/{s}/"


def resolve_ipa(word: str, ipa_map: dict) -> str:
    lower = word.lower()
    if lower in ipa_map:
        return ipa_map[lower]
    if " " in lower or "-" in lower:
        parts = [p for p in re.split(r"[ \-]", lower) if p]
        if parts:
            joined = " ".join(
                (ipa_map.get(p) or approximate_english_ipa(p)).strip("/") for p in parts
            )
            return f"/{joined}/"
    return approximate_english_ipa(lower)


def build_dictionary(jar_path: str, out_path: str):
    os.makedirs(os.path.dirname(os.path.abspath(out_path)), exist_ok=True)
    tmp_path = out_path + ".tmp"
    if os.path.exists(tmp_path):
        os.remove(tmp_path)

    ipa_map = load_optional_cmu_ipa()
    entries_by_key = {}

    with zipfile.ZipFile(jar_path, "r") as zf:
        entry_lookup = {
            name.rsplit("/", 1)[-1].lower(): name
            for name in zf.namelist()
            if not name.endswith("/")
        }

        pos_configs = [
            ("noun", "data.noun", "index.noun"),
            ("verb", "data.verb", "index.verb"),
            ("adjective", "data.adj", "index.adj"),
            ("adverb", "data.adv", "index.adv"),
        ]

        primary_sense_by_lemma_pos = {}
        single_word_candidates = []
        compound_candidates = []

        for pos_name, data_file, index_file in pos_configs:
            data_entry = entry_lookup.get(data_file)
            index_entry = entry_lookup.get(index_file)
            if not data_entry or not index_entry:
                raise RuntimeError(f"Missing {data_file} or {index_file} in {jar_path}")

            synsets = {}
            with zf.open(data_entry) as df:
                for raw in df:
                    line = raw.decode("utf-8", errors="ignore")
                    if line.startswith("  ") or not line.strip():
                        continue
                    parsed = parse_data_line(line)
                    if parsed:
                        synsets[parsed[0]] = parsed[1]

            with zf.open(index_entry) as idxf:
                for raw in idxf:
                    line = raw.decode("utf-8", errors="ignore").strip()
                    if not line or raw.startswith(b"  "):
                        continue
                    tokens = line.split(" ")
                    if len(tokens) < 7:
                        continue
                    raw_lemma = tokens[0]
                    try:
                        synset_cnt = int(tokens[2])
                        p_cnt = int(tokens[3])
                    except ValueError:
                        continue
                    offset_start = 6 + p_cnt
                    if synset_cnt <= 0 or offset_start >= len(tokens):
                        continue

                    synset = synsets.get(tokens[offset_start])
                    if not synset:
                        continue

                    words, definition, example = synset
                    clean_word = raw_lemma.replace("_", " ")
                    syns = []
                    seen_syn = {clean_word.lower()}
                    for w in words:
                        wl = w.lower()
                        if wl not in seen_syn:
                            seen_syn.add(wl)
                            syns.append(w)
                            if len(syns) == 6:
                                break

                    row = (
                        clean_word,
                        clean_word,
                        resolve_ipa(clean_word, ipa_map),
                        pos_name,
                        definition,
                        example,
                        ", ".join(syns),
                    )
                    primary_sense_by_lemma_pos[f"{raw_lemma.lower()}|{pos_name}"] = row
                    if " " not in clean_word:
                        single_word_candidates.append(row)
                    else:
                        compound_candidates.append(row)

        exc_configs = [
            ("noun.exc", "noun"),
            ("verb.exc", "verb"),
            ("adj.exc", "adjective"),
            ("adv.exc", "adverb"),
        ]
        exc_candidates = []
        for exc_file, pos_name in exc_configs:
            exc_entry = entry_lookup.get(exc_file)
            if not exc_entry:
                continue
            with zf.open(exc_entry) as ef:
                for raw in ef:
                    parts = raw.decode("utf-8", errors="ignore").strip().split(" ")
                    if len(parts) < 2:
                        continue
                    inflected = parts[0].replace("_", " ")
                    base_row = primary_sense_by_lemma_pos.get(f"{parts[1].lower()}|{pos_name}")
                    if not base_row:
                        continue
                    exc_candidates.append(
                        (
                            inflected,
                            base_row[1],
                            resolve_ipa(inflected, ipa_map),
                            pos_name,
                            base_row[4],
                            base_row[5],
                            base_row[6],
                        )
                    )

        def add_row(r):
            key = f"{r[0].lower()}|{r[3]}"
            if key not in entries_by_key:
                entries_by_key[key] = r

        for r in single_word_candidates:
            add_row(r)
        for r in exc_candidates:
            add_row(r)

        target_count = 120_000
        for r in compound_candidates:
            if len(entries_by_key) >= target_count:
                break
            if r[0].count(" ") <= 2:
                add_row(r)

        if len(entries_by_key) < target_count:
            for r in compound_candidates:
                if len(entries_by_key) >= target_count:
                    break
                add_row(r)

    conn = sqlite3.connect(tmp_path)
    try:
        conn.execute("PRAGMA page_size = 4096;")
        conn.execute("PRAGMA journal_mode = MEMORY;")
        conn.execute("PRAGMA synchronous = OFF;")
        conn.execute(
            """
            CREATE TABLE dictionary (
                id INTEGER PRIMARY KEY,
                word TEXT NOT NULL,
                lemma TEXT NOT NULL,
                phonetic TEXT NOT NULL,
                part_of_speech TEXT NOT NULL,
                definition TEXT NOT NULL,
                usage_example TEXT NOT NULL,
                synonyms TEXT NOT NULL
            );
            """
        )
        conn.executemany(
            """
            INSERT INTO dictionary (word, lemma, phonetic, part_of_speech, definition, usage_example, synonyms)
            VALUES (?, ?, ?, ?, ?, ?, ?);
            """,
            entries_by_key.values(),
        )
        conn.execute("CREATE INDEX idx_dictionary_word_nocase ON dictionary(word COLLATE NOCASE);")
        conn.execute("CREATE INDEX idx_dictionary_lemma_nocase ON dictionary(lemma COLLATE NOCASE);")
        conn.execute("PRAGMA user_version = 1;")
        conn.commit()
        conn.execute("ANALYZE;")
        conn.execute("VACUUM;")
    finally:
        conn.close()

    if os.path.exists(out_path):
        os.remove(out_path)
    os.replace(tmp_path, out_path)
    size_kb = os.path.getsize(out_path) // 1024
    print(f"Generated offline WordNet 3.1 dictionary: {len(entries_by_key)} entries -> {out_path} ({size_kb} KB)")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--jar", required=True, help="Path to extjwnl-data-wn31 JAR")
    parser.add_argument("--out", required=True, help="Output SQLite DB path")
    args = parser.parse_args()
    build_dictionary(args.jar, args.out)


if __name__ == "__main__":
    main()
