package com.nstut.machinometry.forge;

import dan200.computercraft.api.ComputerCraftAPI;
import dan200.computercraft.api.lua.ILuaContext;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.IPeripheral;
import net.minecraft.tileentity.TileEntity;

/** The pre-annotation peripheral API is shared by ComputerCraft and CC:Tweaked. */
final class MeterPeripheral implements IPeripheral {
    private final TileEntity tile;

    private MeterPeripheral(TileEntity tile) { this.tile = tile; }

    static void register() {
        ComputerCraftAPI.registerPeripheralProvider((world, pos, side) -> {
            TileEntity tile = MeterSnapshot.find(world, pos);
            return tile == null ? null : new MeterPeripheral(tile);
        });
    }

    @Override public String getType() { return "machinometry"; }
    @Override public String[] getMethodNames() { return new String[]{"getReading", "isAvailable"}; }

    @Override public Object[] callMethod(IComputerAccess computer, ILuaContext context, int method, Object[] args)
            throws LuaException, InterruptedException {
        if (method != 0 && method != 1) throw new LuaException("No such method");
        return context.executeMainThreadTask(() -> {
            java.util.Map<String, Object> reading = MeterSnapshot.read(tile);
            return new Object[]{method == 0 ? reading : reading.get("available")};
        });
    }

    @Override public boolean equals(IPeripheral other) {
        return other instanceof MeterPeripheral && ((MeterPeripheral) other).tile == tile;
    }
}
