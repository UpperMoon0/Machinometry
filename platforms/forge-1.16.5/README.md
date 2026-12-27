# Machinometry for Minecraft 1.16.5

This port targets Forge 36.2.42 using the 1.16.5 official mappings. It emits Java 8 bytecode. Install both JDK 8 and JDK 17 before building with the repository wrapper. ForgeGradle uses JDK 8 for legacy tooling and JDK 17 compiles the mod with `--release 8`.

From the repository root run `./gradlew --no-daemon -p platforms/forge-1.16.5 test build`. The output goes to `platforms/forge-1.16.5/build/libs/`.

## Instruments

Insert Item, Fluid and Energy Flow Meters in line. The front is the output. Push into the back or pull from the front. Only accepted, executed transfers enter the rolling one-second and ten-second statistics. Disconnecting the storage makes the transfer port reject requests. The cumulative count is saved per meter. Nominal flow scales are 64 items, 1,000 mB and 1,000 FE per second.

Inventory, Tank and Energy Gauges read the capability facing the back of the gauge. Their scale uses the capacity reported by the attached handler. Item capacity sums slot limits. Filtered or nonstackable items may fill an inventory before the reported capacity is reached.

Use an empty hand to inspect. Sneak and use to cycle alarm thresholds. Zero disables the alarm. Comparators track the reading across the dial scale. A missing source hides the needle. The recipes substitute gold for the copper ingredient absent from vanilla 1.16.5.

## Integration API

Register a `ProbeBlock` with an `Instrument` and a `Provider` during Forge block registration. The shared tile type collects the registered probes before tile registration. Providers receive a `ServerWorld`, the loaded target `BlockPos` and the target side facing the probe. Return `Reading.unavailable()` on disconnect and `Reading.of(value, capacity)` for a valid snapshot.

## Runtime check

Run `./gradlew --no-daemon -p platforms/forge-1.16.5 -Psmoke runClient` on a graphics-capable runner. The test creates a disposable world under `build/smoke` and shuts down on success. It puts a meter and a gauge on opposite sides of a chest. It checks simulation, partial acceptance, rejection, the saved total, the gauge value and removal of the chest. Require both `MACHINOMETRY_FORGE_1165_TRANSFER_PASS` in the server output and clean process exit.

The same fixture supports `-Psmoke runServer` with a disposable, already authorized dedicated server under `build/server-smoke`. Keep test worlds isolated because the fixture places blocks near spawn. Neither test entry point is included in distribution JARs.
