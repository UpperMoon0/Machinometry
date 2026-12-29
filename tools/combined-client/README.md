# Integrated client inspection and benchmark

This isolated NeoForge 1.21.1 test mod creates a fresh flat spectator world, places six instruments on actual machines and takes three full-frame screenshots, including a distant view during warm-up. It then runs paired workloads on the integrated server before stopping the client. No acceptance code enters a distributable JAR.

Use JDK 21 and Gradle 8.14.3. Populate an isolated directory with these eleven distributable NeoForge binaries. Keep source JARs, alternate versions and unrelated mods out of this directory.

- Machinometry 0.1.0 and the four integration candidates 0.0.1
- Create 6.0.10 including its nested libraries
- Applied Energistics 2 19.2.20 and GuideME 21.1.1
- Mekanism and Mekanism Generators 10.7.20.86
- Refined Storage 2.0.13

From this directory, using a dedicated test display with Xvfb and Mesa installed, run

```sh
Xvfb :97 -screen 0 1280x800x24 -nolisten tcp &
DISPLAY=:97 LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null \
  gradle --max-workers=2 -PrigLibraries=/absolute/path/to/jars runClient -x downloadAssets > inspection.log 2>&1
python3 check.py --timings inspection.log
```

The fixture writes its own graphics settings into this project's private `run/options.txt` before every run. The empty asset index skips external assets including audio. Missing sound and icon warnings are expected. All instrument models and textures come from the installed JARs. Preserve the console log and all three PNGs from `run/screenshots` before another run.

Check the six `RIG` readings against the screenshots. The panel faces south. A creative motor drives the tachometer, a powered ME grid has one occupied drive slot, one idle CPU and 4,000 iron ingots using 508 of 1,024 bytes. A basic chemical tank receives 32,000 mB of hydrogen, and the Refined Storage creative controller powers its own network.

Use an idle worker for frame timing. The `--timings` option rejects stages
outside 4–6 seconds for 100 ticks or with fewer than 20 complete frame
intervals. Omitting it allows a functional smoke run under load.

Set `RIG_SHARED_GRIDS=1` to align up to five drives per ME grid. The rig
counts distinct live grids before each measurement. The 10, 100 and 1,000
machine stages must have 2, 8 and 40 grids, compared with 2, 20 and 200
in the independent layout. Each drive position issues the same request.
The inventory of a shared grid chooses the actual destination cell.

## Interpreting the six BENCH rows

Each group of five machines includes an ME energy cell and drive with 1K cell, a basic chemical tank, a creative motor and a creative storage controller. Adjacent rows alternate arrangement to separate networks. Each ME drive receives eight ingots every ten ticks after tick 50. The control runs keep the machines active without probes. The instrumented runs add one gauge per machine. Confirm `available` equals `probes` before interpreting a row.

- Each stage warms up for 80 ticks and then measures 100 server ticks. Mean, p95 and maximum measure wall time between NeoForge server tick events, including machine work and scheduling delays.
- FPS counts completed frames over the sample interval at 1280 × 800, 70° FOV and a 120 FPS cap. The camera stays fixed 20 blocks from the panel. Distance culling remains active.
- Heap MiB measures the entire combined JVM after a GC request at tick 65. It includes loaded chunks, client assets, caches and all upstream mods.
- Frame intervals measure the time between consecutive completed frames inside the sample. The p95 uses the nearest rank. A slow interval can include work outside rendering, including client ticks and scheduling delays.
- Packet count and payload bytes come from re-encoding received probe block entity updates with Minecraft's stream codec. They exclude transport framing, compression, ordinary block state traffic and initial chunk synchronization. Integrated server traffic differs from remote multiplayer.
- The fixture is a scaling check for a wall of mixed instruments. It does not exercise every adapter, sustained crafting, a production factory or a dedicated GPU. Repeat on an idle host and compare distributions before drawing performance conclusions.

Set `RIG_HIDE_POINTERS=1` on the benchmark process for a separate diagnostic run.
The inspection mod disables the dynamic probe renderer at the start of the
wall stages. This skips visibility checks and dynamic dial drawing. Machine
operation, housing models and network traffic remain enabled. The validator
labels this output as diagnostic. Use the default run for player-facing results.
Move the previous captures out of `run/screenshots` between runs.

## Dedicated GameTest server

Use the same eleven JARs. The server source set replaces the client inspection mod, so the test cannot rely on client classes or its packet-counting mixin.

```sh
gradle --max-workers=2 -PserverInspection -PrigLibraries=/absolute/path/to/jars runGameTestServer -x downloadAssets > server.log 2>&1
grep -E 'All [1-9][0-9]* required tests passed' server.log
```

The server starts the six-machine panel, inserts 4,000 iron ingots and fills half the chemical tank. It checks the six readings and the comparator output, fills the remaining space, checks the alarm and then removes and replaces the tank. Removal must clear both outputs and invalidate the reading. A fresh empty tank must restore an available reading of zero.

The network fixtures exercise committed transfers, isolation and job state on live machines.

- `separateConfiguratorTools` gives one player two configurators with identical rules. It checks independent paste and binding through actual item use, then replaces the selected barrel and restores direct mounting with paper.
- `rollingFlowBoard` pushes a single 3 mB burst through a fluid meter into a Mekanism tank. A powered Create Display Board, the synchronized label, inspection text, computer snapshot, comparator and west-only alarm must agree through warm-up, the 0.3 mB/s reading and expiry to zero.
- `GridBoundary` fills a powered ME fluid cell past capacity, tries another insertion, drains it and inserts both water and iron. It checks the simulation results, separate item and fluid rates, identical readings on two exposed faces, rejection on the drive bay, channel count and expiry to zero.
- `TubeBoundary` gives a three-branch pressurized tube network 20 mB of hydrogen with only 3 mB of receiver space. Each observer must count 3 mB, then the remaining 17 mB when one tank has room. Adding observers must never multiply the accepted quantity.
- `NetworkIsolation` powers two ME grids through quartz fiber, replaces it with a glass cable and restores the fiber. Each drive's insertion rate and occupied cell count must follow its current grid. A second test installs a Refined Storage Security Manager during disk activity, checks that public readings and history disappear, then removes it and checks that a fresh observation window starts.
- `CraftingPanel` uses a pattern provider, crafting CPU and molecular assembler to turn 16 logs into 64 planks. Six gauges track the suspended job, its progress and backlog, the warning and CPU state, and the completion rate. The test checks the finished stock and waits for the completion reading to return to zero.
- `StorageTasks` runs a Refined Storage plank order alongside an iron processing task with no furnace attached. The monitors must count both orders, identify a single blocked task and track the remaining order after the planks arrive. Cancelling the blocked task must return the ore and clear the warning.

## Two-client synchronization

On an isolated Linux test machine with the dependencies above, a free loopback
port 26553 and an X display, run the following command from this directory.

```sh
DISPLAY=:94 ./check-network -PrigLibraries=/absolute/path/to/inspection-jars
```

The host creates a disposable integrated world using local test identities.
The listener binds only to 127.0.0.1. Keep it isolated from other users.
The guest must see all six initial readings and a 1,000 mB change, then
a full tank and active alarm, an unavailable reading after removal and a
valid zero on the replacement. The host then saves the gauge to NBT,
removes it and waits for the guest to see air. After restoration the guest
right-clicks the gauge and checks the menu for the selected sides, mode,
missing-reading action, threshold, hysteresis and pulse length. This tests
block entity restoration without restarting the server.
The host waits for each observation before
changing the world. Marker files carry no readings. Both process logs are
under `build/network-check`. The ordinary benchmark opens no TCP listener.

The combined test checks local comparator and alarm outputs during tank removal and replacement.

## Creative inventory

Add `-PrigSide=catalogue` to the client command to create a fresh Creative
world and open the Machinometry tab. This checks that the localized tab
contains each registered ecosystem item exactly once, with the six foundation
items first. Look for `RIG catalogue` in the log and inspect
`run-catalogue/screenshots/catalogue.png` on a fresh run.

## JEI recipe inspection

Download the [NeoForge 1.21.1 release of Just Enough Items 19.51.0.418](https://modrinth.com/mod/jei/version/ufHUqt9b)
to a directory outside the eleven inspection JARs. This version runs on
NeoForge 21.1.240 without a separate configuration mod. Keep JEI confined to
the client by supplying its path through `rigJei`. The build checks the JAR's
SHA-256 before loading it.

```sh
DISPLAY=:97 LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null \
  gradle --max-workers=2 -PrigLibraries=/absolute/path/to/jars \
  -PrigJei=/absolute/path/to/jei-1.21.1-neoforge-19.51.0.418.jar \
  -PrigSide=recipes runClient -x downloadAssets > recipes.log 2>&1
grep -F 'RIG JEI crafting outputs 121' recipes.log
```

The fixture looks up each registered instrument as a crafting output through
JEI's public API. It then opens the Chemical Tank Gauge recipe and captures
`run-recipes/screenshots/recipes.png`. For a manual check in a normal client,
search for `@machinometry` in JEI and hover over an instrument. The default
keys are **R** for recipes and **U** for uses.

## Guide inspection

Use `-PrigSide=guides` with the eleven combined binaries. The client checks
121 registry items against Ponder and both GuideME indices, including the
Create and AE2 exclusions. It rejects duplicate scenes, checks linked pages
and opens three example guide pages and the
Ponder scene for every instrument with a storyboard. Inspect the mounted
block checks and the 93 captures in `run-guides/screenshots`. The client
checks rendered needle fractions and the change and reset in Create scenes.
For all three inline meters it verifies a renderer and the exact rate and unit
on the face. Set `RIG_GUIDE_FOCUS=1` for before and after captures of nine
representative instruments, including all three inline meters.

## Computer inspection

Add CC: Tweaked 1.120.2 for NeoForge 1.21.1 to the rig libraries and pass
`-PserverInspection -PcomputerInspection` to the GameTest server task.
The computer test checks all six faces of every registered instrument, removes
each block, and runs a Lua startup script on a normal computer. The ordinary
server suite also checks that barrels, tanks and batteries stay idle when
connected by flow meters with ejection disabled.

## Create displays

The server suite checks the Display Source registry on all 121 blocks. It mounts a Display Link above a Chemical Tank Gauge, drives a four-block Display Board and checks the text before filling the tank, after filling it and after removing it. The gauge and link use their normal update intervals. The guide inspection checks each Create scene against its own translated header and requires one matching gauge, one Display Link and a Display Board.

## OpenUI controls

The server suite also opens an Item Flow Meter and a Chemical Tank Gauge
with an empty hand, with and without Shift. Each must open silently without
changing the saved rule.

Include OpenUI MC 0.0.21 for NeoForge 1.21.1 in the rig libraries and run with
`-PrigSide=controls`. The client opens a Chemical Tank Gauge with an empty hand,
changes its threshold, hysteresis and output sides to north and up, switches from dark to light
and selects Apply. Start with the default dark theme in a fresh test directory.
The test checks that the next panel opens in light mode and switches back to
dark before cancelling. It checks
the server rule after closing, opens the gauge again and verifies that Cancel
discards a new edit. It also checks that NeoForge text shadows remain disabled on all four fields.
In `focus.png` check that the empty Full scale input has a clear caret with no placeholder. Inspect `sides.png`, `controls.png`, `controls-light.png` and the expanded Mode menu in
`modes.png` under `run-controls/screenshots`.

Compare `target.png` and `target-draft.png`. The selected barrel should become a chest after entering −2 on X. Check that the icon, face and position follow the edited block. The test asserts that the saved target survives closing the alarm menu.

To test restart and natural chunk unload, repeat the controls run with
`-PreloadInspection=Inspection-<timestamp>` using the disposable save just created
in `run-controls/saves`. This modifies the test world. Look for `RIG RESTART OK`,
`RIG BOTH CHUNKS UNLOADED` and `RIG REPLACEMENT REJECTED`.

The same run copies the settings onto an east-facing gauge. Inspect
`relative.png` and `absolute.png`. The first paste should enable east and up.
The second should enable north and up without recopying the source. Finally,
`binary.png` should show a state selector for the Overstress Trip Relay.

The server catalogue tests check all six orientations of every installed
instrument and reject stale Configurator menus. The receiver test uses six
redstone lamps and waits for their scheduled updates between masks.

### Inline meter inspection

Run the combined client with `-PrigSide=inline` and the five instrument mods,
Create, Mekanism, AE2 and Refined Storage plus their normal dependencies.
The rig inserts items, water and energy through meters facing all six directions
into barrels, tanks and cubes. It verifies the synchronized client readings at
idle, half scale, full scale and after stopping. Check the 12 captures in
`run-inline/screenshots` for direction, unit readability and obstruction by
connected blocks. The fixture supplies the transfers. The meters remain passive.
