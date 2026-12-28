# Factory and placement checks

The isolated add-on runs load the published layout of a local candidate
from Machinometry `38e4e7d`. Each add-on uses a pinned JAR, including the
legacy development mappings where required. The foundation checks build
from the working tree. The later changes to dial contrast and the legacy
client animation clock are client-only. These results describe the scenarios
below. They do not certify every instrument on every host.

## Combined server and client on NeoForge 1.21.1
The combined rerun and benchmarks used the rebuilt foundation JAR with SHA-256
`99972ee4945dba81965bbf8bf2bc47248a005d9e05eeef3d8466dc94cc8c388a`.

The dedicated server completed 18 required GameTests with all five mods.
The additional fixtures cover the following cases.

* **AE2 topology.** Two drives share power through quartz fiber while
  reporting separate item activity. Replacing the fiber with glass cable
  merges the grids. Reinstalling it isolates them again. Grid identity and
  the resulting readings are checked at each stage.
* **AE2 crafting.** A live crafting CPU pauses and resumes work on an order
  of 64 planks. The test checks the job gauges during work and at completion.
* **Refined Storage access.** Insert 17 items before locking the network.
  During restricted access another 43 enter storage. Gauges lose their
  readings. After unlocking, the next 9 items count without replaying
  traffic observed while access was restricted.
* **Refined Storage crafting.** Keep a processing job blocked while a
  second order produces 128 planks. The active count returns from two to
  one, then to zero after cancellation. The test checks the returned
  ingredient and rejects spurious output.

In the combined client each of the three inline resources was sampled in
six directions at idle, half and full rate, then idle again. All 72
readings matched and all 12 frames were saved. Full-rate examples show
[up and north](../../docs/examples/inline-0.png),
[down and south](../../docs/examples/inline-1.png) and
[west and east](../../docs/examples/inline-2.png).
Run `python3 check.py inline.log` to validate a complete capture log.

## Isolated integrations

| Loader and Minecraft | Create | Mekanism | AE2 | Refined Storage |
|---|---|---|---|---|
| Forge 1.12.2 | client | client | client | client |
| Forge 1.16.5 | client | client | client | client |
| Fabric 1.20.1 | 9* | — | 4 | — |
| Forge 1.20.1 | 16 | 15 | 4 | 3 |
| Fabric 1.21.1 | — | — | — | 2 |
| NeoForge 1.21.1 | 17 | 15 | 4 | 2 |
| Fabric 26.1.2 | — | — | — | 2 |
| NeoForge 26.1.2 | — | — | — | 2 |

Numbers count passing project GameTests. Vanilla defaults are excluded.
A dash means there was no add-on target in this run. Both 26.2 foundation
targets are tested separately. Of 21 add-on runs, 20 finished green.

\* On Fabric 1.20.1 the combined Create task remained red. Comparing the
XML case names with a control without either Machinometry mod found the
same 60 upstream tests and nine additional passing factory tests.
`TestItems.attributeFilters` missed a brass block and
`TestFluids.thresholdSwitch` saw a lit lamp at tick 401 in both runs.
The control passed 58/60 and the combined run passed 67/69.

Legacy entries ran inside integrated client worlds. AE2 checks included
simultaneous item and fluid transfers, partial drains, rate expiry, drive
removal and crafting. Refined Storage exercised transfers and crafting.
Create checks included live shaft rotation. Mekanism exercised factories,
tanks and transmission branches. The 1.12.2 Generators run included laser
ignition and a turbine. The 1.16.5 fixture seeded a burning fusion reactor
and checked its mass balance, and also exercised an SPS.

## Foundation

Fabric 1.20.1 and 1.21.1, Forge 1.20.1 and NeoForge 1.21.1 each passed
both [panel tests](../../shared/gameTest/README.md). Both Fabric 26.x
targets passed five project tests each.

The legacy clients opened OpenUI 0.0.20 by right-clicking an Inventory
Gauge attached to a chest. The fixture checked intermediate needle
positions between empty and 1,152 items. The legacy screenshots cover
a north-facing placement.

| Minecraft | Filled gauge | OpenUI |
|---|---|---|
| Forge 1.12.2 | [Dial](../../docs/examples/forge-1.12.2-filled.png) | [Settings](../../docs/examples/forge-1.12.2-settings.png) |
| Forge 1.16.5 | [Dial](../../docs/examples/forge-1.16.5-filled.png) | [Settings](../../docs/examples/forge-1.16.5-settings.png) |

Without OpenUI, the same interaction opened
[GuiChest on Forge 1.12.2](../../docs/examples/forge-1.12.2-fallback.png)
and [ChestScreen on Forge 1.16.5](../../docs/examples/forge-1.16.5-fallback.png).
Both clients repeated the transfer and sweep checks.

NeoForge 26.1.2 and 26.2 each passed one foundation test plus the vanilla
default. The eight modern foundation targets therefore passed 20 project
GameTests in total. Coverage differs by loader. Client tests on legacy
versions do not establish six-face visual parity with NeoForge 1.21.1.

## Rendering measurements

NeoForge 1.21.1 integrated worlds on Mesa llvmpipe at 1280 × 800, with
normal moving pointers. Each stage measured 100 ticks after warmup and
passed the duration, complete-frame and live-grid checks in `check.py --timings`.
Each row pairs the same machine wall before and after installing instruments.
The first two runs used 2, 20 and 200 independent ME grids. The third used
2, 8 and 40 grids. The shared run also enabled Dense Factories.

| Layout | Gauges | Bare FPS | With gauges FPS | Frame p95 ms | Tick mean ms | Tick p95 ms | JVM MiB | Updates | Bytes |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| Standard | 10 | 37.21 | 33.68 | 43.381 | 2.454 | 4.305 | 709.9 | 23 | 2143 |
| Standard | 100 | 36.40 | 24.70 | 60.007 | 3.250 | 6.649 | 710.9 | 228 | 21248 |
| Standard | 1000 | 18.09 | 6.84 | 240.688 | 8.044 | 19.179 | 720.2 | 2216 | 206520 |
| Dense | 10 | 22.69 | 31.45 | 50.923 | 3.424 | 10.140 | 705.1 | 23 | 2143 |
| Dense | 100 | 28.65 | 25.71 | 55.928 | 3.164 | 6.468 | 706.0 | 230 | 21434 |
| Dense | 1000 | 13.04 | 7.37 | 204.606 | 5.483 | 10.777 | 713.3 | 2300 | 214332 |
| Dense shared | 10 | 34.70 | 21.63 | 82.165 | 4.573 | 13.490 | 703.2 | 22 | 2050 |
| Dense shared | 100 | 22.12 | 28.05 | 49.028 | 2.904 | 7.294 | 704.1 | 226 | 21104 |
| Dense shared | 1000 | 15.53 | 6.58 | 295.575 | 6.879 | 17.049 | 711.0 | 2080 | 201668 |

All instrumented rows had a reading from every gauge. Updates count
instrument packets and bytes exclude transport framing. Heap covers the
whole JVM. The shared 1,000-gauge stage had a maximum tick of 142.626 ms.

Dense Factories combines coplanar faces. It reduces the five repeated
housings from 583 to 459 quads and all 122 eligible models from 14,321 to
10,905. Comparing both states where applicable matched all 456,828 surface
texels across 241 model states. Dynamic readouts and ports were retained.

The control FPS varied substantially between runs. At 1,000 gauges the
frame rate remained low in every run. The results establish the geometric
reduction, but a repeatable speedup and hardware performance remain open.
