# Physical probe API

An integration registers each block and matching item under its own namespace.
The block is a ProbeBlock. Its Instrument supplies a namespaced ID, native
unit and positive nominal scale. Its Provider samples a loaded adjacent target
on the logical server. The side points from the target to the display. Do
not request chunks, insert nodes or mutate machines during a sample.

Declare the mounting and scope when creating the instrument. For example, a clamp
can read emissions for an entire transmitter network. An output direction
describes what is counted independently of the redstone face mask.

```java
new MeasurementProfile("clamp", "network", "rate", "output", 0, false)
        .register(instrument);
Housing.register(instrument, HousingModels.boxes(instrument.id()));
```

The last two profile arguments specify the observation window in ticks
(zero when no fixed window is declared) and whether the value is estimated.
The block's sampling interval is independent of the observation window.
Use `Reading.warmingUp()` for an incomplete observation period. A lost
target or denied read must still return `Reading.unavailable()`. Both clear
the series and use the configured missing-reading rule. The [snapshot fields](computers.md#reading-a-snapshot)
expose the difference without reading the target again.

Register the housing before constructing the block. After editing north-facing
models, run `python3 tools/generate_housings.py . ../Machinometry-Create` from
the foundation checkout with the relevant repository paths. Add `--check` to
verify the tables without writing them. Collision boxes exclude clamp details
that extend into the neighboring machine.

A Reading preserves the signed value. Reading.of(value, capacity) uses the
reported capacity as the scale. When no capacity is known, Reading.of(value)
uses the nominal scale. Missing or ambiguous data returns Reading.unavailable().
Only a successful reading of zero belongs at the zero mark. The analog output
is floor(15 × min(1, magnitude / scale)). Percentage alarms compare magnitude and native alarms compare the signed value before quantization. The [redstone controls](redstone.md) can override the analog scale and missing-reading behavior.

Place on the target face. Right-click to open the alarm settings. Select any combination of output sides.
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

## Use Machinometry as a library

Use the binary for the exact Minecraft version and loader. The stable
coordinate is `com.nstut:machinometry-<loader>-<minecraft>:0.1.0`.
For example, a NeoForge 1.21.1 project using ModDevGradle can use the
following Groovy configuration.

```groovy
repositories {
    maven {
        name = 'MachinometryPublicMaven'
        url = uri('https://nstut.cloud/maven')
        content { includeModule 'com.nstut', 'machinometry-neoforge-1.21.1' }
    }
}

dependencies {
    implementation 'com.nstut:machinometry-neoforge-1.21.1:0.1.0'
}
```

For Fabric Loom use `modImplementation` on mapped versions. ForgeGradle
projects should use `implementation fg.deobf(...)`. Declare the
`machinometry` runtime dependency in your loader metadata. Players install
the matching foundation JAR alongside your integration. Keep it separate
from the integration JAR and use the public API without checking out the
foundation sources.

The four integrations accept `-PmachinometryRepository` and
`-PmachinometryVersion` for testing an exact candidate. A candidate keeps
its in-game version while its Maven version includes the source revision.

## Building the foundation

The six instruments and native probe API are built per loader. Use Java 8
with the module wrapper for Forge 1.12.2 and Java 17 with an installed Java 8
toolchain for Forge 1.16.5. Use Java 17 for 1.20.1 and Java 21 for 1.21.1.
The 26.1.2 and 26.2 modules use Java 25 and their own Gradle 9 wrappers.
The two 26.x releases share the probe implementation and loader adapters.
Run each module separately. Runtime tests use the smoke property on legacy
Forge and gameTests on 26.x. Omit these properties for distribution.

## Display sources

Machinometry: Create registers the instruments with Create 6. A Display Link reads the gauge’s latest sample without ticking the machine or moving resources. Keep the gauge attached to the machine. Old pairing data is ignored when loading a world.

## Checking packaged catalogues

Run `python3 tools/check_catalogue.py platforms/*/build/libs/*[0-9].jar ../Machinometry-*/platforms/*/build/libs/*[0-9].jar`
with a current JDK on PATH. This checks the packaged class and translation
entries for each loader. It includes enum entries for older chemical architectures
that may be inactive on a particular version. The combined server tests check
the actual registered IDs, all six poses and all 64 redstone output masks.
