package com.nstut.machinometry.fabric;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import java.util.Iterator;
import java.util.NoSuchElementException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

public final class MeterTest {
    @GameTest(maxTicks = 100)
    public void transfer(GameTestHelper test) {
        var meter = new BlockPos(2, 2, 2);
        var barrel = meter.east();
        test.setBlock(barrel, Blocks.BARREL);
        test.setBlock(meter, FabricContent.ITEM_FLOW_METER.defaultBlockState()
                .setValue(com.nstut.machinometry.api.ProbeBlock.FACING, Direction.EAST));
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
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("computercraft")) {
            ComputerCheck.checkTransfer(test, meter);
        }
        test.setBlock(barrel, Blocks.AIR);
        try (var tx = Transaction.openOuter()) {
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

    @GameTest(maxTicks = 100)
    public void copyGaugeSettings(GameTestHelper test) {
        var src = new BlockPos(2,2,2);
        var dst = src.east();
        var wrong = src.west();
        test.setBlock(src, FabricContent.ITEM_FLOW_METER);
        test.setBlock(dst, FabricContent.ITEM_FLOW_METER.defaultBlockState()
                .setValue(com.nstut.machinometry.api.ProbeBlock.FACING, Direction.UP));
        test.setBlock(wrong, FabricContent.ENERGY_FLOW_METER);
        var a = test.getBlockEntity(src, FlowMeterBlockEntity.class);
        var b = test.getBlockEntity(dst, FlowMeterBlockEntity.class);
        var c = test.getBlockEntity(wrong, FlowMeterBlockEntity.class);
        a.control.configure(">=5 h=1 window=1s up,north pulse=8 missing=hold");
        var tool = net.minecraft.core.registries.BuiltInRegistries.ITEM
                .getOptional(FabricContent.id("gauge_configurator")).orElseThrow();
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var player = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(tool));
        java.util.function.Consumer<BlockPos> click = relative -> {
            var pos = test.absolutePos(relative);
            var hit = new net.minecraft.world.phys.BlockHitResult(
                    net.minecraft.world.phys.Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
            tool.useOn(new net.minecraft.world.item.context.UseOnContext(player, hand, hit));
        };
        String old = b.control.save();
        click.accept(dst);
        test.assertTrue(old.equals(b.control.save()), "Empty tool changed settings");
        player.setShiftKeyDown(true);
        click.accept(src);
        player.setShiftKeyDown(false);
        player.setItemInHand(hand, player.getItemInHand(hand).copy());
        click.accept(wrong);
        test.assertTrue(old.equals(c.control.save()), "Pasted across instrument types");
        player.getAbilities().mayBuild = false;
        click.accept(dst);
        test.assertTrue(old.equals(b.control.save()), "Read-only paste succeeded");
        player.getAbilities().mayBuild = true;
        click.accept(dst);
        // Pitch from north to up. The dial front follows north -> up, its top follows up -> south.
        var expected = com.nstut.machinometry.core.RedstoneControl.flow("ITEM_FLOW", true);
        expected.configure(">=5 h=1 window=1s up,south pulse=8 missing=hold");
        test.assertTrue(expected.save().equals(b.control.save()), "Unexpected relative paste " + b.control.save());
        test.assertTrue(!a.control.save().equals(b.control.save()), "The output mask did not rotate");
        test.assertTrue(b.getBlockState().getValue(com.nstut.machinometry.api.ProbeBlock.FACING) == Direction.UP,
                "Copy changed the destination orientation");
        test.succeed();
    }

    @GameTest(maxTicks = 100)
    public void redstoneOutputs(GameTestHelper test) {
        var relative = new BlockPos(2, 2, 2);
        var pos = test.absolutePos(relative);
        var level = test.getLevel();
        test.setBlock(relative.east(), Blocks.BARREL);
        test.setBlock(relative, FabricContent.ITEM_FLOW_METER.defaultBlockState()
                .setValue(com.nstut.machinometry.api.ProbeBlock.FACING, Direction.EAST));
        var flow = test.getBlockEntity(relative, FlowMeterBlockEntity.class);
        var player = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var paper = new net.minecraft.world.item.ItemStack(Items.PAPER);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, paper);
        var hit = new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
        java.util.function.Consumer<String> configure = command -> {
            paper.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                    net.minecraft.network.chat.Component.literal(command));
            var state = level.getBlockState(pos);
            ((InstrumentBlock) state.getBlock()).useItemOn(paper, state, level, pos, player,
                    net.minecraft.world.InteractionHand.MAIN_HAND, hit);
        };
        String original = flow.control.save();
        player.getAbilities().mayBuild = false;
        configure.accept(">=1 south");
        test.assertTrue(flow.control.save().equals(original), "Read-only player configured an alarm");
        player.getAbilities().mayBuild = true;
        configure.accept(">=7 north scale=14 latch");
        var port = flow.itemStorage(Direction.WEST);
        try (var tx = Transaction.openOuter()) {
            test.assertTrue(port.insert(ItemVariant.of(Items.IRON_INGOT), 7, tx) == 7, "Test shipment refused");
            tx.commit();
        }
        test.runAfterDelay(1, () -> {
            var state = level.getBlockState(pos);
            FlowMeterBlockEntity.serverTick(level, pos, state, flow);
            test.assertTrue(state.getAnalogOutputSignal(level, pos, Direction.SOUTH) == 7, "Flow scale ignored");
            test.assertTrue(state.getSignal(level, pos, Direction.SOUTH) == 15
                    && state.getSignal(level, pos, Direction.NORTH) == 0, "Wrong output side");
            var restored = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pos, state,
                    flow.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
            test.assertTrue(restored instanceof FlowMeterBlockEntity copy
                    && copy.control.save().equals(flow.control.save())
                    && Boolean.TRUE.equals(copy.computerReading().get("latched")), "Flow latch lost after reload");

            test.setBlock(relative, FabricContent.INVENTORY_GAUGE.defaultBlockState()
                    .setValue(com.nstut.machinometry.api.ProbeBlock.FACING, Direction.WEST));
            configure.accept(">=7 north scale=14");
            test.runAfterDelay(7, () -> {
                var gauge = test.getBlockEntity(relative, GaugeBlockEntity.class);
                var current = level.getBlockState(pos);
                test.assertTrue(current.getAnalogOutputSignal(level, pos, Direction.SOUTH) == 7,
                        "Gauge did not see the shipment");
                test.assertTrue(current.getSignal(level, pos, Direction.SOUTH) == 15, "Gauge alarm absent");
                configure.accept("south");
                test.assertTrue(current.getSignal(level, pos, Direction.SOUTH) == 0
                        && current.getSignal(level, pos, Direction.NORTH) == 15, "Old output side left powered");
                var saved = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pos, current,
                        gauge.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
                test.assertTrue(saved instanceof GaugeBlockEntity copy
                        && copy.control.save().equals(gauge.control.save()), "Gauge settings lost after reload");
                test.setBlock(relative.east(), Blocks.AIR);
                test.runAfterDelay(7, () -> {
                    test.assertTrue(current.getAnalogOutputSignal(level, pos, Direction.NORTH) == 0
                            && current.getSignal(level, pos, Direction.NORTH) == 0, "Missing storage left output high");
                    test.succeed();
                });
            });
        });
    }

    // Keep CC references out of the game-test class when running without CC.
    private static final class ComputerCheck {
        static void checkTransfer(GameTestHelper test, BlockPos meter) {
            var lookup = dan200.computercraft.api.peripheral.PeripheralLookup.get();
            var pos = test.absolutePos(meter);
            var peripheral = lookup.find(test.getLevel(), pos, Direction.DOWN);
            test.assertTrue(peripheral instanceof ComputerPeripheral, "No CC peripheral on meter");
            var reader = (ComputerPeripheral) peripheral;
            test.assertTrue(reader.isAvailable() && "7".equals(reader.getReading().get("totalExact")),
                    "CC did not report committed transfers");
            for (var side : Direction.values()) {
                test.assertTrue(reader.equals(lookup.find(test.getLevel(), pos, side)), "CC peripheral changed by face");
            }
            var sample = meter.above();
            for (var block : new InstrumentBlock[] {FabricContent.FLUID_FLOW_METER, FabricContent.ENERGY_FLOW_METER,
                    FabricContent.INVENTORY_GAUGE, FabricContent.ENERGY_GAUGE, FabricContent.TANK_GAUGE}) {
                test.setBlock(sample, block);
                var attached = lookup.find(test.getLevel(), test.absolutePos(sample), Direction.NORTH);
                test.assertTrue(attached instanceof ComputerPeripheral, "Missing CC support for " + block);
                test.setBlock(sample, Blocks.AIR);
                test.assertTrue(!((ComputerPeripheral) attached).isAvailable(), "Removed meter still available");
            }
        }
    }

    @GameTest(maxTicks = 100)
    public void retainedViews(GameTestHelper test) {
        var meter = new BlockPos(2, 2, 2);
        var barrel = meter.west();
        test.setBlock(barrel, Blocks.BARREL);
        test.setBlock(meter, FabricContent.ITEM_FLOW_METER.defaultBlockState()
                .setValue(com.nstut.machinometry.api.ProbeBlock.FACING, Direction.EAST));
        var inventory = test.getBlockEntity(barrel, BarrelBlockEntity.class);
        inventory.setItem(0, new net.minecraft.world.item.ItemStack(Items.IRON_INGOT, 7));
        var entity = test.getBlockEntity(meter, FlowMeterBlockEntity.class);
        var port = entity.itemStorage(Direction.EAST);
        var iron = ItemVariant.of(Items.IRON_INGOT);
        var view = port.iterator().next();
        try (var tx = Transaction.openOuter()) {
            test.assertTrue(view.extract(iron, 2, tx) == 2, "Live view rejected extraction");
        }
        test.assertTrue(view.getAmount() == 7 && entity.readout().contains("total 0 items"), "Rollback leaked");
        try (var tx = Transaction.openOuter()) {
            test.assertTrue(view.extract(iron, 2, tx) == 2, "Live view failed after rollback");
            tx.commit();
        }
        var cursor = port.iterator();
        var retained = cursor.next();
        test.assertTrue(retained.getAmount() == 5, "Wrong view contents");
        test.setBlock(barrel, Blocks.AIR);
        test.assertTrue(!cursor.hasNext() && retained.isResourceBlank() && retained.getResource().isBlank()
                && retained.getAmount() == 0 && retained.getCapacity() == 0, "Removed source still visible");
        try {
            cursor.next();
            throw new AssertionError("Stale iterator advanced");
        } catch (NoSuchElementException expected) {
            // An invalidated iterator behaves like an exhausted iterator.
        }
        test.setBlock(barrel, Blocks.BARREL);
        var replacement = test.getBlockEntity(barrel, BarrelBlockEntity.class);
        replacement.setItem(0, new net.minecraft.world.item.ItemStack(Items.IRON_INGOT, 9));
        try (var tx = Transaction.openOuter()) {
            test.assertTrue(retained.extract(iron, 5, tx) == 0, "Extracted from detached storage");
            tx.commit();
        }
        var fresh = port.iterator().next();
        test.assertTrue(fresh.getAmount() == 9 && entity.readout().contains("total 2 items"),
                "Stale transfer counted or new target inaccessible");
        test.setBlock(meter, Blocks.AIR);
        try (var tx = Transaction.openOuter()) {
            test.assertTrue(fresh.extract(iron, 1, tx) == 0, "Removed meter forwarded extraction");
            tx.commit();
        }
        test.assertTrue(replacement.getItem(0).getCount() == 9, "Removed meter changed inventory");
        test.succeed();
    }

    // Re-enter the port from every deferred callback, as a looping pipe can do.
    private static final class Loop implements Storage<ItemVariant>, StorageView<ItemVariant> {
        private final Storage<ItemVariant> port;
        private Loop(Storage<ItemVariant> port) { this.port = port; }
        static void install() {} // Trigger registration once, including when a test reruns.
        static {
            ItemStorage.SIDED.registerForBlocks((world, pos, state, block, side) -> {
                var adjacent = pos.east();
                if (!world.hasChunkAt(adjacent)
                        || !(world.getBlockEntity(adjacent) instanceof FlowMeterBlockEntity entity)) return null;
                var port = entity.itemStorage(Direction.EAST);
                return port == null ? null : new Loop(port);
            }, Blocks.SMOOTH_BASALT);
        }
        private void check() {
            if (port.iterator().hasNext()) throw new AssertionError("Recursive forwarding");
        }
        @Override public Iterator<StorageView<ItemVariant>> iterator() {
            return new Iterator<>() {
                boolean ready = true;
                @Override public boolean hasNext() { check(); return ready; }
                @Override public StorageView<ItemVariant> next() {
                    check();
                    if (!ready) throw new NoSuchElementException();
                    ready = false;
                    return Loop.this;
                }
            };
        }
        @Override public boolean isResourceBlank() { check(); return false; }
        @Override public ItemVariant getResource() { check(); return ItemVariant.of(Items.IRON_INGOT); }
        @Override public long getAmount() { check(); return 1; }
        @Override public long getCapacity() { check(); return 2; }
        @Override public long insert(ItemVariant item, long max, TransactionContext tx) { return 0; }
        @Override public long extract(ItemVariant item, long max, TransactionContext tx) { check(); return 0; }
    }

    @GameTest(maxTicks = 100)
    public void recursiveViews(GameTestHelper test) {
        var meter = new BlockPos(2, 2, 2);
        test.setBlock(meter.west(), Blocks.SMOOTH_BASALT);
        test.setBlock(meter, FabricContent.ITEM_FLOW_METER.defaultBlockState()
                .setValue(com.nstut.machinometry.api.ProbeBlock.FACING, Direction.EAST));
        Loop.install();
        var port = test.getBlockEntity(meter, FlowMeterBlockEntity.class).itemStorage(Direction.EAST);
        var cursor = port.iterator();
        test.assertTrue(cursor.hasNext(), "Missing loop fixture");
        var view = cursor.next();
        test.assertTrue(!view.isResourceBlank() && !view.getResource().isBlank()
                && view.getAmount() == 1 && view.getCapacity() == 2, "Guard hid valid data");
        try (var tx = Transaction.openOuter()) {
            test.assertTrue(view.extract(view.getResource(), 1, tx) == 0, "Loop extracted items");
        }
        test.succeed();
    }
}
