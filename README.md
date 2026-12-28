# Machinometry

Mount a gauge against a tank, inventory or battery to see how full it is.
Install a meter between two machines to count accepted transfers. The six
base instruments work without any add-ons.

In Creative mode, open the **Machinometry** tab with the Item Flow Meter icon.
The six base instruments come first, followed by the instruments from each
installed integration, grouped by mod. If the tab is hidden, use the page
arrows above the inventory.

![The Machinometry Creative tab with all four add-ons installed](docs/catalogue.png)

Look closely at an idle dial to see the instrument name. When a reading becomes available, the moving needle takes its place. A connected instrument can read zero. A nameplate alone means there is no reading yet.

| Instrument | What you can read |
| --- | --- |
| Item Flow Meter | Committed item transfers and lifetime count |
| Fluid Flow Meter | Committed fluid volume and lifetime volume |
| Energy Flow Meter | Committed energy transfers and lifetime total |
| Inventory Gauge | Stored items and slot capacity |
| Tank Gauge | Fluid volume and tank capacity |
| Energy Gauge | Stored energy and capacity |

![Six working gauges for shaft speed, ME cell occupancy, bytes, crafting CPUs, chemical volume and storage network activity](docs/workshop.png)

*Create, Applied Energistics 2, Mekanism and Refined Storage instruments running together on NeoForge 1.21.1.*

## Installation

Development builds are available for testing. Choose the same Minecraft
version and loader for the server and all clients. Fabric requires Fabric
API and Team Reborn Energy. No public CurseForge release is available yet.

| Minecraft | Fabric | Forge | NeoForge | Java |
| --- | --- | --- | --- | --- |
| 1.12.2 | — | Candidate | — | 8 |
| 1.16.5 | — | Candidate | — | 8 |
| 1.20.1 | Candidate | Candidate | — | 17 |
| 1.21.1 | Candidate | — | Candidate | 21 |
| 26.1.2 | Candidate | — | Candidate | 25 |
| 26.2 | Candidate | — | Candidate | 25 |

A candidate is a build for testing. Check the add-on's own table before
installing it. Upstream loader support and available measurements vary.
Fabric fluid readings use droplets (81,000 per bucket) and Fabric energy
readings use Team Reborn units. Legacy Forge displays differ from modern
ones. Use the interaction readout to inspect an exact value.

## Placement and readings

The gauge faces you when placed. Put the monitored machine behind it and
use the gauge to see its exact reading. A comparator reports the fill level.
A hidden needle means there is no usable reading. Check the machine's side
configuration and make sure the target chunk is loaded.

Flow meters accept input from the rear and expose output at the front.
For example, aim an item meter toward a chest and push items into the
opposite side. A rejected or simulated insertion adds nothing to the count.
A partly accepted stack adds only the accepted items. Changes inside the
chest do not count as transfers through the meter.

## Add-ons

Each add-on needs Machinometry and its named target mod. Install only the
instruments you need.

- [Create](https://github.com/UpperMoon0/Machinometry-Create) for shafts, stress, processing and logistics
- [Mekanism](https://github.com/UpperMoon0/Machinometry-Mekanism) for chemicals, power and multiblocks
- [Applied Energistics](https://github.com/UpperMoon0/Machinometry-AE2) for channels, cells and crafting
- [Refined Storage](https://github.com/UpperMoon0/Machinometry-Refined-Storage) for drives, energy and jobs

Use an add-on dial to see a recent mean. Sneak and use an empty hand to
cycle its alarm threshold. A setting of zero disables the alarm.

[Integration API](docs/integrations.md) · [NsTut Discord](https://discord.gg/4vD9WuT2As)

## Remote panels

Use a compass on a local integration instrument, then on a second instrument of
the same type within 64 blocks and one minute (1,200 ticks). Use the compass
on the source again to cancel, or on a receiver to return it to local sampling.
A receiver copies the last reading on its own sampling interval. It has its
own alarm, comparator and history. Inspection shows the source coordinates
and the mean followed by the minimum and maximum of up to 60 valid samples.

Keep both instruments loaded in the same dimension. A missing source gives
no reading. Replacing the source requires a new link. Receivers cannot be
chained. The six standalone instruments retain their local behavior.
