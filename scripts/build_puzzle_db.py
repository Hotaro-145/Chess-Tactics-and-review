#!/usr/bin/env python3
"""Build a curated, indexed offline SQLite puzzle database from Lichess CSV (.csv.zst).

Selects a target number of high-quality puzzles (default: 250,000) stratified across
all rating bands and all Lichess tactical themes so every training section and rating
level has rich, verified coverage.
"""

from __future__ import annotations

import argparse
import csv
import heapq
import os
import sqlite3
import subprocess
import sys
import time
from collections import defaultdict
from pathlib import Path

RATING_BUCKETS = [
    (0, 799),
    (800, 999),
    (1000, 1199),
    (1200, 1399),
    (1400, 1599),
    (1600, 1799),
    (1800, 1999),
    (2000, 2199),
    (2200, 2399),
    (2400, 2599),
    (2600, 4000),
]

# Themes that should still be included even if slightly lower popularity/play count
# because they are inherently rarer in real games.
RARE_THEMES = {
    "zugzwang",
    "underPromotion",
    "smotheredMate",
    "anastasiaMate",
    "arabianMate",
    "bodenMate",
    "doubleBishopMate",
    "dovetailMate",
    "epauletteMate",
    "hookMate",
    "killBoxMate",
    "operaMate",
    "vukovicMate",
    "pillsburysMate",
    "morphysMate",
    "swallowstailMate",
    "triangleMate",
    "cornerMate",
    "blindSwineMate",
    "balestraMate",
    "enPassant",
    "castling",
    "collinearMove",
    "queenEndgame",
    "bishopEndgame",
    "knightEndgame",
    "mateIn4",
    "mateIn5",
}


def get_bucket_index(rating: int) -> int:
    for idx, (low, high) in enumerate(RATING_BUCKETS):
        if low <= rating <= high:
            return idx
    return len(RATING_BUCKETS) - 1


def push_top_k(heap: list[tuple[int, str, str, str, int, int, str]], item: tuple, k: int) -> None:
    if len(heap) < k:
        heapq.heappush(heap, item)
    elif item[0] > heap[0][0]:
        heapq.heapreplace(heap, item)


def build_database(input_zst: Path, output_db: Path, target_count: int) -> None:
    if not input_zst.exists():
        raise FileNotFoundError(f"Input dataset not found: {input_zst}")

    output_db.parent.mkdir(parents=True, exist_ok=True)
    if output_db.exists():
        output_db.unlink()

    start_time = time.time()
    print(f"Streaming {input_zst} -> target {target_count:,} puzzles...")

    proc = subprocess.Popen(
        ["zstd", "-dc", str(input_zst)],
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        text=True,
        encoding="utf-8",
        errors="replace",
        bufsize=1024 * 1024,
    )
    assert proc.stdout is not None

    reader = csv.reader(proc.stdout)
    header = next(reader)
    col_idx = {name: i for i, name in enumerate(header)}

    idx_id = col_idx["PuzzleId"]
    idx_fen = col_idx["FEN"]
    idx_moves = col_idx["Moves"]
    idx_rating = col_idx["Rating"]
    idx_rd = col_idx["RatingDeviation"]
    idx_pop = col_idx["Popularity"]
    idx_plays = col_idx["NbPlays"]
    idx_themes = col_idx["Themes"]

    # Per-theme min-heaps to guarantee every theme is represented
    theme_cap = max(1200, target_count // 120)
    theme_heaps: dict[str, list[tuple[int, str, str, str, int, int, str]]] = defaultdict(list)

    # Per-rating-bucket min-heaps to guarantee smooth difficulty distribution
    bucket_cap = (target_count // len(RATING_BUCKETS)) + 6000
    bucket_heaps: list[list[tuple[int, str, str, str, int, int, str]]] = [
        [] for _ in RATING_BUCKETS
    ]

    total_rows = 0
    accepted_candidates = 0

    for row in reader:
        total_rows += 1
        if len(row) <= idx_themes:
            continue

        try:
            rating = int(row[idx_rating])
            rd = int(row[idx_rd])
            pop = int(row[idx_pop])
            plays = int(row[idx_plays])
        except ValueError:
            continue

        themes_str = row[idx_themes].strip()
        if not themes_str:
            continue

        themes_list = themes_str.split()
        has_rare_theme = any(t in RARE_THEMES for t in themes_list)

        # Quality filter: keep clean, community-validated tactics
        if rd > 110:
            continue
        if has_rare_theme:
            if pop < 40 or plays < 20:
                continue
        else:
            if pop < 65 or plays < 50:
                continue

        accepted_candidates += 1
        puzzle_id = row[idx_id]
        fen = row[idx_fen]
        moves = row[idx_moves]

        # Composite quality score prioritizing high popularity, solid play count, low RD
        score = (pop * 10000) + min(plays, 5000) - (rd * 20)
        entry = (score, puzzle_id, fen, moves, rating, pop, themes_str)

        b_idx = get_bucket_index(rating)
        push_top_k(bucket_heaps[b_idx], entry, bucket_cap)

        for theme in themes_list:
            push_top_k(theme_heaps[theme], entry, theme_cap)

        if total_rows % 1_000_000 == 0:
            elapsed = time.time() - start_time
            print(f"  Scanned {total_rows:,} rows ({accepted_candidates:,} candidates) in {elapsed:.1f}s")

    proc.wait()
    if proc.returncode != 0:
        err = proc.stderr.read() if proc.stderr else ""
        raise RuntimeError(f"zstd decompression failed ({proc.returncode}): {err}")

    print(
        f"Finished scan: {total_rows:,} total rows, {len(theme_heaps)} unique themes discovered."
    )

    selected: dict[str, tuple[int, str, str, str, int, int, str]] = {}

    # Step 1: Guarantee theme coverage (rarest themes first so their quotas are reserved)
    themes_by_rarity = sorted(theme_heaps.keys(), key=lambda t: len(theme_heaps[t]))
    for theme in themes_by_rarity:
        items = sorted(theme_heaps[theme], key=lambda x: x[0], reverse=True)
        # Keep up to 1,500 top puzzles per theme (all of them if fewer exist)
        per_theme_quota = min(len(items), 1500)
        taken = 0
        for item in items:
            pid = item[1]
            if pid not in selected:
                selected[pid] = item
                taken += 1
            elif taken < per_theme_quota:
                taken += 1
            if taken >= per_theme_quota or len(selected) >= target_count:
                break

    print(f"After theme guarantee pass: {len(selected):,} puzzles selected.")

    # Step 2: Fill remaining budget evenly across all rating buckets (round-robin)
    sorted_buckets = [
        sorted(h, key=lambda x: x[0], reverse=True) for h in bucket_heaps
    ]
    bucket_ptrs = [0] * len(sorted_buckets)

    while len(selected) < target_count:
        progressed = False
        for b_idx, items in enumerate(sorted_buckets):
            ptr = bucket_ptrs[b_idx]
            while ptr < len(items) and items[ptr][1] in selected:
                ptr += 1
            if ptr < len(items):
                item = items[ptr]
                selected[item[1]] = item
                ptr += 1
                progressed = True
            bucket_ptrs[b_idx] = ptr
            if len(selected) >= target_count:
                break
        if not progressed:
            break

    final_puzzles = list(selected.values())
    final_puzzles.sort(key=lambda x: (x[4], x[1]))  # sort by rating, id for compact B-tree locality
    print(f"Writing {len(final_puzzles):,} puzzles to SQLite: {output_db}")

    conn = sqlite3.connect(str(output_db))
    conn.execute("PRAGMA page_size = 4096;")
    conn.execute("PRAGMA journal_mode = OFF;")
    conn.execute("PRAGMA synchronous = OFF;")
    conn.execute("PRAGMA temp_store = MEMORY;")

    conn.executescript(
        """
        CREATE TABLE puzzles (
            uid INTEGER PRIMARY KEY,
            lichess_id TEXT NOT NULL,
            fen TEXT NOT NULL,
            moves TEXT NOT NULL,
            rating INTEGER NOT NULL,
            popularity INTEGER NOT NULL,
            themes TEXT NOT NULL
        );

        CREATE TABLE themes (
            id INTEGER PRIMARY KEY,
            slug TEXT UNIQUE NOT NULL,
            puzzle_count INTEGER NOT NULL DEFAULT 0
        );

        CREATE TABLE puzzle_themes (
            theme_id INTEGER NOT NULL,
            rating INTEGER NOT NULL,
            puzzle_uid INTEGER NOT NULL,
            PRIMARY KEY (theme_id, rating, puzzle_uid)
        ) WITHOUT ROWID;
        """
    )

    all_themes = sorted(theme_heaps.keys())
    theme_to_id = {slug: i + 1 for i, slug in enumerate(all_themes)}
    theme_counts: dict[int, int] = defaultdict(int)

    puzzle_rows = []
    puzzle_theme_rows = []

    for uid, (_, pid, fen, moves, rating, pop, themes_str) in enumerate(final_puzzles, start=1):
        puzzle_rows.append((uid, pid, fen, moves, rating, pop, themes_str))
        for slug in themes_str.split():
            tid = theme_to_id[slug]
            theme_counts[tid] += 1
            puzzle_theme_rows.append((tid, rating, uid))

    conn.executemany(
        "INSERT INTO puzzles (uid, lichess_id, fen, moves, rating, popularity, themes) VALUES (?, ?, ?, ?, ?, ?, ?)",
        puzzle_rows,
    )
    conn.executemany(
        "INSERT INTO themes (id, slug, puzzle_count) VALUES (?, ?, ?)",
        [(tid, slug, theme_counts[tid]) for slug, tid in theme_to_id.items()],
    )
    conn.executemany(
        "INSERT INTO puzzle_themes (theme_id, rating, puzzle_uid) VALUES (?, ?, ?)",
        puzzle_theme_rows,
    )

    conn.execute("CREATE INDEX idx_puzzles_rating ON puzzles(rating);")
    conn.execute("CREATE UNIQUE INDEX idx_puzzles_lichess_id ON puzzles(lichess_id);")
    conn.commit()
    conn.execute("VACUUM;")
    conn.commit()
    conn.close()

    size_mb = output_db.stat().st_size / (1024 * 1024)
    elapsed = time.time() - start_time
    print(f"Done in {elapsed:.1f}s! Output DB: {output_db} ({size_mb:.2f} MB), {len(final_puzzles):,} puzzles.")


def main() -> int:
    parser = argparse.ArgumentParser(description="Build offline SQLite chess puzzle database.")
    parser.add_argument(
        "--input",
        type=Path,
        default=Path("scripts/data/lichess_db_puzzle.csv.zst"),
        help="Path to lichess_db_puzzle.csv.zst",
    )
    parser.add_argument(
        "--output",
        type=Path,
        default=Path("app/src/main/assets/puzzles.db"),
        help="Output SQLite database path",
    )
    parser.add_argument(
        "--limit",
        type=int,
        default=250_000,
        help="Number of curated puzzles to include (default: 250000)",
    )
    args = parser.parse_args()
    build_database(args.input, args.output, args.limit)
    return 0


if __name__ == "__main__":
    sys.exit(main())
