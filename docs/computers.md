# Reading instruments from Lua

Install Machinometry and the computer mod for your Minecraft version and loader. Each add-on uses the same interface as the six foundation instruments. Install only the add-ons and machines you intend to monitor.

## CC: Tweaked and ComputerCraft

Place a computer next to a free face of the instrument. For longer distances, attach a wired modem to the instrument, activate the modem and connect the network cable to your computer. Keep the monitored face and any transfer ports free.

Run this program to list all attached instruments and print their readings.

```lua
for _, name in ipairs(peripheral.getNames()) do
  if peripheral.getType(name) == "machinometry" then
    local meter = peripheral.wrap(name)
    local r = meter.getReading()
    if not r.available then
      print(name, "unavailable")
    elseif r.kind == "flow" then
      print(name, r.displayValueExact, r.displayUnit, "total", r.totalExact)
    else
      print(name, r.id, r.valueExact, r.unit)
    end
  end
end
```

## OpenComputers on Forge 1.12.2

Place an Adapter against the instrument. Connect it to a running computer and run the following in OpenOS.

```lua
local component = require("component")
for address in component.list("machinometry") do
  local r = component.proxy(address).getReading()
  if r.available then
    print(address, r.id, r.valueExact, r.unit)
  else
    print(address, "unavailable")
  end
end
```

## Reading a snapshot

Use `isAvailable()` for a quick check, or read `getReading()` once and use its `available` field. Both calls observe the last server sample. They never start a transfer, change a threshold, load a chunk or advance the measurement window.

| Field | Meaning |
|---|---|
| `id`, `kind`, `unit` | Instrument identifier, reading type and native unit |
| `available` | False if the instrument has no valid reading. A disconnected peripheral can return only this field |
| `displayValueExact`, `displayValue`, `displayUnit` | Primary reading and unit when available. For inline meters these follow the selected window. For other gauges these match the native reading. |
| `status` | `available`, `warming_up` for incomplete observation windows, `unloaded` for an unloaded probe or storage target, or `unavailable` |
| `sampleTick`, `sampleIntervalTicks` | Game tick of the latest sample and polling interval when known. Inline meters publish the previous completed tick. |
| `windowTicks` | Observation window when specified. Inline rates use 1, 20 or 200 ticks. |
| `windowSamples`, `windowStartTick` | Completed ticks in the selected inline window and game tick of its first sample. Reloading or skipping world ticks starts a fresh window and keeps the lifetime total. |
| `measurement`, `estimated` | Quantity type and whether the provider reports an estimate |
| `direction`, `inputFace`, `outputFace` | Measurement direction. The two world faces on inline meters describe transport independently of redstone. |
| `minimumExact`, `maximumExact` | Smallest and largest readings in the current probe history, up to 60 valid samples. A lost or replaced target starts a new series. |
| `displayStyle` | `needle` for a dial or `digital` for a numerical readout |
| `selectableWindow` | Whether the player can select 1, 20 or 200 ticks on the instrument. Computer access remains read-only. |
| `mount`, `scope` | A clamp can observe an entire network. Inline meters observe their own transfer boundary. A zero does not prove a receiver is connected. |
| `value`, `valueExact` | Numeric reading and lossless decimal text. For inline flow meters this is the last completed tick |
| `capacity`, `capacityExact` | Reported capacity when known and positive |
| `scale`, `scaleExact` | Dial range for a sampled probe. A nominal scale need not be a storage capacity |
| `outputScale`, `outputScaleExact` | Positive full scale used by the comparator and percentage alarm on the latest valid sample, in display units. Includes manual overrides. |
| `signal` | Comparator strength for a gauge or flow meter |
| `threshold` | Legacy whole percentage on integration probes. Read `redstone` for the exact comparison and units. |
| `redstone`, `alarm`, `latched` | Redstone settings, current alarm output and stored latch state on every instrument |
| `samples`, `historyCapacity`, `mean` | Recent uninterrupted probe history, when present |
| `total`, `totalExact` | Committed lifetime amount on an inline meter |
| `peak`, `peakExact` | Largest tick amount since the inline meter loaded |
| `rate1s`, `rate10s` | Inline transfer amounts per second over the last 20 and 200 ticks, using the available samples during startup |
| `rate1sExact`, `rate10sExact` | Exact decimal text for each inline rate once its entire window has been observed |

The three inline meters use `kind = "flow"`. Other gauges, including network throughput probes, use `kind = "gauge"` and expose their own native reading. Fields that do not apply can be absent. Use the text fields for counters above Lua's exact integer range. Fabric inline fluid meters count droplets, with 81 droplets per mB. Forge and NeoForge inline fluid meters count mB.

If a meter is missing, check the modem or Adapter connection and that the instrument is loaded. When a gauge returns unavailable, check its target and side settings. A valid zero means the observed value really is zero. A meter between two passive inventories stays idle until another device initiates movement.

## Version reference

Use the file built for your Minecraft version and loader. Computer support is optional. These are dependency pins. In-game test coverage varies by platform.

| Minecraft | Loader | CC: Tweaked | OpenComputers |
|---|---|---|---|
| 1.12.2 | Forge | [1.89.2](https://squiddev.cc/maven/org/squiddev/cc-tweaked-1.12.2/1.89.2/) | [1.8.10](https://modrinth.com/mod/opencomputers/version/J90kUiyR) |
| 1.16.5 | Forge | [1.101.3](https://modrinth.com/mod/cc-tweaked/version/szgGZGGC) | — |
| 1.20.1 | Forge | [1.123.0](https://modrinth.com/mod/cc-tweaked/version/h41X3Auk) | — |
| 1.20.1 | Fabric | 1.115.0 | — |
| 1.21.1 | Fabric | 1.115.0 | — |
| 1.21.1 | NeoForge | [1.120.2](https://modrinth.com/mod/cc-tweaked/version/1ewzHZYg) (alpha) | — |
| 26.1.2 | Fabric | 1.120.0 | — |
| 26.1.2 | NeoForge | [1.120.0](https://modrinth.com/mod/cc-tweaked/version/AX1iOJxi) (alpha) | — |
| 26.2 | Fabric | 1.120.2 | — |
| 26.2 | NeoForge | [1.120.2](https://modrinth.com/mod/cc-tweaked/version/1U0YeDMe) (alpha) | — |

[CC: Tweaked](https://modrinth.com/mod/cc-tweaked/versions) provides the ComputerCraft peripheral API. The original ComputerCraft 1.80pr1 release declares Minecraft 1.12 only. Use the maintained fork on 1.12.2. The original [OpenComputers](https://modrinth.com/mod/opencomputers/versions) Adapter applies to the legacy build. Other computer mods with similar names use different APIs.

## What was checked

- The combined NeoForge 1.21.1 server found all 121 instruments on all six faces, rejected references to removed instruments, and booted a CC: Tweaked computer that used Lua to read an Item Flow Meter.
- Forge 1.12.2 loaded CC: Tweaked and OpenComputers together. Both APIs returned the committed item count and distinguished a connected gauge from a disconnected one.
- Forge 1.16.5 checked the CC: Tweaked capability with an available gauge, a disconnected gauge and an inline transfer.
- Fabric 26.1.2 and 26.2 checked CC: Tweaked lookup for all six foundation instruments, committed totals and disconnection on a dedicated server.
- The other builds have compile and packaging coverage. Treat combinations without an in-game check as previews.
