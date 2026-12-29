package com.nstut.machinometry.checks;

import com.nstut.machinometry.api.ComputerReadings;
import com.nstut.machinometry.api.ProbeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

final class PanelSuite {
    private static Block instrument(String name) {
        return BuiltInRegistries.BLOCK.entrySet().stream()
                .filter(e -> e.getKey().location().toString().equals("machinometry:" + name))
                .findFirst().orElseThrow().getValue();
    }

    private static void expect(GameTestHelper test, BlockPos barrel, String amount) {
        for (Direction side : Direction.values()) {
            var sample = ComputerReadings.read(test.getLevel().getBlockEntity(barrel.relative(side)));
            boolean available = amount != null;
            test.assertTrue(sample != null && Boolean.valueOf(available).equals(sample.get("available"))
                    && (available ? amount.equals(sample.get("valueExact")) : !sample.containsKey("valueExact"))
                    && "needle".equals(sample.get("displayStyle")), side + " expected " + amount + ", saw " + sample);
        }
    }

    static void offset(GameTestHelper test) {
        ServerLevel world = test.getLevel();
        var pos = test.absolutePos(new BlockPos(1, 1, 1));
        var display = pos.east(2);
        var furnace = pos.south(2);
        var top = furnace.east(2);
        var side = top.above();
        world.setBlockAndUpdate(furnace, Blocks.FURNACE.defaultBlockState());
        world.setBlockAndUpdate(top, instrument("inventory_gauge").defaultBlockState());
        world.setBlockAndUpdate(side, instrument("inventory_gauge").defaultBlockState());
        var ingredients = (com.nstut.machinometry.api.OffsetPanel) world.getBlockEntity(top);
        var fuel = (com.nstut.machinometry.api.OffsetPanel) world.getBlockEntity(side);
        test.assertTrue(!ingredients.bind(side, Direction.WEST), "gauge-to-gauge binding");
        test.assertTrue(ingredients.bind(furnace, Direction.UP) && fuel.bind(furnace, Direction.WEST),
                "could not bind two faces of a furnace");
        world.setBlockAndUpdate(furnace.above(), Blocks.HOPPER.defaultBlockState());
        ((net.minecraft.world.Container) world.getBlockEntity(furnace.above()))
                .setItem(0, new ItemStack(Items.RAW_IRON, 3));
        world.setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState());
        world.setBlockAndUpdate(pos.above(), Blocks.HOPPER.defaultBlockState());
        world.setBlockAndUpdate(display, instrument("inventory_gauge").defaultBlockState());
        var panel = (com.nstut.machinometry.api.OffsetPanel) world.getBlockEntity(display);
        test.assertTrue(!panel.bind(display, Direction.NORTH) && !panel.bind(display.east(9), Direction.WEST),
                "accepted a self or distant target");
        test.assertTrue(panel.canBind(pos, Direction.UP) && !panel.isOffset(), "preview changed the saved target");
        test.assertTrue(panel.bind(pos, Direction.UP), "occupied port was inaccessible");
        var incompatible = display.above();
        world.setBlockAndUpdate(incompatible, Blocks.ENCHANTING_TABLE.defaultBlockState());
        String saved = panel.mount().save();
        test.assertTrue(world.getBlockEntity(incompatible) != null && !panel.canBind(incompatible, Direction.DOWN)
                && !panel.bind(incompatible, Direction.DOWN) && saved.equals(panel.mount().save()),
                "a non-inventory block entity replaced the saved target");
        ((BarrelBlockEntity) world.getBlockEntity(pos)).setItem(0, new ItemStack(Items.COAL, 23));
        test.runAfterDelay(12, () -> {
            var reading = ComputerReadings.read(world.getBlockEntity(display));
            test.assertTrue("23".equals(reading.get("valueExact")) && world.getBlockState(pos.above()).is(Blocks.HOPPER),
                    "lost hopper or wrong barrel reading " + reading);
            world.removeBlock(pos, false);
            world.setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState());
        });
        test.runAfterDelay(24, () -> {
            var reading = ComputerReadings.read(world.getBlockEntity(display));
            test.assertTrue(Boolean.FALSE.equals(reading.get("available")) && "unavailable".equals(reading.get("status")), "followed a replacement barrel " + reading);
            test.assertTrue(panel.bind(pos, Direction.UP), "could not rebind");
        });
        test.runAfterDelay(36, () -> {
            var reading = ComputerReadings.read(world.getBlockEntity(display));
            test.assertTrue("0".equals(reading.get("valueExact")), "replacement unavailable " + reading);
            var input = ComputerReadings.read(world.getBlockEntity(top));
            var fuelSlot = ComputerReadings.read(world.getBlockEntity(side));
            test.assertTrue("3".equals(input.get("valueExact")) && "0".equals(fuelSlot.get("valueExact")),
                    "hopper or sided furnace view failed " + input + " / " + fuelSlot);
            test.succeed();
        });
    }

    static void sixFaces(GameTestHelper test) {
        ServerLevel world = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2,2,2));
        world.setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState());
        var barrel = (BarrelBlockEntity) world.getBlockEntity(pos);
        var gauge = instrument("inventory_gauge").defaultBlockState();
        for (Direction side : Direction.values())
            world.setBlockAndUpdate(pos.relative(side), gauge.setValue(ProbeBlock.FACING, side));
        test.runAfterDelay(12, () -> {
            expect(test, pos, "0");
            barrel.setItem(0, new ItemStack(Items.IRON_INGOT, 57));
        });
        test.runAfterDelay(24, () -> {
            expect(test, pos, "57");
            barrel.clearContent();
            world.removeBlock(pos, false);
        });
        test.runAfterDelay(36, () -> {
            expect(test, pos, null);
            world.setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState());
        });
        test.runAfterDelay(48, () -> {
            expect(test, pos, "0");
            test.succeed();
        });
    }

    static void idle(GameTestHelper test) {
        var world = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2,2,2));
        for (var side : new Direction[]{Direction.UP, Direction.DOWN})
            world.setBlockAndUpdate(pos.relative(side), Blocks.BARREL.defaultBlockState());
        var input = (BarrelBlockEntity) world.getBlockEntity(pos.above());
        var output = (BarrelBlockEntity) world.getBlockEntity(pos.below());
        input.setItem(0, new ItemStack(Items.IRON_INGOT, 57));
        world.setBlockAndUpdate(pos, instrument("item_flow_meter").defaultBlockState()
                .setValue(ProbeBlock.FACING, Direction.DOWN));
        test.runAfterDelay(45, () -> {
            var sample = ComputerReadings.read(world.getBlockEntity(pos));
            test.assertTrue(input.getItem(0).getCount() == 57 && output.isEmpty(), "Meter initiated a transfer");
            test.assertTrue(sample != null && "0".equals(sample.get("totalExact"))
                    && "0".equals(sample.get("valueExact")) && "digital".equals(sample.get("displayStyle"))
                    && "down".equals(sample.get("outputFace")) && "up".equals(sample.get("inputFace")),
                    "Invalid passive vertical reading " + sample);
            test.succeed();
        });
    }
}
