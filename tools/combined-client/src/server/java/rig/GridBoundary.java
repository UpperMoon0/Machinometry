package rig;

import appeng.api.config.Actionable;
import appeng.api.networking.GridHelper;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import com.nstut.machinometry.api.ComputerReadings;
import com.nstut.machinometry.api.ProbeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Verify both the network boundary and what a computer sees on a mixed-media drive. */
@GameTestHolder("inspection_rig")
@PrefixGameTestTemplate(false)
public final class GridBoundary {
    private static void mount(GameTestHelper test, BlockPos drive, Direction face, String id) {
        var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("machinometry_ae2:" + id));
        test.setBlock(drive.relative(face), block.defaultBlockState().setValue(ProbeBlock.FACING, face));
    }

    private static void rate(GameTestHelper test, BlockPos pos, long amount, String unit, String direction) {
        var data = ComputerReadings.read(test.getBlockEntity(pos));
        test.assertTrue("available".equals(data.get("status")) && "network".equals(data.get("scope"))
                && direction.equals(data.get("direction")) && unit.equals(data.get("unit"))
                && Integer.valueOf(20).equals(data.get("windowTicks"))
                && Long.toString(amount).equals(data.get("valueExact")), "Wrong grid rate at " + pos + " " + data);
    }

    @GameTest(template = "empty", timeoutTicks = 180)
    public static void mixedMediaRates(GameTestHelper test) {
        var drive = new BlockPos(4, 2, 4);
        test.setBlock(drive.west(), AEBlocks.CREATIVE_ENERGY_CELL.block());
        test.setBlock(drive, AEBlocks.DRIVE.block());
        DriveBlockEntity entity = test.getBlockEntity(drive);
        entity.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
        entity.getInternalInventory().setItemDirect(1, AEItems.FLUID_CELL_1K.stack());
        test.runAfterDelay(70, () -> {
            var node = GridHelper.getExposedNode(test.getLevel(), test.absolutePos(drive), Direction.UP);
            test.assertTrue(node != null && node.isActive(), "ME grid did not start");
            var grid = node.getGrid();
            int channels = node.getUsedChannels(), nodes = grid.size();
            mount(test, drive, Direction.UP, "fluid_insertion");
            mount(test, drive, Direction.EAST, "fluid_insertion");
            // This default drive's north-facing cell bays do not expose a grid node.
            mount(test, drive, Direction.NORTH, "fluid_insertion");
            mount(test, drive, Direction.SOUTH, "fluid_extraction");
            mount(test, drive, Direction.DOWN, "insertion");
            test.runAfterDelay(12, () -> {
                var data = ComputerReadings.read(test.getBlockEntity(drive.above()));
                test.assertTrue("warming_up".equals(data.get("status")) && !data.containsKey("value"),
                        "Incomplete window appeared as a reading " + data);
            });
            test.runAfterDelay(42, () -> {
                test.assertTrue(node.getGrid() == grid && grid.size() == nodes && node.getUsedChannels() == channels,
                        "Meter changed grid membership or channels");
                var store = grid.getStorageService().getInventory();
                var src = IActionSource.ofMachine(grid::getPivot);
                var water = AEFluidKey.of(Fluids.WATER);
                // One type on a 1k fluid cell costs eight bytes, with eight buckets per remaining byte.
                long full = (1024L - 8) * 8 * AEFluidKey.AMOUNT_BUCKET;
                test.assertTrue(store.insert(water, full + 1, Actionable.SIMULATE, src) == full, "Wrong simulated capacity");
                test.assertTrue(store.insert(water, full + 1, Actionable.MODULATE, src) == full, "Wrong partial insertion");
                test.assertTrue(store.insert(water, 1, Actionable.MODULATE, src) == 0, "Full cell accepted water");
                test.assertTrue(store.extract(water, full, Actionable.SIMULATE, src) == full, "Wrong simulated extraction");
                test.assertTrue(store.extract(water, full + 1, Actionable.MODULATE, src) == full, "Wrong partial extraction");
                test.assertTrue(store.insert(water, 17, Actionable.MODULATE, src) == 17, "Sub-bucket refill failed");
                test.assertTrue(store.insert(AEItemKey.of(Items.IRON_INGOT), 7, Actionable.MODULATE, src) == 7,
                        "Concurrent item insertion failed");
                test.runAfterDelay(14, () -> {
                    rate(test, drive.above(), full + 17, "mB/s", "input");
                    rate(test, drive.east(), full + 17, "mB/s", "input");
                    var blocked = ComputerReadings.read(test.getBlockEntity(drive.north()));
                    test.assertTrue("unavailable".equals(blocked.get("status")) && !blocked.containsKey("value"),
                            "Meter read through the inaccessible drive face " + blocked);
                    rate(test, drive.south(), full, "mB/s", "output");
                    rate(test, drive.below(), 7, "items/s", "input");
                });
                test.runAfterDelay(34, () -> {
                    rate(test, drive.above(), 0, "mB/s", "input");
                    rate(test, drive.south(), 0, "mB/s", "output");
                    rate(test, drive.below(), 0, "items/s", "input");
                    test.succeed();
                });
            });
        });
    }
}
