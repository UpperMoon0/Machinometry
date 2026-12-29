# Gauge mounting and machine access

**Yes, a working gauge can take the only place another block needs.** A valid reading proves the target can be sampled. It says nothing about whether the factory can still run, the player can still configure the machine, or the multiblock can still form.

This source audit covers 125 distinct instrument IDs across the five repositories. The main reference is the combined NeoForge 1.21.1 client. Rows include other versions where the registration or access path differs. Some IDs only exist on particular versions. This is a placement analysis, not an in-game test of every layout or third-party capability.

[Foundation](#foundation) · [Create](#create) · [Mekanism](#mekanism) · [AE2](#applied-energistics-2) · [Refined Storage](#refined-storage)

The NeoForge 1.21.1 client has 121 instruments. The four extra IDs belong to earlier Mekanism chemical systems. The audited revisions are Machinometry `fd75f08`, Create `06ba95c`, Mekanism `6f952ad`, Applied Energistics `c65992e` and Refined Storage `a0eeb29`.

## How to read the findings

- **Space for automation.** A separate gauge reserves its entire block position for placement, even if its model leaves gaps. A pipe, cable, funnel, docking partner or moving part cannot occupy that same position. A gauge usually cannot replace a machine's own shell block.
- **Player access.** The housing has a shaped hitbox. A click through a gap might reach the target. A click that hits the dial opens its own controls. A covered front is a service risk, especially on a flush wall. It does not by itself prove every possible ray to the block is blocked.
- **Changed measurement.** A spare side is equivalent only if it exposes the same inventory, tank, local node or network. Never move a local measurement to a different machine or across a subnetwork boundary just to clear the front.
- **Feedback.** A configured alarm can power its own target. Exclude the machine-facing output direction for a redstone-sensitive target unless feedback is intentional. Check neighboring dust and strongly powered blocks too. This does not free a physical port.
- **Remote display.** A Create Display Link can move the readout. It does not move the probe's sampling point or free the block it occupies.

## Foundation

The three storage gauges read the capability on the specific side they cover. The three flow meters forward compatible operations along one axis.

| Instrument | Access at risk | Placement today |
|---|---|---|
| Inventory Gauge · `inventory_gauge` | Sided inventory. A furnace's top is the ingredient insertion side. A gauge there displaces the upper hopper. A front-mounted dial can obscure a recessed inventory. | Use another face exposing the same slots. A furnace side exposes fuel, so it cannot substitute for the top. If the same slots are inaccessible elsewhere, there is no equivalent direct mount. |
| Tank Gauge · `tank_gauge` | The only fluid valve or enabled face may also be the only place to put a pipe. | Use a second port exposing the same fluid compartment. A plain wall without a fluid handler cannot be assumed to work. |
| Energy Gauge · `energy_gauge` | A one-sided producer or battery may expose storage only through its cable socket. | Keep the cable. Enable a second matching side if available. Otherwise no equivalent level measurement is guaranteed. |
| Item Flow Meter · `item_flow_meter` | Inline. Preserves compatible directed item transactions but takes one space in the chain. It does not act as a hopper or join a proprietary pipe graph. | Leave one block in the route, blue toward source, orange toward destination. Keep the pushing or pulling device. |
| Fluid Flow Meter · `fluid_flow_meter` | Inline. Can separate pipes needing a continuous native network or block direct pump access. | Put it at a compatible fluid handler boundary with external transfer. Keep the pressure path and pump clear. |
| Energy Flow Meter · `energy_flow_meter` | Inline. A power cable that requires its own neighbor type may stop connecting across it. | Place at a compatible energy boundary. Verify the sink receives power. A rate is not a battery level. |

Evidence: [placement and sampling](../platforms/neoforge-1.21.1/src/main/java/com/nstut/machinometry/neoforge/MachinometryNeoForge.java#L149), [inline ports](../platforms/neoforge-1.21.1/src/main/java/com/nstut/machinometry/neoforge/MachinometryNeoForge.java#L287), [sided reads](../platforms/neoforge-1.21.1/src/main/java/com/nstut/machinometry/neoforge/MachinometryNeoForge.java#L567), [housing and orientation](../shared/probes/src/main/java/com/nstut/machinometry/api/ProbeBlock.java#L44), [probe sampling](../shared/probes/src/main/java/com/nstut/machinometry/api/ProbeBlockEntity.java#L62). Vanilla 1.21.1 `AbstractFurnaceBlockEntity.getSlotsForFace` distinguishes top, bottom and horizontal access.

## Create

22 distinct instruments. The 11 marked **All** also exist on Forge 1.12.2 (Create Legacy). **16+** adds four for Forge 1.16.5. **6** adds seven for Create 6 on Forge/Fabric 1.20.1 and NeoForge 1.21.1. This gives 11, 15, 22, 22 and 22 registrations respectively. The obstruction column describes a possible placement, not every installation.

A guard rejects certain end caps at placement. It does not reserve service space around arbitrary machines. A visually shared collar still needs a separate adjacent block for each dial. For all rows, leave the host-facing alarm output disabled on redstone-sensitive targets unless feedback is intentional. A Create Display Link relocates the readout, but the pickup still needs space.

| Gauge | Versions | What it reads | Face or space at risk | Safer mounting choice |
|---|---|---|---|---|
| Precision Tachometer · `precision_tachometer` | All | Local kinetic member | Direct motor mounting can occupy its only shaft output. Bare shaft end caps are rejected. | Clamp radially to a bare shaft at the same signed speed, before gearing. |
| Stress Load Gauge · `stress_load_gauge` | All | Kinetic network, Legacy Stressometer | Direct machine mounts can cap an output. Keep the Legacy Stressometer shaft ends free. | Use a radial shaft on the same network or a free side of the Legacy Stressometer. |
| Ten-Second Reserve Gauge · `stress_capacity_gauge` | All | Network reserve, Legacy Stressometer history | A machine face or the Stressometer’s line can be occupied. | Use a side of the shaft or Legacy Stressometer, allowing the window to refill. |
| Kinetic Load Meter · `kinetic_load_meter` | All | Individual member | An ordinary panel can take the only driver, working face or access side. | Use a nonworking housing face on that exact member. Moving to the shaft changes the measured load. |
| Overstress Trip Relay · `overstress_indicator` | All | Network overload, Legacy Stressometer | Mounting against a drive can take a shaft end or send power back into a clutch. | Clamp beside the same network, or use the side of the Legacy Stressometer. Isolate the alarm. |
| Kinetic Generator Output Meter · `generator_output_meter` | All | Generating member | Creative Motor offers one shaft face. A wheel may need the adjacent water space. | Use a spare side of the source, clear of shaft, water and controls. On 1.16.5 leave the furnace engine to flywheel connection clear. |
| Network Activity Gauge · `network_activity_gauge` | All | Kinetic member and its network | On a machine, its last working side can be occupied. The bare shaft has an end guard. | Clamp beside a shaft on that network. |
| Belt Throughput Meter · `belt_throughput_meter` | All | One belt segment | Side placement can displace a funnel or loader. Modern flat bare middle segments have side-only placement, but end/sloped/cased pieces lack the same axis check. Legacy has no belt-specific guard. | Use a free lateral edge at the actual crossing, away from loading and processing. Keep the Legacy belt top clear. |
| Press Cycle Gauge · `press_cycle_gauge` | All | Mechanical Press | The cell directly below the press is the stroke path. Horizontal drive ports can also be blocked. | Use the top or a non-drive side. Preserve space above the workpiece. |
| Mechanical Processing Meter · `mechanical_processing_meter` | All | Press, Millstone, also Mixer from 1.16.5 | The press stroke, millstone feed or bottom drive, and mixer-to-basin gap or gear mesh can be covered. | Choose a housing side away from the working path, feed, shaft and gears. |
| Machine Uptime Meter · `machine_uptime_meter` | All | Rotation of one kinetic member | Direct attachment may cover a critical shaft or control. A different shaft can spin while the machine is disconnected. | Prefer the actual machine’s spare face, or its driven shaft only if rotation is equivalent. |
| Pump Delivery Meter · `pump_flow_meter` | 16+ | Intake network through a two-port fluid component | Direct pump mounts can occupy its only intake or discharge. The end guard applies only to a straight bare pipe. | Clamp to the side of a straight unbranched intake run, leaving both ends open. |
| Pump Pressure Gauge · `pump_pressure_gauge` | 16+ | Net outward pressure at that component | A pump end can be capped. Encased and special pipes lack the bare-pipe protection. | Mount radially on the pump, clear of its drive, or on a straight outlet pipe for pressure at that location. |
| Fluid Tank Gauge · `fluid_tank_gauge` | 16+ | Ordinary tank contents via the controller | Can take the only accessible hose or pipe location in an enclosed tank. | Use any other exposed tank segment. No controller face is required. |
| Railway Cargo Meter · `railway_cargo_meter` | 16+ | Stationary Portable Storage Interface, items | The front docking gap can be occupied and the remaining automation side consumed. Powering the interface disables transfer. | Mount on a free flank, leave the docking axis and item connection clear and disable output toward the interface. |
| Boiler Water Gauge · `boiler_water_gauge` | 6 | Boiler water supply via a tank segment | Can occupy feed space or a whistle/engine location. | Choose an unused tank wall away from the inlet. |
| Boiler Heat Gauge · `boiler_heat_gauge` | 6 | Boiler heat via a tank segment | An underside mount competes with the heater. | Use a side or upper tank segment, leaving all heat sources clear. |
| Boiler Level Gauge · `boiler_level_gauge` | 6 | Boiler operating level via a tank segment | Can take an engine, whistle, heating or feed location. | Mount on a spare tank wall. The controller need not be exposed. |
| Engine Efficiency Meter · `engine_efficiency_meter` | 6 | Boiler tank, steam engine or associated powered shaft | Direct mounting can cross the engine’s rod gap or cap its powered shaft. This instrument has no shaft-end guard. | Prefer another tank segment for boiler efficiency. For a specific engine leave the two-block shaft alignment and both shaft ends clear. |
| Factory Status Gauge · `factory_status_gauge` | 6 | Active slots on one Factory Gauge | On a recessed board, the back is supported and the front can be the only way to target panel slots. A front dial obstructs straight-on access. | Use a free edge adjacent to the same board and confirm all active slots remain clickable. No universal spare edge. |
| Stock Link Indicator · `stock_link_indicator` | 6 | Waiting slots on the Factory Gauge | Same panel access issue. A Stock Link itself is not a valid substitute target. | Use a second free edge or expose the board perimeter. Avoid covering neighboring panels. |
| Package Logistics Meter · `package_logistics_meter` | 6 | Packager | The rear is the dedicated target-inventory direction. Other sides can be needed for links, signs, parcel paths or a top Frogport. Alarm feedback may trigger redstone packaging. | Reserve the rear for inventory, keep the working front clear and use an unused flank with alarm power directed away. |

**Evidence.** In Machinometry-Create commit `06ba95c`, see `shared/src/main/java/com/nstut/machinometry/create/` — `Gauge.java` lines 98–205 (providers discard the clicked side and resolve tank parts to their controller), `GaugeMount.java` lines 37–96 (nine specialized mounts and the axis checks), `PipeMount.java` lines 11–14 and `PumpDelivery.java` lines 27–79. The Forge 1.16.5 equivalents are in the platform source tree, including `Gauge.java` lines 91–158. Forge 1.12.2 uses `Dial.java` lines 78–119 and `ShaftMount.java` lines 34–44. The collar protects the line only when the detector recognizes its geometry. A missing axis falls back to ordinary placement.

**Upstream checks.** Create 6.0.10 for NeoForge 1.21.1, paths relative to `src/main/java/com/simibubi/create/content/`: `kinetics/motor/CreativeMotorBlock.java` 43–44, `fluids/pump/PumpBlockEntity.java` 329–361, `kinetics/press/MechanicalPressBlock.java` 52–61, `kinetics/millstone/MillstoneBlock.java` 47–50, `kinetics/steamEngine/SteamEngineBlock.java` 158–160, `logistics/factoryBoard/FactoryPanelBlock.java` 118–126 and 219–241, `logistics/packager/PackagerBlockEntity.java` 239–260, 286–310, 376–383 and 554–573, and `contraptions/actors/psi/PortableStorageInterfaceMovement.java` 176–200. In Create 0.3.2g see `content/contraptions/components/actors/PortableStorageInterfaceTileEntity.java` 104. The docking code tests facing and power. A physical overlap in the gap does not by itself prove that every simulated transfer fails.

## Mekanism

39 distinct IDs at `6f952ad`. The registration counts are 24 on Forge 1.12.2, 39 on Forge 1.16.5, 39 on Forge 1.20.1 and 35 on NeoForge 1.21.1. “16+” means the last three hosts, “split” means 1.16.5 and 1.20.1. A pipe connection needs an entire neighboring cell. A GUI may still be reachable around the bezel by aiming through a gap. No row assumes that placing a gauge automatically removes an existing pipe.

**Controller access.** On 1.12.2 the evaporation meter only accepts the controller. In a mid-wall installation this puts the gauge directly across its outward interaction face. On newer versions any compatible formed evaporation block works. For 1.12.2 resolve a loaded wall's controller, validate the current formed structure and its membership, then repeat access checks. Until then, keep the controller exposed and remove the meter for service if needed.

The Mekanism integration README at the audited revision recommends putting matrix meters on ports. Use ordinary induction casings instead. This preserves every transfer face and still reads the whole formed matrix. Use plain matching casing or frame throughout this table. Structural glass is not a universal substitute. All panels below need one adjacent block, even where a visible collar is fitted.

| Instrument | Hosts | What can be obstructed | Safer placement |
|---|---|---|---|
| Chemical Network Output Meter · `chemical_flow` | All | Pressurized tube branch, end or planned connection | Use an unused radial side of a straight tube. Leave both ends in place. |
| Chemical Tank Gauge · `chemical_tank` | 16+ | Standalone chemical tank I/O, also machine chemical I/O on 1.21.1 | Choose a spare side of the same holder. Keep fill and eject faces clear. |
| Gas Tank Gauge · `gas_tank` | 1.12.2 and split | Gas tank or split machine gas routing | Use an idle side on the tank or supported machine. On 1.12.2 use the gas tank itself. |
| Infusion Tank Gauge · `infusion_tank` | 1.12.2 and split | Infuser feed or product path | Use an unassigned side on the infuser, or compatible infusion holder on split hosts. |
| Pigment Tank Gauge · `pigment_tank` | Split | Pigment feed or return | Use a spare side of the same holder. |
| Slurry Tank Gauge · `slurry_tank` | Split | Slurry input or output | Use a spare side of the same holder. |
| Radioactive Content Gauge · `radioactive_content` | 16+ | Waste piping, especially on a constrained tank | Keep all required waste routes clear. Use an unassigned side of the measured holder. |
| Energy Network Output Meter · `cable_flow` | All | Universal cable branch or machine attachment | Use a spare radial side on another straight segment of the same network. |
| Energy Network Buffer Gauge · `cable_buffer` | All | Same cable branch conflict | Use a second straight segment on that network. |
| Matrix Capacity Gauge · `matrix_capacity` | All | Induction port's exterior cable position | Use induction casing. |
| Matrix Input Meter · `matrix_input` | All | Sole charging port | Use induction casing. No need to touch the input port. |
| Matrix Output Meter · `matrix_output` | All | Sole discharge port | Use induction casing. |
| Matrix Output FE Meter · `matrix_output_fe` | All | Same discharge path | Use induction casing. |
| Electrical Generator Output Meter · `generator_output` | All | Can take the only output cell. Default generator output is front and basic solar output is bottom on 16+. Heat generators can also lose a lava neighbor. | Inspect the specific model and keep the socket, solar exposure and heat sources free. Use another free side of the same generator. A fully lava-surrounded heat generator may have no lossless placement. |
| Fission Temperature Gauge · `fission_temperature` | 16+ | Coolant port or logic adapter | Use fission casing. |
| Fission Burn Meter · `fission_burn` | 16+ | Fuel port or shutdown control | Use fission casing. |
| Fission Damage Gauge · `fission_damage` | 16+ | Safety wiring on logic adapter | Use fission casing and isolate alarm feedback. |
| Coolant Level Gauge · `coolant_level` | 16+ | Sole coolant inlet | Use fission casing. |
| Coolant Heating Meter · `coolant_heating` | 16+ | Heated coolant outlet | Use fission casing. |
| Nuclear Waste Gauge · `nuclear_waste` | 16+ | Waste extraction | Use fission casing. |
| Fusion Plasma Gauge · `fusion_plasma` | All | Ignition beam at laser focus matrix, controller or port | Use ordinary fusion frame. |
| Fusion Injection Setting Meter · `fusion_injection` | All | Controller access for setpoint changes or fuel supply | Use ordinary fusion frame. |
| Turbine Display Rotation Gauge · `turbine_rotation` | All | Valve or vent connections | Use turbine casing. |
| Estimated Turbine Production Meter · `turbine_production` | All | Power export, steam feed or water recovery | Use turbine casing. |
| Boiler Temperature Gauge · `boiler_temperature` | All | Valve connection | Use boiler casing. |
| Boiler Rate Meter · `boiler_rate` | All | Water, steam or coolant path | Use boiler casing. |
| Estimated Evaporation Rate Meter · `evaporation_rate` | All | 1.12.2 controller GUI conflict described above. On 16+ a valve can also be covered. | Use an ordinary thermal evaporation wall on 16+. There is no equivalent wall target in the current 1.12.2 adapter. |
| SPS Cycle Progress Gauge · `sps_processing` | 16+ | SPS port feeding a coil | Use SPS casing. |
| Antimatter Rate Meter · `antimatter_rate` | 16+ | SPS product extraction | Use SPS casing. |
| Antimatter Stock Gauge · `antimatter_stock` | 16+ | SPS product extraction | Use SPS casing. |
| Factory Power Meter · `factory_power` | All | Factory power, feed or product sides. Some additional machines are supported on 16+. | Use an unused side of that machine after checking side configuration. |
| Active Factory Lanes Gauge · `factory_lanes` | All | Factory automation and service access | Use an idle face of that factory. |
| Factory Cycles Meter · `factory_cycles` | All | Same factory, competing with lane and power gauges for space | Reserve distinct free sides before adding multiple panels. |
| Machine Activity Gauge · `machine_activity` | All | Reads an individual active tile, which can itself be a controller or generator. A substitute casing may not represent the same active state. | Keep the tile's working and service sides clear. Omit this gauge if none remain. |
| Miner Target Count Gauge · `miner_remaining` | All | Digital Miner upper rear ejection, top replacement supply or lateral energy connections | Use an unused front corner bounding block. The meter resolves the miner through its shell. |
| QIO Storage Gauge · `qio_storage` | 16+ | An importer or exporter needs the rear inventory cell. A dashboard needs interaction access. | Use a spare side of a public drive array on the same frequency. |
| QIO Types Gauge · `qio_types` | 16+ | Same rear inventory or terminal access | Use a spare side of a public drive array on the same frequency. |
| Chemical Production Meter · `chemical_production` | All | Fusion fuel, beam, controller or SPS product port | Use fusion frame or, on 16+, SPS casing for the relevant production process. |
| Chemical Consumption Meter · `chemical_consumption` | All | Fusion supply or SPS input | Use fusion frame or, on 16+, SPS casing for the relevant consumption process. |

### Source checks

- Machinometry `shared/probes/.../api/ProbeBlock.java:44–59` and `ProbeBlockEntity.java:66–79` set facing from the clicked face, occupy their own shape and sample the block immediately behind. Machinometry-Mekanism `shared/src/main/java/com/nstut/machinometry/mekanism/Dial.java` passes only the target block entity to `Measurements.read`. `NetworkMount.fit` changes the collar model and preserves existing transmitter connections. It does not reserve the remaining sides or carry a branch through the gauge.
- The same directory's `Measurements.java` and `Generators.java` dispatch on formed multiblock data, except for machine-specific handlers. `platforms/{forge-1.20.1,neoforge-1.21.1}/src/main/java/.../Platform.java` reads unsided tank lists. `MekanismMeters.java` on NeoForge omits the four split chemical IDs. Legacy `Dial.java`, `Measurements.java` and `Generators.java` define their own accepted targets.
- Mekanism 9.8.3.390 `common/block/BlockBasic.java:420–426` opens the evaporation GUI on the controller. `common/tile/TileEntityThermalEvaporationBlock.java` exposes its controller. The add-on's Forge 1.12.2 `Measurements.java:102–105` requires the controller directly. Mekanism 10.1.2.457, 10.4.16.80 and 10.7.20.86 use `TileEntityThermalEvaporationBlock` as a multiblock tile.
- Mekanism Generators 10.7.20.86 `TileEntityGenerator.java:30,48–74`, `TileEntitySolarGenerator.java:33,118–119`, `TileEntityWindGenerator.java:31`, `TileEntityAdvancedSolarGenerator.java:18`, `TileEntityHeatGenerator.java:145–163`. Wind and advanced solar have front and bottom outputs. The basic solar and default output rules also appear in the 10.1 and 10.4 `getEnergySides()` implementations.
- Mekanism 10.7.20.86 `TileEntityDigitalMiner.java:278–286,631,989–995`, `TileEntityQIOImporter.java:73–74`, `TileEntityQIOExporter.java:126–127`, `tile/multiblock/TileEntityInductionPort.java:25`, `TileEntityThermalEvaporationValve.java:16`, `TileEntitySPSPort.java:33`, `TileEntityBoilerValve.java:34`. Generators `TileEntityLaserFocusMatrix.java:11`, `TileEntityFissionReactorPort.java:38` and `TileEntityTurbineValve.java:18` inherit the corresponding readable multiblock tiles.

## Applied Energistics 2

**Hard conflict.** The P2P gauge asks for the part on the side facing the gauge. The tunnel exposes its outer node on exactly that side. A connected cable and the gauge cannot both occupy that external position. Moving the gauge around the corner would select another part. The same one-sided rule exists in rv6.stable.7, 8.4.7, both 15.4.12 trees and 19.2.20.

**Drive space.** On both legacy Forge versions seven gauges require the specific drive. Six neighbors cannot accommodate all seven, even before allowing for a network connection. On modern versions these seven readings aggregate across drives on a grid. A free cable side is sufficient there.

A **grid mount** below means a spare exposed connection on the same ME grid, normally an unoccupied side of a cable. Leave the controller, active cable ends, terminals, crafting unit faces and drive bays accessible. The gauge creates no grid node. The existing host still needs its normal connection. Legacy means Forge 1.12.2 and 1.16.5. A protected legacy grid can refuse readings regardless of mounting.

| Instrument | Required target | Access risk and placement today |
|---|---|---|
| ME Network Status Indicator · `network_status` | Local exposed node | Use a free face of that node. A neighboring online cable does not prove this device is active. |
| ME Channel Usage Gauge · `channel_usage` | Local channel-carrying node | Use a spare side of this segment. Keep its line connected. A branch can carry a different load. |
| ME Channel Capacity Gauge · `channel_capacity` | Local channel-carrying node | Use a free side of the same node. Crossing from dense to ordinary cable changes capacity. |
| ME Grid Node Counter · `grid_nodes` | Grid mount | Keep device and controller faces free. |
| ME Energy Consumption Meter · `energy_consumption` | Grid mount | Leave the energy acceptor input clear. |
| ME Energy Supply Meter · `energy_supply` | Grid mount | Leave the energy input and return cable clear. |
| ME Energy Buffer Gauge · `energy_buffer` | Grid mount | No need to cover a power cell. |
| ME Controller Indicator · `controller_status` | Grid mount | Reports grid controller state. No need to mount on the controller. |
| ME Network Uptime Meter · `network_uptime` | Grid mount | Stay on the monitored grid when moving the gauge. |
| ME P2P Channel Gauge · `p2p_channels` | ME P2P external face | Hard conflict with the tunnel cable. Use a channel gauge on an adjacent segment only as a local approximation. No equivalent direct mount on an occupied endpoint. |
| ME Wireless Access Indicator · `wireless_access` | Grid mount | Keep access point wiring and controls free. |
| ME Item Cell Gauge · `item_capacity` | Grid mount on modern versions, active ME Drive on legacy | Keep drive front and cable clear. Legacy requires a free exposed side on that particular drive. |
| ME Fluid Cell Gauge · `fluid_capacity` | Grid mount on modern versions, active ME Drive on legacy | Keep drive front and cable clear. Legacy requires a free exposed side on that particular drive. |
| ME Cell Byte Gauge · `storage_bytes` | Grid mount on modern versions, active ME Drive on legacy | Keep drive front and cable clear. Legacy requires a free exposed side on that particular drive. |
| ME Cell Type Gauge · `storage_types` | Grid mount on modern versions, active ME Drive on legacy | Keep drive front and cable clear. Legacy requires a free exposed side on that particular drive. |
| ME Drive Occupancy Gauge · `cell_occupancy` | Grid mount on modern versions, active ME Drive on legacy | Keep drive front and cable clear. Legacy requires a free exposed side on that particular drive. |
| ME Stock Gauge · `stock` | Configured Storage Monitor face | Covers the selection and can obstruct interaction. Configure a dedicated monitor first. Keep the player-facing monitor separate. |
| ME Network Item Insertion Meter · `insertion` | Grid mount | Leave item buses and import faces free. |
| ME Network Item Extraction Meter · `extraction` | Grid mount | Leave export buses and destination faces free. |
| ME Network Fluid Insertion Meter · `fluid_insertion` | Grid mount | Keep fluid inputs clear. |
| ME Network Fluid Extraction Meter · `fluid_extraction` | Grid mount | Keep fluid outputs clear. |
| ME Full Cell Warning · `saturation` | Grid mount on modern versions, active ME Drive on legacy | Keep drive front and cable clear. Legacy requires a free exposed side on that particular drive. |
| ME Estimated Byte Runway · `exhaustion` | Grid mount on modern versions, active ME Drive on legacy | Keep drive front and cable clear. Legacy requires a free exposed side on that particular drive. |
| ME Crafting CPU Gauge · `cpu_usage` | Grid mount | Leave CPU interaction faces clear. |
| ME Crafting Storage Meter · `crafting_memory` | Grid mount | Keep the CPU multiblock intact. |
| ME Crafting Job Counter · `active_jobs` | Grid mount | Leave job and terminal controls accessible. |
| ME Crafting Progress Gauge · `crafting_progress` | Grid mount | No need to cover a crafting monitor. |
| ME Crafting Completion Meter · `completion` | Grid mount | Leave the crafting return path clear. |
| ME Pattern Indicator · `pattern` | Configured Storage Monitor face | Covers the selection and prevents stacking the Stock Gauge on that same face. Use a separate preconfigured monitor and budget its channel. |
| ME Crafting Backlog Gauge · `backlog` | Grid mount | Leave pattern providers accessible. |
| ME Crafting CPU Warning · `cpu_alarm` | Grid mount | Leave CPU service faces free. |

Evidence: [modern selection and channel logic](https://github.com/UpperMoon0/Machinometry-AE2/blob/c65992e/shared/src/main/java/com/nstut/machinometry/ae2/Measurements.java#L54), [legacy drive requirement](https://github.com/UpperMoon0/Machinometry-AE2/blob/c65992e/platforms/forge-1.16.5/src/main/java/com/nstut/machinometry/ae2/Measurements.java#L110), AE2 19.2.20 `GridHelper.getExposedNode` lines 145–156, `CableBusContainer` lines 422–423, `MEP2PTunnelPart` lines 131–136 and `AbstractMonitorPart` lines 196–243. Earlier tunnel implementations call `setValidSides` or `setExposedOnSides` with a single direction.

## Refined Storage

**Drive space.** Eight readings require the same physical drive. Even an isolated cube has only six adjacent block spaces. Reserving one RS connection leaves at most five, or four if keeping a separate clear maintenance face. A second drive measures different disks. A multi-reading probe or an offset display with a shared drive sensor would solve this.

All 27 are adjacent panels. Each consumes a neighboring block space. The provider discards the clicked direction and checks the block entity behind the panel. No automatic reservation protects the host’s working side. Placing on a free face does not evict an existing cable, but can prevent a future connection. Model edges may still allow angled clicks. Treat loss of a reliable front click separately from loss of a whole adjacency slot.

**Network host** below means a controller or another compatible, public single-network device on the same network. A free side of an already-connected drive works for network readings. Avoid multi-container relays and security-restricted networks. **Drive side** means a spare face on that particular drive, keeping RS connectivity, disk management access and any automation clear. The drive GUI was not found to require the front exclusively. **Local** means changing device changes the reading.

| Instrument | Actual target | Obstruction risk and safer placement |
|---|---|---|
| Selected Item Stock Gauge · `selected_item_stock` | Configured active Storage Monitor | **High.** Manual extraction requires hitting the front. A panel there obscures the display and intercepts front clicks. Mount on an unused side or back. A second monitor with matching item and comparison settings can serve a separate panel. |
| Wireless Range Gauge · `wireless_range` | Active Wireless Transmitter | **High.** Reserve its single network attachment, below on 1.12.2 or in its configured direction on later releases. A connected transmitter already occupies that side. Use a spare lateral cell, keeping its upgrade GUI reachable. The thin antenna can leave a visible gap to the gauge. |
| Crafter Slot Gauge · `crafter_slots` | Local Crafter or Autocrafter | **High.** A panel in the output position can occupy the only cell for the processing machine or next crafter. Leave the directed face and chain clear. Use a spare side. A slot count alone does not establish working processing. |
| External Item Storage Gauge · `external_item_storage` | Active External Storage connection | **High.** Its working face must touch the inventory. A panel in place of that inventory leaves no readable source. Keep the cable side clear too and mount perpendicular to the connection. Target the bridge itself. |
| Node Activity Indicator · `node_activity` | Local node or controller | **Variable.** The same panel on another node reports that node’s activity. Keep the observed device’s only port, display and network feed clear. A legacy controller exposes run permission. |
| Disk Occupancy Gauge · `disk_occupancy` | Local disk drive | Drive side. Avoid covering disk visibility and the last exchange access. |
| Full Disk Indicator · `saturation_alarm` | Local disk drive | Drive side. Leave room to replace full disks. |
| Item Disk Capacity Gauge · `item_disk_capacity` | Local drive with item disks | Drive side. Preserve any disk automation. |
| Fluid Disk Capacity Gauge · `fluid_disk_capacity` | Local drive with fluid disks | Drive side. A mixed drive still shares its face budget. |
| Estimated Time to Full Item Disks · `item_disk_exhaustion` | Local drive with item disks | Drive side. Another drive gives a different growth trend. |
| Estimated Time to Empty Item Disks · `item_disk_depletion` | Local drive with item disks | Drive side. Shares mounting space with the time-to-full gauge. |
| Estimated Time to Full Fluid Disks · `fluid_disk_exhaustion` | Local drive with fluid disks | Drive side. Another drive gives a different growth trend. |
| Estimated Time to Empty Fluid Disks · `fluid_disk_depletion` | Local drive with fluid disks | Drive side. Shares mounting space with the time-to-full gauge. |
| Device Counter · `device_counter` | Network host | Move to a spare node face. Leave cable expansion and controller access clear. |
| Network Energy Gauge · `energy_reserve` | Network host | Avoid the last available controller energy feed. The network reserve can be read elsewhere. |
| Network Energy Demand Meter · `energy_demand` | Network host | Preserve input power and wiring. Use a different node on the same network. |
| Network Item Stock Gauge · `item_stock` | Network host | Use a spare node side and keep the terminal screen accessible. |
| Network Fluid Stock Gauge · `fluid_stock` | Network host | Use a spare node side and keep tank interfaces free. |
| Network Item Insertion Meter · `item_insertion` | Network host | Keep importer and inventory adjacency clear. Mount on another node. |
| Network Item Extraction Meter · `item_extraction` | Network host | Keep exporter and destination adjacency clear. Mount on another node. |
| Network Fluid Insertion Meter · `fluid_insertion` | Network host | Keep importer and fluid handler adjacent. Use another node. |
| Network Fluid Extraction Meter · `fluid_extraction` | Network host | Keep exporter and tank adjacent. Use another node. |
| Crafting Job Counter · `crafting_monitor` | Network host | A free face on another node leaves the crafting device available. |
| Crafting Progress Gauge · `crafting_progress` | Network host | Keep processing and chain faces open. Use another node. |
| Crafting Backlog Gauge · `crafting_backlog` | Network host | Keep the monitor usable. Use another node. |
| Crafting Error Counter · `crafting_errors` | Network host | Mount away from diagnostic controls and machine inputs. |
| Pattern Counter · `pattern_index` | Network host | Preserve local pattern slots and machine access. Mount on another node. |

### Source checks

- [Machinometry RS a0eeb29](https://github.com/UpperMoon0/Machinometry-Refined-Storage/tree/a0eeb29). The shared `Dial.create` and the corresponding Forge 1.12.2 enum create panels. [Modern Monitor.sample](https://github.com/UpperMoon0/Machinometry-Refined-Storage/blob/a0eeb29/shared/modern/java/com/nstut/machinometry/rs/Monitor.java#L108-L205) and the Forge 1.12.2, 1.16.5 and 1.20.1 `Monitor.java` switches specify each target. [ProbeBlock placement](https://github.com/UpperMoon0/Machinometry/blob/fd75f08/shared/probes/src/main/java/com/nstut/machinometry/api/ProbeBlock.java#L44-L58) uses the clicked face.
- [RS 2.0.13 StorageMonitorBlock.attack](https://github.com/refinedmods/refinedstorage2/blob/v2.0.13/refinedstorage-common/src/main/java/com/refinedmods/refinedstorage/common/storagemonitor/StorageMonitorBlock.java#L83-L102) and [3.5.0](https://github.com/refinedmods/refinedstorage2/blob/v3.5.0/refinedstorage-common/src/main/java/com/refinedmods/refinedstorage/common/storagemonitor/StorageMonitorBlock.java#L85-L101) require a front hit for extraction. Legacy `NetworkNodeStorageMonitor.extract` v1.6.16 lines 118–120 and `StorageMonitorNetworkNode.extract` v1.9.18 and v1.12.4 lines 177–179 check the same condition.
- [Wireless transmitter](https://github.com/refinedmods/refinedstorage2/blob/v2.0.13/refinedstorage-common/src/main/java/com/refinedmods/refinedstorage/common/networking/WirelessTransmitterConnectionStrategy.java#L19-L35) tests a single direction, also in 3.5.0. Legacy `WirelessTransmitterNetworkNode` v1.9.18 and v1.12.4 line 79 checks the configured direction. [RS 1.6.16](https://github.com/refinedmods/refinedstorage/blob/v1.6.16/src/main/java/com/raoulvdberge/refinedstorage/apiimpl/network/node/NetworkNodeWirelessTransmitter.java#L78-L90) uses DOWN.
- [AutocrafterBlockEntity.getConnectedMachine](https://github.com/refinedmods/refinedstorage2/blob/v2.0.13/refinedstorage-common/src/main/java/com/refinedmods/refinedstorage/common/autocrafting/autocrafter/AutocrafterBlockEntity.java#L178-L200) looks one block along its direction. Legacy `NetworkNodeCrafter` v1.6.16 lines 285, 296 and 391 and `CrafterNetworkNode` v1.12.4 lines 264, 275 and 371 use the facing machine. The external bridge checks its directed provider in `Monitor.sample`.
- Scope is source inspection of Forge 1.12.2, 1.16.5 and 1.20.1 and shared Fabric/NeoForge 1.21.1 and 26.1.2 adapters. No RS 26.2 build. No exhaustive in-world click or placement tests were performed for this audit.

## Recommended changes

1. **Resolve the exact target independently of the visible dial.** Add an optional local offset mount in the foundation, retaining direct placement by default. Select the target block and, where needed, the exact part side or resource face. A P2P gauge beside a cable must still read the selected tunnel’s external node. A nearby generic cable reading is not equivalent.
2. **Prefer supported wall blocks for whole structures.** Highlight valid casings and tank segments in placement previews and guides. For the legacy evaporation controller, resolve membership through a loaded wall tile and reject unformed or replaced structures. Keep individual machine measurements local.
3. **Protect known working space.** Reject definite conflicts such as an occupied tunnel route. Warn on configurable ports, redstone feedback and maintenance access. Avoid blanket front-face restrictions. Some blocks have several valid interactions and some players intentionally build a dedicated monitor.
4. **Allow several readouts for one device.** Multiple nearby dials can share a read-only subscription to the same drive. Keep access checks, side selection, range, chunk presence, identity and network changes authoritative on the server. Invalidate on removal or replacement. Never create a transport bridge or force a chunk to load.
5. **Verify operation alongside the reading.** Exercise transfer, front clicks, wrench access, active jobs, power, redstone, reformation and removal before and after mounting. Include a live P2P circuit, a recessed panel, a single-port generator, a drive with more than six readouts and an evaporation controller. These are proposed acceptance tests.

These changes are recommendations. The placement tables describe the current builds.
