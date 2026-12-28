package rig;

import appeng.api.config.Actionable;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import com.nstut.machinometry.api.ComputerReadings;
import com.nstut.machinometry.api.ProbeBlock;
import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.common.api.RefinedStorageApi;
import com.refinedmods.refinedstorage.common.content.Blocks;
import com.refinedmods.refinedstorage.common.content.DataComponents;
import com.refinedmods.refinedstorage.common.storage.ItemStorageVariant;
import com.refinedmods.refinedstorage.common.storage.StorageTypes;
import com.refinedmods.refinedstorage.common.storage.diskdrive.AbstractDiskDriveBlockEntity;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Test the computer-visible values on physical gauges across changes in network scope. */
@GameTestHolder("inspection_rig")
@PrefixGameTestTemplate(false)
public final class NetworkIsolation {
    static BlockPos mount(GameTestHelper t, BlockPos target, Direction face, String id) {
        var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("machinometry_" + id));
        var pos = target.relative(face);
        t.setBlock(pos, block.defaultBlockState().setValue(ProbeBlock.FACING, face));
        return pos;
    }

    static void value(GameTestHelper t, BlockPos pos, long expected) {
        var data = ComputerReadings.read(t.getBlockEntity(pos));
        t.assertTrue("available".equals(data.get("status")) && Long.toString(expected).equals(data.get("valueExact")),
                "Expected " + expected + " at " + pos + ", got " + data);
    }

    private static IGrid grid(GameTestHelper t, BlockPos pos) {
        var node = GridHelper.getExposedNode(t.getLevel(), t.absolutePos(pos), Direction.UP);
        t.assertTrue(node != null && node.isActive(), "Drive inactive at " + pos);
        return node.getGrid();
    }

    private static void bridge(GameTestHelper t, BlockPos pos, boolean fiber) {
        var level = t.getLevel();
        var absolute = t.absolutePos(pos);
        t.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR);
        t.assertTrue(PartHelper.setPart(level, absolute, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT)) != null,
                "Cable placement failed");
        if (fiber) t.assertTrue(PartHelper.setPart(level, absolute, Direction.EAST, null, AEParts.QUARTZ_FIBER.asItem()) != null,
                "Quartz fiber placement failed");
    }

    private static void insert(GameTestHelper t, BlockPos pos, int count) {
        var grid = grid(t, pos);
        long added = grid.getStorageService().getInventory().insert(AEItemKey.of(Items.IRON_INGOT), count,
                Actionable.MODULATE, IActionSource.ofMachine(grid::getPivot));
        t.assertTrue(added == count, "Drive rejected test input");
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void quartzFiberSubnets(GameTestHelper t) {
        var center = new BlockPos(4, 2, 4);
        var left = center.west();
        var right = center.east();
        t.setBlock(left.west(), AEBlocks.CREATIVE_ENERGY_CELL.block());
        for (var drive : java.util.List.of(left, right)) {
            t.setBlock(drive, AEBlocks.DRIVE.block());
            DriveBlockEntity entity = t.getBlockEntity(drive);
            entity.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
            mount(t, drive, Direction.UP, "ae2:insertion");
            mount(t, drive, Direction.DOWN, "ae2:cell_occupancy");
        }
        bridge(t, center, true);
        t.startSequence().thenExecuteAfter(90, () -> {
            t.assertTrue(grid(t, left) != grid(t, right), "Quartz fiber joined storage grids");
            insert(t, left, 13);
            insert(t, right, 29);
        }).thenExecuteAfter(13, () -> {
            value(t, left.above(), 13);
            value(t, right.above(), 29);
            value(t, left.below(), 1);
            value(t, right.below(), 1);
            bridge(t, center, false);
        }).thenExecuteAfter(90, () -> {
            t.assertTrue(grid(t, left) == grid(t, right), "Glass cable failed to merge grids");
            value(t, left.below(), 2);
            value(t, right.below(), 2);
            insert(t, left, 11);
        }).thenExecuteAfter(13, () -> {
            value(t, left.above(), 11);
            value(t, right.above(), 11);
            bridge(t, center, true);
        }).thenExecuteAfter(90, () -> {
            t.assertTrue(grid(t, left) != grid(t, right), "Reinstalled fiber did not isolate storage");
            insert(t, right, 7);
        }).thenExecuteAfter(13, () -> {
            value(t, left.above(), 0);
            value(t, right.above(), 7);
            value(t, left.below(), 1);
            value(t, right.below(), 1);
        }).thenSucceed();
    }

    private static void store(GameTestHelper t, AbstractDiskDriveBlockEntity drive, int count) {
        var network = drive.getContainerProvider().getContainers().iterator().next().getNode().getNetwork();
        var storage = network.getComponent(StorageNetworkComponent.class);
        long accepted = storage.insert(new ItemResource(Items.OAK_LOG), count, Action.EXECUTE, Actor.EMPTY);
        t.assertTrue(accepted == count, "RS disk rejected test input");
    }

    @GameTest(template = "empty", timeoutTicks = 240)
    public static void protectedStorage(GameTestHelper t) {
        var controller = new BlockPos(4, 2, 4);
        var blocks = Blocks.INSTANCE;
        t.setBlock(controller, blocks.getCreativeController().getDefault());
        t.setBlock(controller.west(), blocks.getDiskDrive());
        AbstractDiskDriveBlockEntity drive = t.getBlockEntity(controller.west());
        var active = mount(t, controller, Direction.UP, "refined_storage:node_activity");
        var flow = mount(t, controller, Direction.SOUTH, "refined_storage:item_insertion");
        t.startSequence().thenExecuteAfter(20, () -> {
            // No player inventory tick runs in GameTest. Register the backing store directly.
            var repository = RefinedStorageApi.INSTANCE.getStorageRepository(t.getLevel());
            var id = java.util.UUID.randomUUID();
            var variant = ItemStorageVariant.ONE_K;
            repository.set(id, StorageTypes.ITEM.create(variant.getCapacity(), repository::markAsChanged));
            var disk = com.refinedmods.refinedstorage.common.content.Items.INSTANCE.getItemStorageDisk(variant).getDefaultInstance();
            disk.set(DataComponents.INSTANCE.getStorageReference(), id);
            drive.getDiskInventory().setItem(0, disk);
        }).thenExecuteAfter(50, () -> {
            value(t, active, 1);
            value(t, flow, 0);
            store(t, drive, 17);
        }).thenExecuteAfter(13, () -> {
            value(t, flow, 17);
            t.setBlock(controller.east(), blocks.getSecurityManager().getDefault());
        }).thenExecuteAfter(10, () -> {
            store(t, drive, 43);
        }).thenExecuteAfter(15, () -> {
            for (var pos : java.util.List.of(active, flow)) {
                var data = ComputerReadings.read(t.getBlockEntity(pos));
                t.assertTrue("unavailable".equals(data.get("status")) && !data.containsKey("value")
                        && !data.containsKey("mean") && !data.containsKey("maximumExact")
                        && Integer.valueOf(0).equals(data.get("samples")),
                        "Protected network exposed measurements " + data);
            }
            t.setBlock(controller.east(), net.minecraft.world.level.block.Blocks.AIR);
        }).thenExecuteAfter(12, () -> {
            var data = ComputerReadings.read(t.getBlockEntity(flow));
            t.assertTrue(!data.containsKey("value"), "Protected traffic included after unlock " + data);
        }).thenExecuteAfter(35, () -> {
            value(t, active, 1);
            value(t, flow, 0);
            store(t, drive, 9);
        }).thenExecuteAfter(13, () -> {
            value(t, flow, 9);
        }).thenSucceed();
    }
}
