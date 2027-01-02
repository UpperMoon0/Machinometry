# Mod compatibility

**Checking a modpack?** Find your Minecraft version and loader below. For example, on Fabric 1.21.1 you can install the Refined Storage add-on. The other three add-ons for 1.21.1 require NeoForge.

## What to install

For a chest, tank or battery, try the Inventory, Tank or Energy Gauge from [Machinometry](../README.md#installation) first. A modded machine must expose the matching storage on the face you use. If the needle is missing, check the side settings and try another face. A flow meter needs a machine or pipe to move resources through it.

For readings specific to a machine or network, install **Machinometry + the machine mod + its matching add-on** on the server and each client. Match the Minecraft version and loader across all three. Fabric also needs Fabric API and Team Reborn Energy.

| Add-on download | What you can measure | Version details |
| --- | --- | --- |
| [Create](https://github.com/UpperMoon0/Machinometry-Create/releases/tag/v0.0.3) | RPM, stress and processing | [Dependencies](https://github.com/UpperMoon0/Machinometry-Create/blob/main/COMPATIBILITY.md) |
| [Applied Energistics 2](https://github.com/UpperMoon0/Machinometry-AE2/releases/tag/v0.0.3) | ME channels, cell usage and crafting | [Dependencies](https://github.com/UpperMoon0/Machinometry-AE2/blob/main/docs/compatibility.md) |
| [Mekanism](https://github.com/UpperMoon0/Machinometry-Mekanism/releases/tag/v0.0.3) | chemicals, reactors and Induction Matrices | [Dependencies](https://github.com/UpperMoon0/Machinometry-Mekanism/blob/main/README.md#installation) |
| [Refined Storage](https://github.com/UpperMoon0/Machinometry-Refined-Storage/releases/tag/v0.0.3) | disk space, network traffic and crafting jobs | [Dependencies](https://github.com/UpperMoon0/Machinometry-Refined-Storage/blob/main/COMPATIBILITY.md) |

## Available downloads

These are the published builds for Machinometry **0.1.2** and add-ons **0.0.3**. A dash means this release has no matching file. Individual instruments vary by version.

| Minecraft | Loader | Base | Create | AE2 | Mekanism | Refined Storage |
| --- | --- | --- | --- | --- | --- | --- |
| 1.12.2 | Forge | Yes | Yes | Yes | Yes | Yes |
| 1.16.5 | Forge | Yes | Yes | Yes | Yes | Yes |
| 1.20.1 | Fabric | Yes | Yes | Yes | — | — |
| 1.20.1 | Forge | Yes | Yes | Yes | Yes | Yes |
| 1.21.1 | Fabric | Yes | — | — | — | Yes |
| 1.21.1 | NeoForge | Yes | Yes | Yes | Yes | Yes |
| 26.1.2 | Fabric | Yes | — | — | — | Yes |
| 26.1.2 | NeoForge | Yes | — | — | — | Yes |
| 26.2 | Fabric | Yes | — | — | — | — |
| 26.2 | NeoForge | Yes | — | — | — | — |

On Forge 1.12.2 the Create add-on uses **Create Legacy**. Check its [extra dependencies](https://github.com/UpperMoon0/Machinometry-Create/blob/main/COMPATIBILITY.md) before starting the game.

## Ways to read a gauge

| I want to… | What to use | How to try it |
| --- | --- | --- |
| See a reading in the HUD | Jade or WTHIT | Point at an add-on gauge. The overlay hooks ship on Forge and Fabric 1.20.1 and NeoForge and Fabric 1.21.1. Only add-on probes use these overlays. |
| Chart recent readings | OpenUI MC | Right-click a storage gauge or add-on probe and open **Readings**. Hover over the chart for diagnostics. Without OpenUI, the vanilla menu shows a numeric summary. |
| Run a Lua program | CC: Tweaked or, on Forge 1.12.2, OpenComputers | Attach a computer to a free face. Follow the [wiring and Lua examples](computers.md) for base and add-on instruments. |
| Put a reading on a factory wall | Create 6 and Machinometry: Create | Connect a [Display Link](../README.md#create-display-boards) to a powered Display Board. This works with any Machinometry instrument on Forge or Fabric 1.20.1 and NeoForge 1.21.1. |
| Learn placement or find a recipe | Ponder, GuideME or JEI | Hover over the instrument. Hold **W** for Ponder or **G** for GuideME, or press **R** for recipes in JEI. Check [in-game help](../README.md#in-game-help) for version and add-on differences. |

The table lists integration hooks. Some combinations have only been checked at build time. See the [HUD version notes](../shared/tooltips/README.md) and [computer test results](computers.md#what-was-checked) for details.
