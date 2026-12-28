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
