# Redstone controls

**Right-click** on any gauge or flow meter to open its controls. Ordinary items can stay in your hand. Named paper applies presets. The Gauge Configurator and Create Display Link retain their tool actions. Install the matching [OpenUI MC](https://github.com/UpperMoon0/OpenUI-MC) client mod for the dedicated settings screen. The server manages the settings and does not need OpenUI.

### Target and output sides

**Target** selects the block and machine face the gauge reads. **Output sides** selects the faces of the gauge that can power adjacent blocks. These controls are independent.

Open **Target** to inspect the saved position, machine face and offsets. Adjust X east or west, Y up or down and Z south or north, up to eight blocks in total distance. Enter signed offsets and select a machine face. For example, enter X = −2, Y = 0, Z = 0 to read a block two spaces west. With modern OpenUI, **Locate** closes the screen and highlights the block in the world for ten seconds. If you have unsaved edits, select **Locate** a second time to discard them. The vanilla fallback uses step buttons and cycles ports. **Save target** applies just this choice. **Back** drops unsaved target changes after a second press in modern OpenUI. Choose **Behind dial** and save to restore direct mounting.

![Previewing the east face of a chest two blocks west of the gauge](target.png)

![Locate highlighting the chest and its east face in Minecraft 1.21.1](locate.png)

The green indicator shows the current reading. An amber indicator marks an edit or explains why a reading is missing. The Inventory Gauge shows the item count here. A slot can advertise a higher limit than the item it holds, so summed slot limits do not tell you how many more items will fit.

The Gauge Configurator uses the same target. Pasting settings preserves the destination link. Inline flow meters always read their own transfer path and have no editable target.

Use the **sun or moon** in the header to switch between light and dark mode. Machinometry remembers your choice on this client across instruments and worlds. Changing the theme leaves edits in place.

| Dark mode | Light mode |
| --- | --- |
| ![Chemical Tank Gauge in dark mode](controls.png) | ![Chemical Tank Gauge in light mode](controls-light.png) |

![Alarm off with comparator scaling available](disabled.png)

On modern OpenUI screens, the item beside the title identifies the instrument. In **Mode**, a rising step means Level follows the condition. A short spike means Pulse sends a timed signal. A closed padlock means Latch holds power until reset. **Pulse ticks** appears only in Pulse mode. Turn off **Alarm** to collapse the trigger and routing settings. Numeric gauges keep **Full scale** for the comparator, and flow meters keep their interval selector.

On Create, Mekanism, AE2, Refined Storage and standalone instruments, the same settings control the comparator and alarm. On 1.20.1 and newer, enter the exact numbers and select **Apply**. **Cancel** discards the draft. For a saved Latch or Pulse rule, **Reset latch** or **Stop pulse** acts immediately and closes the panel without applying other edits. Leave **Full scale** blank for automatic scaling. With OpenUI 0.0.21, the Automatic hint disappears when you focus the field and returns when you leave it empty. Press your inventory key (default **E**) to close the panel without applying an alarm draft. Finish typing or dismiss an open menu first. If you changed the target, confirm before discarding those changes.

Forge 1.12.2 and 1.16.5 use an OpenUI button panel with immediate updates. Without OpenUI, the same interaction opens a vanilla button panel. Fabric 26.1.2 uses that fallback because OpenUI 0.0.20 has no published build for this target.

## Measurement, display and history

Right-click with an empty hand and choose **Readings**. **Measurement** selects the quantity. **Display** selects the live value or a supported diagnostic. The needle, comparator and redstone output still use the live measurement. Choose **Apply reading** to save and close. **Back** discards the selection. Apply pending alarm edits first.

History describes the saved measurement until you apply a change. In OpenUI, the chart runs from oldest to newest and scales to the observed minimum and maximum. A flat line means the value held steady. An empty chart means there are no valid samples. Hover over the graph for the elapsed ticks and diagnostics of the saved measurement. Hover over Min, Avg or Max for the exact value in the original unit. A repeating average appears as a fraction. Changing **Display** previews the selected reading while the chart keeps showing the measured quantity. The dial uses shorter labels and may round values differently. Changing measurement starts a new history. Each measurement keeps its own alarm.

## Copy a complete rule

Use the [Gauge Configurator](../README.md#copy-settings-with-the-gauge-configurator) for repeated setups. In **Copy settings** mode, sneak-use copies the selected measurement, its saved alarm and the display setting. Use without sneaking to apply them to a compatible gauge. Other measurements keep their alarms. Unlink a remote gauge before changing its measurement. The clipboard never transfers history or a machine link. In Copy settings, choose **Relative** (rotate sides with the dial, the default) or **Absolute** (keep world directions). Vertical placements follow the dial face. For example, the top output on a north-facing source points south on an upward-facing copy and north on a downward-facing copy. Applying an identical rule again leaves an active pulse or latch alone.

## Choose a flow interval

On a foundation flow meter, choose the interval in **Units** on the modern OpenUI panel or use the interval clock on the modern vanilla panel. Named paper accepts the following settings.

| Setting | Primary reading | When ready |
| --- | --- | --- |
| `window=tick` | Amount accepted in the last completed tick | After the first sample |
| `window=1s` | Sum over 20 ticks | After 20 samples |
| `window=10s` | Average per second over 200 ticks | After 200 samples |

A newly loaded meter needs a full interval before reporting the selected rate. The missing-reading policy applies while it warms up. An idle meter still observes zero crossings. Automatic full scale for a per-second rate is 20 times the per-tick scale. Review absolute thresholds, hysteresis and manual scale when changing the interval. A named preset can set all of them together, for example `window=1s >=32 h=4 scale=64 north`.

## Set up a warning lamp

Mount a Chemical Tank Gauge on a public tank. Put a lamp immediately north of the gauge. Enable the alarm. Choose **At least**, **Percent**, **Level** and the **North** output only. Enter **80** for the threshold and **5** for hysteresis. Choose **Apply**.

On a 64,000 mB tank the lamp comes on at 51,200 mB. It stays on down to 48,000 mB and turns off below that. The gap prevents flickering near the trip point. Select a face away from machinery to avoid switching its redstone input. The directions stay fixed even when a gauge faces up or down.

## Configurator modes

To change the monitored machine, right-click air and choose **Link machine**. Sneak-use a machine face, then use a passive gauge within eight blocks and 30 seconds. If the selection expires, select the machine again. **Unlink** returns a gauge to reading the block behind it. Both modes preserve the copied rule.

On the OpenUI screen choose **Copy settings**, **Link machine** or **Unlink**. In **Copy settings**, click or scroll to choose an output orientation. **Apply** saves the choice on this tool. **Cancel** leaves it unchanged.

Without OpenUI, choose the paper for Copy settings, the hook for Link machine or the shears for Unlink. In Copy settings, choose the repeater for Relative or the compass for Absolute. On Forge 1.12.2 and 1.16.5, right-click air to cycle tool modes and sneak-right-click air to toggle output orientation.

## State alarms

For an on/off instrument choose the state that should trigger the alarm. For example, the Overstress Trip Relay offers **Overstressed** and **Normal**. An existing custom numeric condition appears as **Saved rule**. Selecting a state and applying it replaces that custom condition. Pulse duration appears only in Pulse mode.

![State-based trigger on the Overstress Trip Relay](binary.png)

## Output sides

All six faces are selected by default. Under **Output sides**, check the world directions that should send power. Each column pairs opposite faces. Use **Clear all** to start with no outputs or **Select all** to restore all six. **Apply** saves the sides and the alarm rule together. **Cancel** discards both. Hover over a field or a menu option for help.

![Output sides with North and Up selected](sides.png)

Clearing every face silences the alarm output. Comparators still report the measurement. Existing instruments keep their saved sides. On older OpenUI screens toggle the individual direction buttons. For a combination on the vanilla panel, use named paper.

## Vanilla panel map

![The fallback panel](redstone.png)

Hover over an icon for its name and current value. Left-click to change it. Changes apply immediately. The items are controls and cannot be taken.

| Control | Effect |
| --- | --- |
| Lever | Enable or disable the alarm. The comparator continues to work. |
| Comparator | Cycle through `>=`, `>`, `<=`, `<`, `=` and `!=`. |
| Quartz | Switch between percentage and signed native values. Switching back to percentage starts at 100%. Changing units clears hysteresis. |
| Compass | Send weak power to every face or only north, east, south, west, up or down. |
| Repeater | Select level, pulse or latch. |
| Barrier | Choose what happens when a reading is missing. |
| Tripwire hook | Reset a latch or cancel a pulse. An active condition must clear before the next trigger. |
| TNT | Restore that instrument’s defaults. This does not remove the block or reset transfer totals. |
| Second row, left | Change the threshold. The center icon shows its value. |
| Second row, middle | Cycle the adjustment step from 1 through 1,000,000 and then 0.001, 0.01 and 0.1. |
| Second row, right | Override the comparator and percentage scale. Click the gold ingot for automatic scaling. |
| Third row, left | Set hysteresis in native units or percentage points. |
| Third row, middle | On storage gauges and probes, click the comparator to cycle compatible measurements and the paper to switch displays. The clock shows sample count, mean and range. |
| Third row, right | In Pulse mode, set the length to 1–1,200 game ticks. |

## Reusable settings

Rename paper in an anvil and use it on one or more instruments. Paper is reusable. Enter only the parts you want to change, separated by spaces. Put the comparison before the hysteresis. Use the unit shown by the gauge and omit the unit suffix, except for `%`.

| Paper name | Effect |
| --- | --- |
| `>=80% h=5 north level` | Tank warning from the example above |
| `north,up` | Send alarm power north and above the instrument |
| `<-128 west` | Alarm below negative 128 on a signed tachometer |
| `>0 pulse=4 east` | Four-tick pulse when transfer starts |
| `>=500 latch up` | Latch when a meter reaches 500 native units |
| `missing=high` | Signal a missing target while the alarm is enabled |
| `scale=16` | Give a comparator full strength at a magnitude of 16 |
| `scale=auto` | Return to the normal scale |
| `off` | Disable the alarm |
| `reset` | Clear a latched output or end a pulse |
| `default` | Restore the instrument’s original settings |

A comparison enables the alarm. Changing the alarm rule rearms it. Changing only the sides preserves an active latch and the remaining pulse time. Decimal thresholds are exact. A native value keeps its sign. Percentage alarms compare magnitude. For a high alarm the release boundary is lower by the hysteresis setting. For a low alarm it is higher. Equality stays active inside the band after an exact match. Inequality activates outside the band and clears at an exact match.

## Outputs and timing

- A comparator reads the magnitude relative to the configured full scale, multiplied by 15 and rounded down. Half scale gives 7. Full scale or higher gives 15. Automatic scale uses capacity where known or the instrument’s nominal scale. The scale override does not change the measured amount or dial.
- A level alarm emits 15 while the condition holds. A pulse starts once when the condition becomes true and defaults to four game ticks. A latch stays on until reset, including after a world reload. In-progress pulses end on reload. Settings take effect on the next measurement at the latest.
- Missing readings default to low. With an enabled alarm, high gives 15 on both outputs. Hold retains the last outputs while loaded, with pulses still expiring. Missing readings can override a latched output until measurement resumes. An available zero is evaluated normally.
- The six foundation instruments and all add-ons support comparator and alarm output. Integration probes start at 100% on all faces. Modern foundation alarms start disabled. Legacy storage gauges keep their original 100% default. Existing percentage settings are migrated.
- Foundation flow controls default to committed movement in the **last completed game tick**. Automatic full scale is 64 items, 1,000 mB (81,000 Fabric droplets), or 1,000 energy units per tick. A comparator may miss very short events. Use a pulse or latch to stretch them. Meters never initiate a transfer. Add-on instruments retain their own measurement intervals and units.
