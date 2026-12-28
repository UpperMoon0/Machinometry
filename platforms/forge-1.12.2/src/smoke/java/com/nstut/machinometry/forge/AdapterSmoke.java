package com.nstut.machinometry.forge;

import java.util.Map;
import li.cil.oc.api.Driver;
import li.cil.oc.api.network.Component;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

final class AdapterSmoke {
    private static Component component(World world, BlockPos pos) {
        return (Component) Driver.driverFor(world, pos, EnumFacing.EAST)
                .createEnvironment(world, pos, EnumFacing.EAST).node();
    }

    static void check(World world, BlockPos flow, BlockPos gauge, boolean available) {
        Component meter = component(world, flow);
        Component dial = component(world, gauge);
        try {
            Object table = meter.invoke("getReading", null)[0];
            Map<?, ?> result = scala.collection.JavaConverters.mapAsJavaMapConverter(
                    (scala.collection.Map<?, ?>) table).asJava();
            if (!"machinometry".equals(meter.name()) || !"64".equals(result.get("totalExact"))
                    || !Boolean.valueOf(available).equals(dial.invoke("isAvailable", null)[0]))
                throw new AssertionError("Incorrect OpenComputers snapshot " + result);
        } catch (Exception e) {
            throw new AssertionError(e);
        } finally {
            dial.remove();
            meter.remove();
        }
        System.out.println("MACHINOMETRY_OC_PASS available=" + available);
    }
}
