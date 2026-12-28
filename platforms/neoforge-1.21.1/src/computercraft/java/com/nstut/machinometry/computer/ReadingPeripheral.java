package com.nstut.machinometry.computer;

import com.nstut.machinometry.api.ComputerReadings;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Read snapshots only. Never open an inventory or invoke a transfer on behalf of Lua. */
public final class ReadingPeripheral implements IPeripheral {
    private static final Map<String, Object> DISCONNECTED = Map.of("available", false);
    private final BlockEntity instrument;

    public ReadingPeripheral(BlockEntity instrument) {
        this.instrument = instrument;
    }

    @Override public String getType() {
        return "machinometry";
    }

    @Override public boolean equals(IPeripheral other) {
        return other instanceof ReadingPeripheral peripheral && peripheral.instrument == instrument;
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> getReading() {
        // A queued Lua call can outlive a block, including replacement at the same coordinates.
        if (instrument.isRemoved() || !(instrument.getLevel() instanceof ServerLevel level)
                || !level.hasChunkAt(instrument.getBlockPos())
                || level.getBlockEntity(instrument.getBlockPos()) != instrument) return DISCONNECTED;
        Map<String, Object> reading = ComputerReadings.read(instrument);
        return reading == null ? DISCONNECTED : reading;
    }

    @LuaFunction(mainThread = true)
    public final boolean isAvailable() {
        return Boolean.TRUE.equals(getReading().get("available"));
    }
}
