# Gauge Configurator acceptance run

NeoForge 1.21.1, foundation binary from `1220f37`, Create `00d39c8`, Applied Energistics `83dcabe`, Mekanism `6f952ad` and Refined Storage `a0eeb29`. See the [fixture and limits](README.md) for reproduction. The combined installation included JEI, OpenUI and CC: Tweaked. The renderer was Mesa llvmpipe with two rendering threads on the cloud worker.

All 12 required dedicated-server tests passed. These included 121 same-type copies, 726 housing poses and all 64 output masks with adjacent redstone lamps. The integrated client changed an 80% alarm with hysteresis 5 and outputs north and up. The east-facing copy selected east and up in Relative mode and retained north and up in Absolute mode. The check inspected the saved rule on the server after each paste. The binary alarm screen check covered opening, visible controls and Cancel.

The separate machine panel reported −16 RPM, one occupied drive bay out of ten, 508 of 1,024 bytes, zero busy CPUs out of one, 32,000 of 64,000 mB of chemical and one active storage node.

## Paired samples

| Machines | Gauges | Available | Mean ms | p95 ms | FPS | Heap MiB | Updates | Payload bytes |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 10 | 0 | 0 | 3.448 | 7.527 | 22.82 | 709.7 | 0 | 0 |
| 10 | 10 | 10 | 4.071 | 9.347 | 20.25 | 709.7 | 22 | 2050 |
| 100 | 0 | 0 | 2.232 | 4.378 | 32.30 | 710.5 | 0 | 0 |
| 100 | 100 | 100 | 4.550 | 9.489 | 22.27 | 710.7 | 230 | 21434 |
| 1000 | 0 | 0 | 2.924 | 4.286 | 18.58 | 715.9 | 0 | 0 |
| 1000 | 1000 | 1000 | 4.599 | 10.778 | 8.30 | 719.0 | 2180 | 203166 |

Each sample covers 100 ticks. The total JVM heap includes client and server. Update payloads exclude transport framing and ordinary world traffic. Server timings and client frame rates share the same CPU. At 1,000 machines the 1,000-gauge wall more than halved the frame rate. This is a rendering performance concern. Repeat the workload on a hardware renderer and profile visible housing geometry and live pointers separately before attributing the cost to either one.

This run does not cover every upstream machine, every loader, remote multiplayer or the full guide catalogue.

## Follow-up on instrument consistency

The isolated integration runs below used the prior pinned foundation candidate. The combined rerun used foundation code from `26ecb0c` and the same integration binaries as the first run. The later guide and benchmark builds include the AE2 page changes in `f50afe1` and keep the output receiver visible in Ponder. These runs do not establish a single release candidate across the entire support matrix.

| Dedicated server | Create | Mekanism | AE2 | Refined Storage |
|---|---:|---:|---:|---:|
| Forge 1.20.1 | 16 | 15 | 4 | 3 |
| NeoForge 1.21.1 | 17 | 15 | 4 | 2 |

Each entry is a count of required tests passed with that host. On NeoForge 1.21.1 the combined server passed all 14 tests, including six-sided computer access, display and averaging metadata across 121 instruments, mixed AE2 fluid and item requests, duplicate observers, inaccessible drive bays and partial chemical delivery across three tube branches.

The separate two-client run used foundation SHA-256 `d46896cfde53022f8518916e042a435e1331cd10b2c7444e4cf26394ae3db660`. The guest saw the initial six values, a change from 32,000 to 33,000 mB, a full tank with an alarm, an unavailable target and a valid zero after replacement. After the gauge itself was removed and restored from NBT, the guest opened its menu and confirmed north and up, pulse, hold, 73%, 4% hysteresis and 9 ticks. This covers live block recreation within one server session.

Foundation game checks passed on Fabric 26.1.2 and 26.2 (six tests each) and NeoForge 26.1.2 and 26.2 (two each). Forge 1.12.2 and 1.16.5 clients passed the transfer and CC checks. The 1.12.2 client also passed the OpenComputers check. These tests cover selected paths. Their counts do not imply equivalent feature coverage on different loaders.

### Follow-up frame timings

The software renderer used the same paired wall workload as above. Each row gives milliseconds for tick and frame timings. A frame interval includes all work between two render completions.

| Machines | Gauges | Mean tick | p95 tick | Max tick | FPS | p95 frame | Max frame | MiB | Updates | Bytes |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 10 | 0 | 2.060 | 3.749 | 9.014 | 38.08 | 39.265 | 43.796 | 710.0 | 0 | 0 |
| 10 | 10 | 2.247 | 4.496 | 6.828 | 37.03 | 37.526 | 44.358 | 711.1 | 21 | 1957 |
| 100 | 0 | 1.896 | 3.312 | 10.948 | 37.91 | 36.385 | 47.986 | 710.8 | 0 | 0 |
| 100 | 100 | 8.600 | 9.279 | 371.882 | 21.36 | 70.179 | 662.476 | 711.0 | 226 | 21060 |
| 1000 | 0 | 2.978 | 8.236 | 15.254 | 18.93 | 64.644 | 85.969 | 716.2 | 0 | 0 |
| 1000 | 1000 | 4.811 | 8.528 | 32.991 | 8.20 | 162.071 | 180.802 | 718.2 | 2200 | 205022 |

The 100-instrument run included a 662 ms frame and a 372 ms tick. This sample cannot establish the cause. At 1,000 gauges the paired client lost more than half its frame rate. The transform cache preserved the output of 6,150 needle poses and normals in the NeoForge test, but this run showed no clear frame rate improvement over the earlier run.

### Guide and benchmark binaries

The following SHA-256 values identify the five NeoForge 1.21.1 binaries used for the connected inline lessons and frame measurements.

```text
e9e98624cecf70537bc7cd4b69f8cc7ffe984121f38ab59a70ba80480d7177e2 machinometry-ae2-neoforge-1.21.1-0.0.1.jar
69330da16e6e2757b03fe9800e581ca0d276e1abbeecb7ff6b9ca873c72a06ee machinometry-create-neoforge-1.21.1-0.0.1.jar
db48a7d22c0d264d8a183501d765714b3c3e74a9c59013e4e7f48c49d7dc7cb8 machinometry-mekanism-neoforge-1.21.1-0.0.1.jar
9bad5374bbaaf03f2494140cabb8e194001c18464397ce141094e42073883618 machinometry-neoforge-1.21.1-0.1.0.jar
8258178fca8a926f4372036209d42bb60740e67edee921eee8682a1365db20e6 machinometry-refined-storage-neoforge-1.21.1-0.0.1.jar
```

### Guide checks

The NeoForge client checked the guide routes for 121 instruments, opened 90 Ponder scenes and captured those scenes plus three GuideME pages. A follow-up run used foundation SHA-256 `adb35b8b14f53a7062109a2edae107ca11fa1411057fa8b972404739fed32235` with the same four integrations. It rechecked all routes and captured two stages of nine lessons after correcting the hopper example. The item meter shows three deliveries in one second, consistent with a hopper transferring on ticks 0, 8 and 16. The inspection checked the title, instrument ID, renderer and example reading. These are staged tutorial values. The machine tests above exercise actual transfers.

- Inline Ponder scenes show both endpoints at the final reading for [items](../../docs/examples/ponder-item_flow_meter.png), [fluids](../../docs/examples/ponder-fluid_flow_meter.png) and [energy](../../docs/examples/ponder-energy_flow_meter.png).
- Mekanism examples show a [half-full tank](../../docs/examples/ponder-chemical_tank.png), [tube network](../../docs/examples/ponder-chemical_flow.png) and [Induction Matrix](../../docs/examples/ponder-matrix_output_fe.png).
- The [combined machine panel](../../docs/examples/readings.png) shows readings from the operating test world.

This pass inspected representative captures manually. It did not check every frame, every translation or every upstream machine setup.

### Diagnostic repeat

A further pair of runs required each measured AE2 drive to accept eight iron ingots every ten ticks and sampled packet and payload counters under one lock. Both passed. The first disabled the dynamic dial layer in the test fixture. The second enabled it normally. Each run included its own uninstrumented baseline.

| Machines | Diagnostic baseline FPS | Housings and updates FPS | Normal baseline FPS | Full gauges FPS | Full gauges mean tick ms | Full gauges p95 frame ms |
|---:|---:|---:|---:|---:|---:|---:|
| 10 | 32.09 | 41.98 | 40.70 | 35.64 | 2.738 | 38.334 |
| 100 | 41.19 | 34.64 | 38.62 | 31.00 | 2.556 | 45.676 |
| 1,000 | 22.60 | 9.90 | 16.93 | 7.93 | 4.936 | 155.185 |

The 1,000-gauge slowdown persists without dynamic dials. The variation in baseline FPS prevents isolating a precise cost from the two runs. The earlier 100-gauge stall did not recur under that load, although even baseline samples had occasional stalls. Independent and shared-network workloads, housing geometry and hardware rendering still need separate profiling.

### Remaining coverage

See [the later matrix run](matrix.md) for expanded machine, network, legacy interface and six-direction coverage.

| Tracker | Still needed for acceptance |
|---|---|
| Foundation #3–5 | Repeat the full contract with one final binary per loader, compare every automation surface against the same tick and verify restart, permission and network changes. |
| Foundation #6–7 | Check six-face interaction in each host, pause and replay, and simultaneous input and output under load. Profile the high-density wall on hardware. |
| Foundation #8–9 | Verify every editor layout, tooltip and lesson across versions, including legacy fallback controls. |
| Create #2 | Cross-check the powered display, goggles and pump delivery under changing pressure and restricted destinations. |
| Mekanism #2 | Extend the tube fixture to energy cables and changing network membership across chemical generations. |
| AE2 #2 | Add separate subnetworks, protected grids, voiding and active crafting to the mixed inventory fixture. |
| Refined Storage #2 | Compare protected external storage, unlimited disks and active crafting across the legacy and modern APIs. |
