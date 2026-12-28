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


def check(log):
    seen = {}
    for key, value, capacity in re.findall(
        r"RIG (\S+) Reading\[value=([^,]+), capacity=([^,]+), available=true(?:, warming=false)?\]", log
    ):
        seen[key] = Decimal(value), Decimal(capacity)
    if seen != EXPECTED or "RIG inserted 4000" not in log:
        raise ValueError(f"Unexpected machine readings {seen}")
    for name in ("panel200.png", "panel300.png"):
        if not any("screenshot.success" in line and name in line for line in log.splitlines()):
            raise ValueError(f"No screenshot confirmation for {name}")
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
        if bool(probes) != bool(row["packets"]) or bool(probes) != bool(row["payload"]):
            raise ValueError(f"Unexpected synchronization traffic in sample {row}")
    return rows


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("log", type=Path, help="Gradle runClient console output")
    rows = check(parser.parse_args().log.read_text(errors="replace"))
    print("probes  mean ms  p95 ms     fps   heap MiB  packets  payload B per 100 ticks")
    for row in rows:
        print("{probes:6} {meanMs:8} {p95Ms:7} {fps:7} {heapMiB:10} {packets:8} {payload:8}".format(**row))
