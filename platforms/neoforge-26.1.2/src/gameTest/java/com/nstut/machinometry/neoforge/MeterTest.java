package com.nstut.machinometry.neoforge;

import com.nstut.machinometry.neoforge.MachinometryNeoForge.FlowMeterBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

@EventBusSubscriber(modid = MachinometryNeoForge.MOD_ID)
public final class MeterTest {
    private static final Identifier FLOW = Identifier.fromNamespaceAndPath(MachinometryNeoForge.MOD_ID, "meter_transfer");

    @SubscribeEvent
    public static void functions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, FLOW, () -> MeterTest::transfer);
    }

    @SubscribeEvent
    public static void tests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(Identifier.fromNamespaceAndPath(MachinometryNeoForge.MOD_ID, "workshop"));
        var empty = Identifier.fromNamespaceAndPath(MachinometryNeoForge.MOD_ID, "empty");
        event.registerTest(FLOW, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, FLOW),
                new TestData<>(environment, empty, 100, 0, true)));
    }

    public static void transfer(GameTestHelper test) {
        var meter = new BlockPos(2, 2, 2);
        var barrel = meter.east();
        test.setBlock(barrel, Blocks.BARREL);
        test.setBlock(meter, MachinometryNeoForge.ITEM_FLOW_METER.get().defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));
        var inventory = test.getBlockEntity(barrel, BarrelBlockEntity.class);
        var entity = test.getBlockEntity(meter, FlowMeterBlockEntity.class);
        var input = test.getLevel().getCapability(Capabilities.Item.BLOCK, test.absolutePos(meter), Direction.WEST);
        test.assertTrue(input != null, "No rear item port");
        var iron = ItemResource.of(Items.IRON_INGOT);
        try (var outer = Transaction.openRoot()) {
            try (var inner = Transaction.open(outer)) {
                test.assertTrue(input.insert(iron, 15, inner) == 15, "Nested insert");
                inner.commit();
            }
        }
        test.assertTrue(inventory.isEmpty() && entity.readout().contains("total 0 items"), "Aborted transaction leaked");
        try (var outer = Transaction.openRoot()) {
            test.assertTrue(input.insert(iron, 7, outer) == 7, "Accepted items");
            try (var inner = Transaction.open(outer)) {
                test.assertTrue(input.insert(iron, 5, inner) == 5, "Nested rollback");
            }
            outer.commit();
        }
        test.assertTrue(inventory.getItem(0).getCount() == 7 && entity.readout().contains("total 7 items"), "Double-counted transfer");
        test.setBlock(barrel, Blocks.AIR);
        try (var tx = Transaction.openRoot()) {
            test.assertTrue(input.insert(iron, 5, tx) == 0, "Removed receiver accepted items");
            tx.commit();
        }
        test.assertTrue(entity.readout().contains("total 7 items"), "Rejected transfer counted");
        // Only external transport may move items, even with both ports connected.
        test.setBlock(barrel, Blocks.BARREL);
        test.setBlock(meter.west(), Blocks.BARREL);
        var source = test.getBlockEntity(meter.west(), BarrelBlockEntity.class);
        var sink = test.getBlockEntity(barrel, BarrelBlockEntity.class);
        source.setItem(0, new net.minecraft.world.item.ItemStack(Items.IRON_INGOT, 13));
        test.runAfterDelay(40, () -> {
            test.assertTrue(source.getItem(0).getCount() == 13, "Idle meter pulled from source");
            test.assertTrue(sink.isEmpty(), "Idle meter pushed to receiver");
            test.assertTrue(entity.readout().contains("total 7 items"), "Idle meter counted a transfer");
            test.succeed();
        });
    }
}
