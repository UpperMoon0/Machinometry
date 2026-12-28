# Physical probe API

An integration registers each block and matching item under its own namespace.
The block is a ProbeBlock. Its Instrument supplies a namespaced ID, native
unit and positive nominal scale. Its Provider samples a loaded adjacent target
on the logical server. The side points from the target to the display. Do
not request chunks, insert nodes or mutate machines during a sample.

A Reading preserves the signed value. Reading.of(value, capacity) uses the
reported capacity as the scale. When no capacity is known, Reading.of(value)
uses the nominal scale. Missing or ambiguous data returns Reading.unavailable().
Only a successful reading of zero belongs at the zero mark. The analog output
is floor(15 × min(1, magnitude / scale)). Alarms compare the original magnitude
to the threshold without quantizing it first.

Place on the target face. Right-click for the current reading and mean of up
to 60 consecutive samples. Sneak and use an empty hand to change the alarm
in 10% steps. It starts at 100% and cycles through disabled and 10–100%.
The threshold persists. The history resets after a disconnect or reload.
The default interval is ten game ticks. Providers can choose a shorter
interval for measurements that require it.

NetworkSamples shares immutable snapshots across observers. Resolve the
current source before each read. Never retain the source inside the snapshot.
Use invalidate on lifecycle events for in-place topology changes. Distinct
instances are always sampled independently even if their logical IDs match.

Models face north, with the dial centered at (8,8,2) and a four-pixel needle.
Provide facing and powered variants. The needle sweeps 240 degrees clockwise.
The renderer hides unavailable readings. The camera must face the front
half of the instrument and be closer than 32 blocks for the needle to draw.
The numeric legend is visible within nine blocks. From 1.20.1 onward the
renderer draws just the front surfaces of the moving pointer and hub from
12 blocks away. The housing, alarm and needle angle remain unchanged.

## Candidate builds

Each platform publishes com.nstut:machinometry-<loader>-<minecraft>:0.1.0
with publishToMavenLocal. Production publication requires the reviewed Maven
transport and acceptance of the actual loader JAR.

The six instruments and native probe API are built per loader. Use Java 8
with the module wrapper for Forge 1.12.2 and Java 17 with an installed Java 8
toolchain for Forge 1.16.5. Use Java 17 for 1.20.1 and Java 21 for 1.21.1.
The 26.1.2 and 26.2 modules use Java 25 and their own Gradle 9 wrappers.
The two 26.x releases share the probe implementation and loader adapters.
Run each module separately. Runtime tests use the smoke property on legacy
Forge and gameTests on 26.x. Omit these properties for distribution.

## Linking panels

Call `receiver.mirrorFrom(source)` on the server thread after both integration
probes have been placed. It returns false for an unloaded or detached probe,
a different instrument ID, an existing receiver, a cross-dimension link, a
self-link, or a distance above 64 blocks. The association survives save/load.
The source keeps a private installation ID. Replacing a source or turning it
into a receiver invalidates its old links. Rebind through the compass.

A receiver reads the last immutable sample on its normal staggered schedule.
It never invokes the target adapter or loads a source chunk. Treat the value
as a copy for display or automation. Do not sum a receiver with its source.
