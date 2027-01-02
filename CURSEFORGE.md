# Machinometry

Mount a gauge on an inventory, tank or battery to see how full it is. Put a flow meter in a transfer line to count the items, fluid or energy that reach the other side.

**[Mod compatibility](https://github.com/UpperMoon0/Machinometry/blob/main/docs/compatibility.md)** — Check which add-ons work with your loader for Create, Applied Energistics 2, Mekanism and Refined Storage. See how to show readings in Jade or WTHIT, read them with CC: Tweaked or send them to a Create Display Board.

[![Watch the Machinometry trailer on YouTube](https://i.ytimg.com/vi/eMo6mSLYGQw/maxresdefault.jpg)](https://www.youtube.com/watch?v=eMo6mSLYGQw)

[Watch the Machinometry trailer on YouTube](https://www.youtube.com/watch?v=eMo6mSLYGQw)

## Supply buffers

The three lines move iron, water and energy to the right. The meters show how much gets through each tick. The needles show how full the receiving barrel, tank and energy cube are. Move within nine blocks to read the stored amount below each needle. Large readings use abbreviations such as 24M FE for 24 million FE. An empty container reads zero. A disconnected gauge shows its name.

![Supply buffers](https://raw.githubusercontent.com/UpperMoon0/Machinometry/main/docs/gallery/room.png)

![32 items, 500 mB and 500 FE per tick alongside the three storage gauges](https://raw.githubusercontent.com/UpperMoon0/Machinometry/main/docs/gallery/detail.png)

Right-click the **Tank Gauge** to open its settings. The screen shown here uses [OpenUI MC](https://github.com/UpperMoon0/OpenUI-MC).

![Tank Gauge settings in OpenUI MC](https://raw.githubusercontent.com/UpperMoon0/Machinometry/main/docs/gallery/ui.png)

### All six instruments

*Live readings from the supply lines above. The top row shows transfer rates. The bottom row shows stored items, fluid and energy.*

![All six base instruments with live transfer rates and fill levels](https://raw.githubusercontent.com/UpperMoon0/Machinometry/main/docs/gallery/faces.png)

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

## Using the instruments

Point the orange output toward the receiver and connect a machine or pipe to the blue input. Read the rate on the long side. A meter counts successful transfers and needs another block to move the resources.

Right-click a dial to configure an alarm or use a comparator to read the level. Use the Gauge Configurator to link a gauge to a nearby machine when you need to keep its faces free.

## Installation

Install Machinometry on the client and server for the same Minecraft version and loader. Fabric also needs Fabric API and Team Reborn Energy.

## Documentation and support

- [Instrument guide](https://github.com/UpperMoon0/Machinometry)
- [Join the Discord community](https://discord.gg/4vD9WuT2As)
- [Report bugs on GitHub](https://github.com/UpperMoon0/Machinometry/issues)

[GNU General Public License v3.0 only](https://github.com/UpperMoon0/Machinometry/blob/main/LICENSE)
