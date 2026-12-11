#!/usr/bin/env python3
"""Compare recordings produced by LeafMsptSampler; see performance/README.md."""

import argparse
import csv
import json
import statistics
import sys
from pathlib import Path


def read_recording(path: Path, discard_windows: int) -> tuple[list[float], int]:
    if discard_windows < 0:
        raise ValueError("discard_windows must be non-negative")
    values = []
    windows = set()
    with path.open(newline="", encoding="utf-8") as stream:
        reader = csv.DictReader(stream)
        if not reader.fieldnames or not {"window", "tick_ns"}.issubset(reader.fieldnames):
            raise ValueError(f"{path}: expected CSV columns window,tick_ns")
        for line, row in enumerate(reader, start=2):
            try:
                window = int(row["window"])
                nanos = int(row["tick_ns"])
            except (ValueError, TypeError, KeyError) as exc:
                raise ValueError(f"{path}:{line}: invalid sample") from exc
            if window < 0 or nanos <= 0 or nanos > 2**63 - 1:
                raise ValueError(f"{path}:{line}: window must be non-negative and tick_ns a positive 64-bit integer")
            if window >= discard_windows:
                windows.add(window)
                values.append(nanos / 1_000_000.0)
    if not values:
        raise ValueError(f"{path}: no samples remain after discarding warmup windows")
    return values, len(windows)


def percentile(sorted_values: list[float], fraction: float) -> float:
    position = (len(sorted_values) - 1) * fraction
    lower = int(position)
    upper = min(lower + 1, len(sorted_values) - 1)
    return sorted_values[lower] + (sorted_values[upper] - sorted_values[lower]) * (position - lower)


def summarize(values: list[float], windows: int) -> dict:
    ordered = sorted(values)
    return {
        "samples": len(values),
        "windows": windows,
        "mean_ms": statistics.fmean(values),
        "median_ms": statistics.median(values),
        "p95_ms": percentile(ordered, 0.95),
        "p99_ms": percentile(ordered, 0.99),
        "max_ms": ordered[-1],
    }


def compare(baseline: dict, candidate: dict) -> dict:
    return {
        key.removesuffix("_ms") + "_change_percent": (candidate[key] / baseline[key] - 1.0) * 100.0
        for key in ("mean_ms", "median_ms", "p95_ms", "p99_ms", "max_ms")
    }


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("baseline", type=Path)
    parser.add_argument("candidate", type=Path)
    parser.add_argument("--discard-windows", type=int, default=0, help="discard window IDs below this value from both recordings")
    args = parser.parse_args()
    try:
        baseline_values, baseline_windows = read_recording(args.baseline, args.discard_windows)
        candidate_values, candidate_windows = read_recording(args.candidate, args.discard_windows)
        baseline = summarize(baseline_values, baseline_windows)
        candidate = summarize(candidate_values, candidate_windows)
    except (OSError, ValueError, csv.Error) as exc:
        print(f"error: {exc}", file=sys.stderr)
        return 2
    print(json.dumps({
        "note": "Window samples can overlap or have gaps; this is descriptive, not a significance test. Negative change means lower tick time.",
        "discard_windows": args.discard_windows,
        "baseline": baseline,
        "candidate": candidate,
        "change": compare(baseline, candidate),
    }, indent=2))
    return 0


if __name__ == "__main__":
    sys.exit(main())
