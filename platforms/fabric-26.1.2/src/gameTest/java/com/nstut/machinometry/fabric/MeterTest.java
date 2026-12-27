package com.nstut.machinometry.fabric;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

public final class MeterTest {
    @GameTest(maxTicks = 100)
    public void transfer(GameTestHelper test) {
        var meter = new BlockPos(2, 2, 2);
        var barrel = meter.east();
        test.setBlock(barrel, Blocks.BARREL);
        test.setBlock(meter, FabricContent.ITEM_FLOW_METER.defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));
        var inventory = test.getBlockEntity(barrel, BarrelBlockEntity.class);
        var entity = test.getBlockEntity(meter, FlowMeterBlockEntity.class);
        var input = ItemStorage.SIDED.find(test.getLevel(), test.absolutePos(meter), Direction.WEST);
        test.assertTrue(input != null, "No rear item port");
        var iron = ItemVariant.of(Items.IRON_INGOT);
        try (var outer = Transaction.openOuter()) {
            try (var inner = outer.openNested()) {
                test.assertTrue(input.insert(iron, 15, inner) == 15, "Nested insert");
                inner.commit();
            }
        }
        test.assertTrue(inventory.isEmpty() && entity.readout().contains("total 0 items"), "Aborted transaction leaked");
        try (var outer = Transaction.openOuter()) {
            test.assertTrue(input.insert(iron, 7, outer) == 7, "Accepted items");
            try (var inner = outer.openNested()) {
                test.assertTrue(input.insert(iron, 5, inner) == 5, "Nested rollback");
            }
            outer.commit();
        }
        test.assertTrue(inventory.getItem(0).getCount() == 7 && entity.readout().contains("total 7 items"), "Double-counted transfer");
        test.setBlock(barrel, Blocks.AIR);
        try (var tx = Transaction.openOuter()) {
            test.assertTrue(input.insert(iron, 5, tx) == 0, "Removed receiver accepted items");
            tx.commit();
        }
        test.assertTrue(entity.readout().contains("total 7 items"), "Rejected transfer counted");
        test.succeed();
    }
}
