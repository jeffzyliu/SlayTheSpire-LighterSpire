"""Print the runs RUNS_DIR/bench-SET-ROUND of bench.sh as a Markdown table: the median of the rounds, and their range."""
import statistics
import sys
from pathlib import Path


def usage(path):
    return {k: float(v) for k, v in (line.split() for line in path.read_text().splitlines())}


def measure(out):
    a, b = usage(out / "usage-start.txt"), usage(out / "usage-end.txt")
    wall = (b["wall_ns"] - a["wall_ns"]) / 1e9
    frames = [int(line.split(",")[0]) / 1e6 for line in (out / "frames.csv").read_text().splitlines()]
    loading, playing = frames[:100], frames[100:]  # act 1 loads in one long frame at the start
    return {
        "processor power, W": (b["energy_nj"] - a["energy_nj"]) / 1e9 / wall,
        "processor use, % of one core": 100 * (b["cpu_ns"] - a["cpu_ns"]) / 1e9 / wall,
        "loading act 1, ms": max(loading),
        "frames over 20 ms": sum(ms > 20 for ms in playing),
        "frames per second": 1000 * len(playing) / sum(playing),
        "memory at the end, MB": b["footprint_bytes"] / 1e6,
    }


def cell(values):
    digits = 3 if max(values) < 10 and any(v % 1 for v in values) else 0
    return f"{statistics.median(values):.{digits}f} ({min(values):.{digits}f}-{max(values):.{digits}f})"


runs = {s: [measure(d / "out") for d in sorted(Path(sys.argv[1]).glob(f"bench-{s}-*"))] for s in ("without", "with")}
print("| | " + " | ".join(f"{s} ({len(r)} runs)" for s, r in runs.items()) + " |\n|---|---|---|")
for metric in runs["with"][0]:
    print(f"| {metric} | " + " | ".join(cell([m[metric] for m in r]) for r in runs.values()) + " |")
