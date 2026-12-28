package rig;

import appeng.api.config.Actionable;
import appeng.api.networking.GridHelper;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEItems;
import com.nstut.machinometry.api.ProbeBlock;
import com.nstut.machinometry.api.ProbeBlockEntity;
import com.nstut.machinometry.neoforge.MachinometryNeoForge.FlowMeterBlockEntity;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.tile.TileEntityEnergyCube;
import mekanism.common.tile.TileEntityFluidTank;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.common.registries.MekanismChemicals;
import mekanism.common.tile.TileEntityChemicalTank;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@Mod("inspection_rig")
@GameTestHolder("inspection_rig")
@PrefixGameTestTemplate(false)
public final class ServerPanel {
    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void passiveMeters(GameTestHelper test) {
        var level = test.getLevel();
        var item = test.absolutePos(new BlockPos(1, 2, 3));
        var fluid = item.east(2);
        var energy = item.east(4);
        for (var pos : new BlockPos[]{item.north(), item.south()})
            level.setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState());
        for (var pos : new BlockPos[]{fluid.north(), fluid.south()})
            level.setBlockAndUpdate(pos, block("mekanism:basic_fluid_tank").defaultBlockState());
        for (var pos : new BlockPos[]{energy.north(), energy.south()}) {
            level.setBlockAndUpdate(pos, block("mekanism:basic_energy_cube").defaultBlockState());
            var cube = (TileEntityEnergyCube) level.getBlockEntity(pos);
            cube.setFacing(Direction.NORTH);
            var ports = cube.getConfig().getConfig(TransmissionType.ENERGY);
            ports.setDataType(mekanism.common.tile.component.config.DataType.OUTPUT, mekanism.api.RelativeSide.FRONT);
            ports.setDataType(mekanism.common.tile.component.config.DataType.INPUT, mekanism.api.RelativeSide.BACK);
            cube.getConfig().getConfig(TransmissionType.ENERGY).setEjecting(false);
        }
        var source = (BarrelBlockEntity) level.getBlockEntity(item.south());
        var tank = (TileEntityFluidTank) level.getBlockEntity(fluid.south());
        var battery = (TileEntityEnergyCube) level.getBlockEntity(energy.south());
        source.setItem(0, new ItemStack(Items.IRON_INGOT, 13));
        tank.fluidTank.setStack(new FluidStack(Fluids.WATER, 4000));
        battery.getEnergyContainer().setEnergy(10000);
        level.setBlockAndUpdate(item, block("machinometry:item_flow_meter").defaultBlockState());
        level.setBlockAndUpdate(fluid, block("machinometry:fluid_flow_meter").defaultBlockState());
        level.setBlockAndUpdate(energy, block("machinometry:energy_flow_meter").defaultBlockState());

        test.runAfterDelay(40, () -> {
            test.assertTrue(source.getItem(0).getCount() == 13 &&
                    ((BarrelBlockEntity) level.getBlockEntity(item.north())).isEmpty(), "Idle item transfer");
            test.assertTrue(tank.fluidTank.getFluidAmount() == 4000 &&
                    ((TileEntityFluidTank) level.getBlockEntity(fluid.north())).fluidTank.isEmpty(), "Idle fluid transfer");
            test.assertTrue(battery.getEnergyContainer().getEnergy() == 10000 &&
                    ((TileEntityEnergyCube) level.getBlockEntity(energy.north())).getEnergyContainer().isEmpty(), "Idle energy transfer");
            // Prove the endpoints really are usable without committing a transfer.
            test.assertTrue(level.getCapability(Capabilities.ItemHandler.BLOCK, item, Direction.NORTH)
                    .extractItem(0, 1, true).getCount() == 1 && level.getCapability(Capabilities.ItemHandler.BLOCK, item, Direction.SOUTH)
                    .insertItem(0, new ItemStack(Items.IRON_INGOT), true).isEmpty(), "Unusable item ports");
            test.assertTrue(level.getCapability(Capabilities.FluidHandler.BLOCK, fluid, Direction.NORTH)
                    .drain(100, FluidAction.SIMULATE).getAmount() == 100 && level.getCapability(Capabilities.FluidHandler.BLOCK, fluid, Direction.SOUTH)
                    .fill(new FluidStack(Fluids.WATER, 100), FluidAction.SIMULATE) == 100, "Unusable fluid ports");
            test.assertTrue(level.getCapability(Capabilities.EnergyStorage.BLOCK, energy, Direction.NORTH)
                    .extractEnergy(10, true) > 0 && level.getCapability(Capabilities.EnergyStorage.BLOCK, energy, Direction.SOUTH)
                    .receiveEnergy(10, true) > 0, "Unusable energy ports");
            for (var pos : new BlockPos[]{item, fluid, energy})
                test.assertTrue(((FlowMeterBlockEntity) level.getBlockEntity(pos)).readout().contains("total 0 "),
                        "Idle or simulated transfer counted at " + pos);
            test.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void refitLegacyShaftGauge(GameTestHelper test) {
        var level = test.getLevel();
        var shaft = test.absolutePos(new BlockPos(3, 2, 3));
        var meter = shaft.south();
        var plain = block("machinometry_create:precision_tachometer").defaultBlockState()
                .setValue(ProbeBlock.FACING, Direction.SOUTH);
        var axis = net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS;
        level.setBlockAndUpdate(shaft, block("create:shaft").defaultBlockState().setValue(axis, Direction.Axis.X));
        level.setBlockAndUpdate(meter, plain);
        test.runAfterDelay(15, () -> {
            var fitted = level.getBlockState(meter);
            test.assertTrue(!fitted.equals(plain), "Missing initial bearing");
            // Emulate a saved pre-collar block after the placement tick has already passed.
            level.setBlock(meter, plain, Block.UPDATE_CLIENTS);
            level.removeBlockEntity(meter);
            level.setBlockEntity(new ProbeBlockEntity(meter, plain));
            test.assertTrue(level.getBlockState(meter).equals(plain), "Expected a plain pre-upgrade dial");
            test.runAfterDelay(15, () -> {
                test.assertTrue(level.getBlockState(meter).equals(fitted), "First reading did not refit bearing");
                test.assertTrue(level.getBlockState(shaft).getValue(axis) == Direction.Axis.X, "Replaced shaft");
                test.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 320)
    public static void combined(GameTestHelper test) {
        var world = test.getLevel();
        var origin = new BlockPos(1, 2, 3);
        var machines = new String[]{"create:creative_motor", "ae2:creative_energy_cell", "ae2:drive",
                "ae2:1k_crafting_storage", "mekanism:basic_chemical_tank", "refinedstorage:creative_controller"};
        var instruments = new String[]{"machinometry_create:precision_tachometer", "machinometry_ae2:cell_occupancy",
                "machinometry_ae2:storage_bytes", "machinometry_ae2:cpu_usage",
                "machinometry_mekanism:chemical_tank", "machinometry_refined_storage:node_activity"};
        for (int i = 0; i < machines.length; i++) {
            test.setBlock(origin.east(i), block(machines[i]));
            test.setBlock(origin.east(i).south(), block(instruments[i]).defaultBlockState()
                    .setValue(ProbeBlock.FACING, Direction.SOUTH));
        }
        DriveBlockEntity drive = test.getBlockEntity(origin.east(2));
        drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
        var tank = origin.east(4);
        var dial = tank.south();
        var remote = tank.north();
        var spare = remote.west();
        test.setBlock(remote, block(instruments[4]));
        test.setBlock(spare, block(instruments[4]));
        ProbeBlockEntity receiver = test.getBlockEntity(remote);
        ProbeBlockEntity second = test.getBlockEntity(spare);
        test.assertTrue(!receiver.mirrorFrom(test.getBlockEntity(origin.south())), "Accepted different units");
        test.assertTrue(receiver.mirrorFrom(test.getBlockEntity(dial)), "Receiver rejected matching probe");
        test.assertTrue(!second.mirrorFrom(receiver), "Allowed a chain");
        test.runAfterDelay(80, () -> {
            var node = GridHelper.getExposedNode(world, test.absolutePos(origin.east(2)), Direction.SOUTH);
            test.assertTrue(node != null && node.isActive(), "ME grid did not start");
            long accepted = node.getGrid().getStorageService().getInventory().insert(
                    AEItemKey.of(Items.IRON_INGOT), 4000, Actionable.MODULATE, IActionSource.empty());
            test.assertTrue(accepted == 4000, "Unexpected ME insertion");
            fill(test, tank);
        });
        test.runAfterDelay(130, () -> {
            int[] values = {-16, 1, 508, 0, 32000, 1};
            for (int i = 0; i < values.length; i++) {
                ProbeBlockEntity probe = test.getBlockEntity(origin.east(i).south());
                test.assertTrue(probe.reading().available() && probe.reading().value().intValueExact() == values[i],
                        instruments[i] + " returned " + probe.reading());
            }
            outputs(test, dial, 7, false);
            outputs(test, remote, 7, false);
            fill(test, tank);
        });
        test.runAfterDelay(160, () -> {
            outputs(test, dial, 15, true);
            outputs(test, remote, 15, true);
            test.setBlock(tank, Blocks.AIR);
        });
        test.runAfterDelay(190, () -> {
            ProbeBlockEntity probe = test.getBlockEntity(dial);
            test.assertTrue(!probe.reading().available(), "Removed tank retained a reading");
            outputs(test, dial, 0, false);
            outputs(test, remote, 0, false);
            test.assertTrue(!receiver.reading().available(), "Remote retained missing tank");
            test.setBlock(tank, block(machines[4]));
        });
        test.runAfterDelay(220, () -> {
            ProbeBlockEntity probe = test.getBlockEntity(dial);
            test.assertTrue(probe.reading().available() && probe.reading().value().signum() == 0,
                    "Empty replacement tank should report zero");
            outputs(test, dial, 0, false);
            test.assertTrue(receiver.reading().available(), "Remote missed restored tank");
            // No tick intervenes between removal and replacement. The local
            // sample remains valid but now belongs to a different machine.
            test.setBlock(tank, Blocks.AIR);
            test.setBlock(tank, block(machines[4]));
            fill(test, tank);
        });
        test.runAfterDelay(250, () -> {
            test.assertTrue(receiver.reading().available() && receiver.reading().value().intValueExact() == 32000,
                    "Receiver did not follow immediate replacement");
            test.assertTrue(receiver.sampleCount() > 0 && receiver.sampleCount() <= 3, "Mixed histories across tank replacement");
            test.setBlock(dial, Blocks.AIR);
            test.setBlock(dial, block(instruments[4]).defaultBlockState().setValue(ProbeBlock.FACING, Direction.SOUTH));
        });
        test.runAfterDelay(280, () -> {
            test.assertTrue(!receiver.reading().available(), "Replaced source silently reclaimed its receivers");
            test.succeed();
        });
    }

    private static void fill(GameTestHelper test, BlockPos tank) {
        TileEntityChemicalTank entity = test.getBlockEntity(tank);
        var remainder = entity.getChemicalTank().insert(MekanismChemicals.HYDROGEN.asStack(32000),
                Action.EXECUTE, AutomationType.EXTERNAL);
        test.assertTrue(remainder.isEmpty(), "Chemical tank declined hydrogen");
    }

    private static void outputs(GameTestHelper test, BlockPos dial, int expected, boolean alarm) {
        var pos = test.absolutePos(dial);
        var state = test.getLevel().getBlockState(pos);
        test.assertTrue(state.getAnalogOutputSignal(test.getLevel(), pos) == expected, "Wrong comparator output");
        test.assertTrue(state.getSignal(test.getLevel(), pos, Direction.DOWN) == (alarm ? 15 : 0),
                "Wrong redstone alarm");
    }
}
