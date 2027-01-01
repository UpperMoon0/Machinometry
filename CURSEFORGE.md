# Machinometry

Mount a gauge on an inventory, tank or battery to see how full it is. Put a flow meter in a transfer line to count the items, fluid or energy that reach the other side.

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

Right-click an add-on probe with a clock in your main hand. For signed RPM, the readout counts observed reversals and stops. For other probes, Δ is the net change, flat is the time since the last observed change, 0→ counts departures from zero and →0 counts returns to zero.

The window covers up to 60 consecutive samples. A missed interval, capacity change or disconnect starts a new window. Events between samples can be missed. The alarm and comparator still use the live reading.

## Using the instruments

Point the orange output toward the receiver and connect a machine or pipe to the blue input. Read the rate on the long side. A meter counts successful transfers and needs another block to move the resources.

Right-click a dial to configure an alarm or use a comparator to read the level. Use the Gauge Configurator to link a gauge to a nearby machine when you need to keep its faces free.

## Installation

Install Machinometry on the client and server for the same Minecraft version and loader. Fabric also needs Fabric API and Team Reborn Energy. All six instruments work on their own. Optional add-ons cover Create, Applied Energistics 2, Mekanism and Refined Storage.

[Instrument guide](https://github.com/UpperMoon0/Machinometry) · [Issues](https://github.com/UpperMoon0/Machinometry/issues) · [NsTut Discord](https://discord.gg/4vD9WuT2As)

[GNU General Public License v3.0 only](https://github.com/UpperMoon0/Machinometry/blob/main/LICENSE)
