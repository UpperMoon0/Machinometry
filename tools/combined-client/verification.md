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
