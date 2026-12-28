package com.nstut.machinometry.fabric;

import com.nstut.machinometry.api.ComputerReadings;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import dan200.computercraft.api.peripheral.PeripheralLookup;
import java.util.Map;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Loaded only when CC: Tweaked is installed. Reads the instrument's existing sample. */
public final class ComputerPeripheral implements IPeripheral {
    private final ComputerReadings.Source source;

    ComputerPeripheral(ComputerReadings.Source source) {
        this.source = source;
    }

    static void register() {
        // Add-ons may register their blocks after our initializer. A fallback
        // reads the current entity instead of snapshotting the probe block set.
        PeripheralLookup.get().registerFallback((level, pos, state, entity, side) ->
                entity instanceof ComputerReadings.Source meter && !entity.isRemoved()
                        ? new ComputerPeripheral(meter) : null);
    }

    @Override
    public String getType() {
        return "machinometry";
    }

    @Override
    public boolean equals(IPeripheral other) {
        return other instanceof ComputerPeripheral peripheral && source == peripheral.source;
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> getReading() {
        if (source instanceof BlockEntity entity && (entity.isRemoved() || entity.getLevel() == null)) {
            return Map.of("available", false);
        }
        return ComputerReadings.read(source);
    }

    @LuaFunction(mainThread = true)
    public final boolean isAvailable() {
        return Boolean.TRUE.equals(getReading().get("available"));
    }
}
