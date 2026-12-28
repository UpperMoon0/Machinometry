package com.nstut.machinometry.neoforge;

import com.nstut.machinometry.api.ProbeTypes;
import com.nstut.machinometry.computer.ReadingPeripheral;
import dan200.computercraft.api.peripheral.PeripheralCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** Loaded only when CC is present. Expose all faces without changing transport capabilities. */
final class ComputerCraftBridge {
    private ComputerCraftBridge() {}

    static void register(RegisterCapabilitiesEvent event) {
        var peripheral = PeripheralCapability.get();
        event.registerBlockEntity(peripheral, MachinometryNeoForge.FLOW_METER_BLOCK_ENTITY.get(),
                (meter, side) -> new ReadingPeripheral(meter));
        event.registerBlockEntity(peripheral, MachinometryNeoForge.GAUGE_BLOCK_ENTITY.get(),
                (gauge, side) -> new ReadingPeripheral(gauge));
        event.registerBlockEntity(peripheral, ProbeTypes.type,
                (probe, side) -> new ReadingPeripheral(probe));
    }
}
