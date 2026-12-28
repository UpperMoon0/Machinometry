package com.nstut.machinometry.forge;

import dan200.computercraft.ComputerCraft;
import dan200.computercraft.api.lua.ILuaContext;
import dan200.computercraft.api.lua.ILuaTask;
import dan200.computercraft.api.peripheral.IPeripheral;
import java.lang.reflect.Proxy;
import java.util.Map;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

final class ComputerSmoke {
    static void check(World world, BlockPos flow, BlockPos gauge, boolean available) {
        // Already on the server tick. Dispatch the task synchronously without a Lua VM.
        ILuaContext context = (ILuaContext) Proxy.newProxyInstance(ILuaContext.class.getClassLoader(),
                new Class<?>[]{ILuaContext.class}, (proxy, method, args) -> {
                    if (!method.getName().equals("executeMainThreadTask")) throw new AssertionError(method);
                    return ((ILuaTask) args[0]).execute();
                });
        IPeripheral meter = ComputerCraft.getPeripheralAt(world, flow, EnumFacing.EAST);
        IPeripheral dial = ComputerCraft.getPeripheralAt(world, gauge, EnumFacing.EAST);
        try {
            Map<?, ?> result = (Map<?, ?>) meter.callMethod(null, context, 0, new Object[0])[0];
            if (!"machinometry".equals(meter.getType()) || !"64".equals(result.get("totalExact"))
                    || !Boolean.valueOf(available).equals(dial.callMethod(null, context, 1, new Object[0])[0]))
                throw new AssertionError("Incorrect ComputerCraft snapshot " + result);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        System.out.println("MACHINOMETRY_CC_PASS available=" + available);
    }
}
