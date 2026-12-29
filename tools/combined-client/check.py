"""Validate a complete integrated client run and summarize the paired samples."""

import argparse
from decimal import Decimal
from pathlib import Path
import re

EXPECTED = {
    "machinometry_create:precision_tachometer": (-16, 0),
    "machinometry_ae2:cell_occupancy": (1, 10),
    "machinometry_ae2:storage_bytes": (508, 1024),
    "machinometry_ae2:cpu_usage": (0, 1),
    "machinometry_mekanism:chemical_tank": (32000, 64000),
    "machinometry_refined_storage:node_activity": (1, 1),
}


def check(log, timings=False):
    seen = {}
    for key, value, capacity in re.findall(
        r"RIG (\S+) Reading\[value=([^,]+), capacity=([^,]+), available=true(?:, warming=false)?\]", log
    ):
        seen[key] = Decimal(value), Decimal(capacity)
    if seen != EXPECTED or "RIG inserted 4000" not in log:
        raise ValueError(f"Unexpected machine readings {seen}")
    for name in ("panel200.png", "panel300.png", "wall1000.png"):
        if not any("screenshot.success" in line and name in line for line in log.splitlines()):
            raise ValueError(f"No screenshot confirmation for {name}")
    grids = [int(n) for n in re.findall(r"^RIG grid count (\d+)$", log, re.M)]
    modes = re.findall(r"^RIG sharedGrids (true|false)$", log, re.M)
    if timings or "RIG sharedGrids" in log:
        if len(modes) != 1:
            raise ValueError(f"Expected one grid mode marker, saw {modes}")
        expected = [2, 2, 8, 8, 40, 40] if "RIG sharedGrids true" in log else [2, 2, 20, 20, 200, 200]
        if grids != expected:
            raise ValueError(f"Wrong ME grid topology {grids}, expected {expected}")
    rows = []
    for line in log.splitlines():
        if line.startswith("BENCH "):
            rows.append({k: Decimal(v) for k, v in re.findall(r"(\w+)=([\d.]+)", line)})
    if len(rows) != 6:
        raise ValueError(f"Expected six benchmark rows, received {len(rows)}")
    for index, row in enumerate(rows):
        count = 10 ** (1 + index // 2)
        probes = count if index % 2 else 0
        if row["machines"] != count or row["probes"] != probes or row["available"] != probes:
            raise ValueError(f"Incomplete instrument panel in sample {row}")
        if not all(row[k] > 0 for k in ("meanMs", "p95Ms", "fps", "heapMiB", "duration")):
            raise ValueError(f"Missing performance measurements in sample {row}")
        if not (row["frameIntervals"] >= 1 and 0 < row["frameP95Ms"] <= row["frameMaxMs"]
                and row["p95Ms"] <= row["tickMaxMs"]):
            raise ValueError(f"Invalid timing distribution in sample {row}")
        if bool(probes) != bool(row["packets"]) or bool(probes) != bool(row["payload"]):
            raise ValueError(f"Unexpected synchronization traffic in sample {row}")
    if timings and not stable(rows):
        raise ValueError("Timing sample too short or overloaded. Rerun on an idle worker.")
    return rows


def stable(rows):
    return all(row["frameIntervals"] >= 20 and 4 <= row["duration"] <= 6 for row in rows)


def check_inline(log):
    captures = re.findall(r"screenshot.success.*?(inline-\d+-\d+\.png)", log)
    names = {f"inline-{p}-{tick}.png" for p in range(3) for tick in (50,100,150,200)}
    if len(captures) != len(names) or set(captures) != names:
        raise ValueError(f"Missing or repeated screenshots {captures}")
    if "RIG inline verified 3 resources, 6 directions, 4 stages" not in log:
        raise ValueError("Incomplete inline inspection")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("log", type=Path, help="Gradle runClient console output")
    parser.add_argument("--timings", action="store_true", help="Reject short samples and too few frames for p95")
    args = parser.parse_args()
    log = args.log.read_text(errors="replace")
    if "RIG inline verified" in log and not args.timings:
        check_inline(log)
        print("72 inline readings verified, 12 captures")
        raise SystemExit(0)
    rows = check(log, args.timings)
    if not stable(rows):
        print("FUNCTIONAL CHECK ONLY | Rerun on an idle worker for timing data.")
    if "RIG sharedGrids true" in log:
        print("Shared ME grid columns")
    if "RIG hidePointers true" in log:
        print("DIAGNOSTIC ONLY | Dynamic dial layer disabled")
    print("probes  mean ms  p95 ms     fps   heap MiB  packets  payload B  frame p95/max ms  tick max ms")
    for row in rows:
        print("{probes:6} {meanMs:8} {p95Ms:7} {fps:7} {heapMiB:10} {packets:8} {payload:8}  {frameP95Ms:8} {frameMaxMs:8} {tickMaxMs:11}".format(**row))
