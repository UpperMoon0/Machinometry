package rig;

import com.nstut.machinometry.api.InlineMeter;
import com.nstut.machinometry.api.ProbeBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** -PrigSide=inline. Check both axes with real committed deposits, including a return to idle. */
final class InlineInspection {
    private static final String[] KINDS = {"item", "fluid", "energy"};
    private static final String[] UNITS = {"items", "mB", "FE"};
    private static final int[] MAX = {64, 1000, 1000};

    private static volatile int divisor;
    private static final Direction[] OUTPUTS = {Direction.NORTH, Direction.UP};

    private static BlockPos position(int i, Direction dir) {
        return new BlockPos(0, dir == Direction.UP ? 66 : 64, (1 - i) * 3);
    }

    static void drive(ServerTickEvent.Pre event) {
        int scale = divisor;
        if (scale == 0) return;
        var world = event.getServer().overworld();
        for (Direction dir : OUTPUTS) {
            var input = dir.getOpposite();
            var item = position(0, dir);
            ((BarrelBlockEntity) world.getBlockEntity(item.relative(dir))).clearContent();
            var rest = world.getCapability(Capabilities.ItemHandler.BLOCK, item, input)
                    .insertItem(0, new ItemStack(Items.IRON_INGOT, MAX[0] / scale), false);
            int fluid = world.getCapability(Capabilities.FluidHandler.BLOCK, position(1, dir), input)
                    .fill(new FluidStack(Fluids.WATER, MAX[1] / scale), FluidAction.EXECUTE);
            int power = world.getCapability(Capabilities.EnergyStorage.BLOCK, position(2, dir), input)
                    .receiveEnergy(MAX[2] / scale, false);
            if (!rest.isEmpty() || fluid != MAX[1] / scale || power != MAX[2] / scale)
                throw new AssertionError("Rejected " + dir + " deposit " + rest + ", " + fluid + ", " + power);
        }
    }

    static void tick(Minecraft mc, int tick) {
        var server = mc.getSingleplayerServer();
        mc.options.hideGui = true;
        if (tick == 10) server.execute(() -> {
            var world = server.overworld();
            var player = server.getPlayerList().getPlayers().get(0);
            player.teleportTo(world, 6, 64, .5, 90, 1);
            world.setDayTime(4500);
            for (int x = -8; x <= 8; x++) {
                for (int z = -7; z <= 7; z++)
                    world.setBlockAndUpdate(new BlockPos(x, 63, z), net.minecraft.world.level.block.Blocks.POLISHED_ANDESITE.defaultBlockState());
            }
            for (int i = 0; i < 3; i++) {
                var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("machinometry:" + KINDS[i] + "_flow_meter"));
                String host = new String[]{"minecraft:barrel", "mekanism:ultimate_fluid_tank", "mekanism:ultimate_energy_cube"}[i];
                var state = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(host)).defaultBlockState();
                for (Direction dir : OUTPUTS) {
                    var pos = position(i, dir);
                    for (Direction end : new Direction[]{dir, dir.getOpposite()}) {
                        world.setBlockAndUpdate(pos.relative(end), state);
                        if (world.getBlockEntity(pos.relative(end)) instanceof mekanism.common.tile.TileEntityEnergyCube cube) {
                            var ports = cube.getConfig().getConfig(mekanism.common.lib.transmitter.TransmissionType.ENERGY);
                            for (var face : mekanism.api.RelativeSide.values())
                                ports.setDataType(mekanism.common.tile.component.config.DataType.INPUT, face);
                            ports.setEjecting(false);
                        }
                    }
                    world.setBlockAndUpdate(pos, block.defaultBlockState().setValue(ProbeBlock.FACING, dir));
                }
            }
        });
        if (tick == 60) divisor = 2;
        if (tick == 110) divisor = 1;
        if (tick == 160) divisor = 0;
        if (tick == 45 || tick == 95 || tick == 145 || tick == 195) {
            for (int i = 0; i < 3; i++) for (Direction dir : OUTPUTS) {
                var pos = position(i, dir);
                var meter = (InlineMeter) mc.level.getBlockEntity(pos);
                int amount = divisor == 0 ? 0 : MAX[i] / divisor;
                String expected = (amount == 1000 ? "1.00k" : Integer.toString(amount)) + " " + UNITS[i] + "/t";
                if (meter == null || !meter.displayRate().equals(expected))
                    throw new AssertionError("Expected " + expected + " at " + pos + ", got " +
                            (meter == null ? "missing" : meter.displayRate()));
            }
        }
        if (tick == 50 || tick == 100 || tick == 150)
            Screenshot.grab(mc.gameDirectory, "inline-" + tick + ".png", mc.getMainRenderTarget(), System.out::println);
        if (tick == 205) mc.stop();
    }
}
