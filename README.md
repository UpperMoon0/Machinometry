# Machinometry

<img src="shared/resources/assets/machinometry/logo.png" alt="Machinometry gauge" width="96" align="right">

Mount a gauge against a tank, inventory or battery to see how full it is.
Install a meter between two machines to count accepted transfers. The six
base instruments work without any add-ons.

**[Mod compatibility](docs/compatibility.md)** — Check which add-ons work with your loader for Create, Applied Energistics 2, Mekanism and Refined Storage. See how to show readings in Jade or WTHIT, read them with CC: Tweaked or send them to a Create Display Board.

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

## Supply buffers

The three lines move iron, water and energy to the right. The meters show how much gets through each tick. The needles show how full the receiving barrel, tank and energy cube are. Move within nine blocks to read the stored amount below each needle. Large readings use abbreviations such as 24M FE for 24 million FE. An empty container reads zero. A disconnected gauge shows its name.

![Supply buffers](docs/gallery/room.png)

![32 items, 500 mB and 500 FE per tick alongside the three storage gauges](docs/gallery/detail.png)

Right-click the **Tank Gauge** to open its settings. The screen shown here uses [OpenUI MC](https://github.com/UpperMoon0/OpenUI-MC).

![Tank Gauge settings in OpenUI MC](docs/gallery/ui.png)

### All six instruments

*Live readings from the supply lines above. The top row shows transfer rates. The bottom row shows stored items, fluid and energy.*

![All six base instruments with live transfer rates and fill levels](docs/gallery/faces.png)

## Inspecting recent changes

Right-click a storage gauge or add-on probe with an empty hand and open **Readings** to inspect up to 60 consecutive samples. A gap, changed capacity or unavailable source starts a new window. The window bounds all durations. In OpenUI, the chart runs from oldest to newest and scales to the observed minimum and maximum. A flat line means the value held steady. An empty chart means there are no valid samples. Hover over the graph for the elapsed ticks and diagnostics of the saved measurement. Hover over Min, Avg or Max for the exact value in the original unit. A repeating average appears as a fraction. Changing **Display** previews the selected reading while the chart keeps showing the measured quantity. The dial uses shorter labels and may round values differently. In the vanilla menu without OpenUI, click the measurement to cycle through modes and the display to toggle diagnostics. Base flow meters keep their interval controls. Events between samples can be missed. Estimates use net change over at least three samples and 20 ticks per game second. A dash means the reading lacks a usable trend or capacity.

Under **Display**, choose **Diagnostic** on supported instruments or **Live value** to restore the number. Press **Apply reading** to save. **Back** discards the selection. The needle, comparator and redstone alarm always follow the live measurement.

On multi-mode probes, choose a reading under **Measurement**. Select the reading before linking an offset panel. Each reading remembers its own alarm. A new alternate mode starts with the alarm off. Switching readings clears sample history and closes any open alarm editor.

Computer integrations expose `diagnostic`, `diagnosticUnit` and, when defined, `diagnosticValueExact`. Add-on probes also expose `observedTicks`, `unchangedTicks`, `windowDeltaExact`, `zeroEntries`, `zeroExits` and `signReversals` after two consecutive samples.

| Recent measurement | Instrument |
| --- | --- |
| Smallest nominal spare slot capacity. Stack limits and filters may prevent insertion | Inventory Gauge |
| Estimated seconds to full at net gain | Tank Gauge |
| Estimated seconds to zero at net drain | Energy Gauge |

Only supported instruments appear on each version. Durations cover the current sample window. Forecasts assume the observed net rate continues.

## Installation

Choose one [release JAR](https://github.com/UpperMoon0/Machinometry/releases) for your loader. Use the same Minecraft
version and loader for the server and all clients. Fabric requires Fabric
API and Team Reborn Energy.

The table covers the 0.1.2 build targets. Check the release page for available downloads.

| Minecraft | Fabric | Forge | NeoForge | Java |
| --- | --- | --- | --- | --- |
| 1.12.2 | — | 0.1.2 | — | 8 |
| 1.16.5 | — | 0.1.2 | — | 8 |
| 1.20.1 | 0.1.2 | 0.1.2 | — | 17 |
| 1.21.1 | 0.1.2 | — | 0.1.2 | 21 |
| 26.1.2 | 0.1.2 | — | 0.1.2 | 25 |
| 26.2 | 0.1.2 | — | 0.1.2 | 25 |

Check the add-on's own table before
installing it. Upstream loader support and available measurements vary.
Fabric fluid readings use droplets (81,000 per bucket) and Fabric energy
readings use Team Reborn units. Legacy Forge displays differ from modern
ones. Use a connected computer for exact values.

### Optional pack for large panels

On Minecraft 1.21.1, put [Dense Factories](docs/packs/Machinometry-Dense-1.21.1.zip)
in your client’s resource packs folder and enable it above the mod resources.
It combines flat surfaces on gauge housings while keeping the dial and its
animation. Disable it if you use custom gauge textures. Very large walls
can still slow down rendering.

## In-game help

Hover over an instrument in your inventory. With **Ponder**, hold **W** for a mounting demonstration. With **GuideME**, hold **G** for the instrument page and crafting recipe. Use the keys shown in your tooltip if you changed the bindings. In **JEI**, press **R** over the instrument to open its recipe.

| Instruments | Where to look |
| --- | --- |
| Machinometry, Mekanism and Refined Storage | Ponder for placement, GuideME for reference |
| Create | Create’s Ponder scenes |
| Applied Energistics | The Machinometry chapter in the AE2 guide |

The core instruments work without any of these viewers. Only installed add-ons contribute lessons. On Mekanism instruments you can also hold **Shift** for details or **Shift + N** for a description on modern versions.

| Minecraft | Ponder support in the foundation | GuideME workshop pages |
| --- | --- | --- |
| 1.12.2 | — | — |
| 1.16.5 | Forge with Create | — |
| 1.20.1 | Forge and Fabric | Forge |
| 1.21.1 | NeoForge and Fabric | NeoForge |
| 26.1.2 | NeoForge and Fabric | NeoForge with a compatible preview |
| 26.2 | — | NeoForge with a compatible preview |

The guide table covers available hooks and page formats. Each add-on has its own [Minecraft and loader requirements](#add-ons).

### Assembly and readings

A Ponder lesson needs the blocks it demonstrates. If an optional machine mod is absent, its lesson is omitted. The example reading illustrates the dial scale independently of your machines. For a multiblock, watch the layers go in before the front wall closes. Mount the gauge on the highlighted machine block. In a real world the machine must be formed and its chunk loaded before the gauge can report a reading.

## Placement and readings

Click any face of the monitored machine, including the top or bottom. The gauge faces out.
Watch the needle as the amount changes. A comparator reports the fill level.
A hidden needle means there is no usable reading. Check the machine's side
configuration and make sure the target chunk is loaded.

The blue arrow enters a tray on the input face. The orange arrow leaves a tray on the output face.

Flow meters never initiate transfers or store resources. A machine or pipe
can push into the rear or pull from the front. Two passive inventories with
a meter between them stay idle.

Read the rate on either long side of a meter. The arrow points toward the
output. A zero means the meter observed no accepted transfers in the selected
interval. Three dots mean the interval is still filling. The display turns
red when the alarm is active.

![Horizontal and vertical meters showing 32 items, 500 mB and 500 FE per tick. Arrows point toward the receiving blocks.](docs/inline-meters.png)

To build a vertical line, place the meter on top of the source. The orange output faces up. Put a chest above it and let the source push into the blue input below. A rejected or simulated insertion adds nothing to the count.
A partly accepted stack adds only the accepted items. Changes inside the
chest do not count as transfers through the meter.

## Redstone controls

Install the matching [OpenUI MC](https://github.com/UpperMoon0/OpenUI-MC) client mod for a dedicated settings screen where available.
Right-click any gauge or flow meter, even while holding an item, to set the trigger, output sides,
hysteresis, pulse length and missing-reading behavior. Use a comparator for
a proportional output. For a reusable preset, rename paper in an anvil to
`>=80% h=5 north level` and use it on a gauge.
See the [panel map and automation examples](docs/redstone.md).

The Gauge Configurator and Create Display Link keep their tool actions. Sneak-use a building block to place it against the instrument. Only named paper applies a preset.

### Leave a machine port free

Open **Target** on a passive gauge to inspect the machine, coordinates and face selected with the Configurator. Enter X, Y and Z offsets in blocks, within an eight-block radius. Positive directions are east, up and south. Choose the machine face to inspect. With modern OpenUI, **Locate** closes the panel and highlights the machine for ten seconds. If you have unsaved edits, press **Locate** again to discard them or save them first. **Save target** commits the link independently of the alarm form. **Back** discards unsaved target edits. To clear a link, choose **Behind dial** and save.

Pasting a configuration keeps the destination’s current link or direct mount. Relative and absolute copy modes affect redstone output faces only. The tool stays in **Link machine** mode after a selection expires. Switch back to **Copy settings** before pasting.

A gauge normally reads the block directly behind it. To watch a specific face from elsewhere, place a passive gauge within eight blocks of the machine. Right-click air with the **Gauge Configurator** and choose **Link machine**. Sneak-right-click the machine face, then right-click the gauge within 30 seconds. Check the machine name, coordinates and side in the selection message. Select the same face again to cancel. To restore direct mounting, select **Unlink** and right-click the gauge.

For example, select the top of a furnace before installing the hopper. Bind an Inventory Gauge on the wall, then install the hopper. The gauge reads the ingredient side and leaves the hopper in charge of moving items. The three inline flow meters still belong in the transfer path. Copying alarm settings never copies the target.

The dial keeps its own redstone outputs. Disable outputs facing sensitive machinery or nearby dust before enabling an alarm. An unloaded target has no reading. When you link a machine, Machinometry stores a small identity marker in its loader metadata. Gauges sharing that machine reuse the marker. After a reload, the gauge checks the marker before it resumes monitoring. If you replace the machine, select it again in **Target** and choose **Save target**.

Links made before identity markers were introduced need that confirmation once. New links to supported AE2 cable parts also mark the selected part. Replacing that part requires a new selection, even if the cable stays in place. A tool that copies the entire block, including its saved metadata, can duplicate the marker. Check your links after cloning a build.

### Copy settings with the Gauge Configurator

Craft a **Gauge Configurator** with two iron ingots, one redstone dust and one paper. Put the ingots in a vertical pair, the dust beside the upper ingot and the paper above the dust.

1. Configure the first instrument and apply the changes.
2. Select **Copy settings** on the Configurator and **sneak-right-click** the source. The tool keeps one saved configuration until you copy another.
3. **Right-click** any number of other instruments of the same type to paste. A Tank Gauge accepts settings from another Tank Gauge. An Energy Gauge keeps its own settings if you try to paste that copy.

The tool copies the selected measurement, display, active alarm, output faces, scale and flow interval. Compatible gauges switch to the copied measurement and keep the alarms for their other modes. Unlink a remote panel before changing its measurement. Older copies still require the matching active measurement. By default, **Relative** rotates the outputs with the dial. If a north-facing gauge powers its front and you paste onto an east-facing gauge, the east side receives power. **Absolute** keeps north pointing north.

**Right-click air** to choose a mode, then apply it. Without OpenUI, click the paper, hook or shears in the tool menu. On Forge 1.12.2 and 1.16.5, right-click air to cycle through Copy settings, Link machine and Unlink. Sneak-right-click air to toggle Relative and Absolute on those versions. Older copies lack a source direction and keep world directions until you copy again.

Machine bindings, placement, readings, counters and active alarm state stay out of the copy. A changed trigger can reset the destination alarm. Check the connected machinery before applying it.

## Computers

Use CC: Tweaked, ComputerCraft or OpenComputers on supported versions to read every installed instrument from Lua. The [computer guide](docs/computers.md) covers wiring, example programs and precision.

## Add-ons

Each add-on needs Machinometry and its named target mod. Install only the
instruments you need.

- [Create](https://github.com/UpperMoon0/Machinometry-Create) for shafts, stress, processing and logistics
- [Mekanism](https://github.com/UpperMoon0/Machinometry-Mekanism) for chemicals, power and multiblocks
- [Applied Energistics](https://github.com/UpperMoon0/Machinometry-AE2) for channels, cells and crafting
- [Refined Storage](https://github.com/UpperMoon0/Machinometry-Refined-Storage) for drives, energy and jobs

Add-on dials use the same controls. All six sides send alarm power by default.

[Integration API](docs/integrations.md) · [NsTut Discord](https://discord.gg/4vD9WuT2As)

## Create Display Boards

With Machinometry: Create and Create 6 on Minecraft 1.20.1 or 1.21.1, you can show a reading from any Machinometry instrument on a Display Board.

1. Mount the gauge on its machine and check that the needle appears.
2. Assemble a Display Board and drive it with a spinning cogwheel.
3. Hold a Display Link and right-click the board to select the destination.
4. Without sneaking, place the link on a free face of the gauge. Open the link, choose **Instrument Reading**, select a row and confirm.

The link refreshes once per second. Two dashes mean the reading is unavailable. Keep the gauge, machine and display loaded and within Create’s link range. For a warning lamp, use the alarm output at the gauge.

After upgrading, previously paired gauges resume local measurement. Check what is behind each gauge before reconnecting alarm wiring.

## License

[GNU General Public License v3.0 only](LICENSE) (GPL-3.0-only).
