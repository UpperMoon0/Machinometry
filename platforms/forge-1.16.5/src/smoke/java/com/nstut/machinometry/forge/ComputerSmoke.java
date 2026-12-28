package com.nstut.machinometry.forge;

import dan200.computercraft.api.peripheral.IPeripheral;
import java.util.Map;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityInject;

final class ComputerSmoke {
    @CapabilityInject(IPeripheral.class)
    private static Capability<IPeripheral> peripheral;

    private static MeterPeripheral find(World world, BlockPos pos) {
        return (MeterPeripheral) world.getBlockEntity(pos).getCapability(peripheral, Direction.EAST)
                .orElseThrow(IllegalStateException::new);
    }

    static void check(World world, BlockPos flow, BlockPos gauge, boolean available) {
        MeterPeripheral meter = find(world, flow);
        MeterPeripheral dial = find(world, gauge);
        Map<String, Object> result = meter.getReading();
        if (!"machinometry".equals(meter.getType()) || !"64".equals(result.get("totalExact"))
                || available != dial.isAvailable()) throw new AssertionError("Incorrect CC:Tweaked snapshot " + result);
        System.out.println("MACHINOMETRY_CC_PASS available=" + available);
    }
}
