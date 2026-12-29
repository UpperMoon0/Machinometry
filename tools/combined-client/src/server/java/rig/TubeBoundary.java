package rig;

import com.nstut.machinometry.api.ComputerReadings;
import com.nstut.machinometry.api.ProbeBlock;
import com.nstut.machinometry.api.ProbeBlockEntity;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.RelativeSide;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.registries.MekanismChemicals;
import mekanism.common.tile.TileEntityChemicalTank;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.transmitter.TileEntityPressurizedTube;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Check network emissions against receiver space, including delayed acceptance. */
@GameTestHolder("inspection_rig")
@PrefixGameTestTemplate(false)
public final class TubeBoundary {
    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    }

    @GameTest(template = "empty", timeoutTicks = 90)
    public static void chemicalBackpressure(GameTestHelper test) {
        var center = new BlockPos(4, 2, 4);
        var sides = new Direction[]{Direction.WEST, Direction.EAST, Direction.SOUTH};
        var probes = new ProbeBlockEntity[3];
        var receivers = new TileEntityChemicalTank[3];
        long[] totals = new long[3];
        for (int i = 0; i < sides.length; i++) {
            var sink = center.relative(sides[i], 2);
            test.setBlock(sink, block("mekanism:basic_chemical_tank"));
            TileEntityChemicalTank receiver = test.getBlockEntity(sink);
            receivers[i] = receiver;
            var input = RelativeSide.fromDirections(receiver.getDirection(), sides[i].getOpposite());
            receiver.getConfig().getConfig(TransmissionType.CHEMICAL).setDataType(DataType.INPUT, input);
            receiver.getConfig().sideChanged(TransmissionType.CHEMICAL, input);
            var tank = receiver.getChemicalTank();
            // The three branches have 0, 1 and 2 mB free. Only 3 mB can leave the network.
            tank.setStack(MekanismChemicals.HYDROGEN.asStack(tank.getCapacity() - i));
        }
        var tube = block("mekanism:basic_pressurized_tube");
        test.setBlock(center, tube);
        for (int i = 0; i < sides.length; i++) {
            var branch = center.relative(sides[i]);
            test.setBlock(branch, tube);
            test.setBlock(branch.above(), block("machinometry_mekanism:chemical_flow").defaultBlockState()
                    .setValue(ProbeBlock.FACING, Direction.UP));
            probes[i] = test.getBlockEntity(branch.above());
        }
        TileEntityPressurizedTube hub = test.getBlockEntity(center);
        test.runAfterDelay(20, () -> {
            var network = hub.getTransmitter().getTransmitterNetwork();
            test.assertTrue(network != null && network.getAcceptorCount() == 3, "Expected three receivers");
            var buffer = network.getChemicalTank();
            var supply = MekanismChemicals.HYDROGEN.asStack(20);
            test.assertTrue(buffer.insert(supply, Action.SIMULATE, AutomationType.INTERNAL).isEmpty()
                    && buffer.isEmpty(), "Simulation changed the tube buffer");
            test.assertTrue(buffer.insert(supply, Action.EXECUTE, AutomationType.INTERNAL).isEmpty(), "Tube rejected supply");
        });
        // Every meter observes the entire network, even the branch blocked by a full tank.
        for (int tick = 21; tick <= 60; tick++) {
            test.runAfterDelay(tick, () -> {
                for (int i = 0; i < probes.length; i++) {
                    var sample = ComputerReadings.read(probes[i]);
                    test.assertTrue("network".equals(sample.get("scope")) && "output".equals(sample.get("direction"))
                            && "mB/t".equals(sample.get("unit")) && Boolean.TRUE.equals(sample.get("available")),
                            "Missing network observation " + sample);
                    totals[i] += Long.parseLong((String) sample.get("valueExact"));
                }
            });
        }
        test.runAfterDelay(40, () -> {
            for (int i = 0; i < probes.length; i++) {
                test.assertTrue(totals[i] == 3, "Wrong partial emission " + totals[i]);
                test.assertTrue(receivers[i].getChemicalTank().getNeeded() == 0, "Unfilled branch " + i);
            }
            test.assertTrue(hub.getTransmitter().getTransmitterNetwork().getChemicalTank().getStored() == 17,
                    "Unaccepted material vanished");
            // Release space on only the previously blocked branch.
            var tank = receivers[0].getChemicalTank();
            tank.setStack(MekanismChemicals.HYDROGEN.asStack(tank.getCapacity() - 17));
        });
        test.runAfterDelay(61, () -> {
            for (int i = 0; i < probes.length; i++) {
                test.assertTrue(totals[i] == 20 && probes[i].reading().value().signum() == 0,
                        "Branch " + i + " missed delayed delivery or stayed active, total " + totals[i]);
            }
            test.assertTrue(receivers[0].getChemicalTank().getNeeded() == 0
                    && hub.getTransmitter().getTransmitterNetwork().getChemicalTank().isEmpty(), "Buffered gas failed to drain");
            test.succeed();
        });
    }
}
