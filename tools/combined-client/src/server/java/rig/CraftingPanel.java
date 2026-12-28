package rig;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import com.nstut.machinometry.api.ComputerReadings;
import java.util.Arrays;
import java.util.concurrent.Future;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static rig.NetworkIsolation.mount;
import static rig.NetworkIsolation.value;

/** Exercise all six job instruments together on one live ME crafting CPU. */
@GameTestHolder("inspection_rig")
@PrefixGameTestTemplate(false)
public final class CraftingPanel {
    private static final BlockPos DRIVE = new BlockPos(4, 2, 4);
    private static final BlockPos CPU = DRIVE.east();

    @GameTest(template = "empty", timeoutTicks = 1000)
    public static void jobLifecycle(GameTestHelper t) {
        t.setBlock(DRIVE, AEBlocks.DRIVE.block());
        t.setBlock(CPU, AEBlocks.CRAFTING_STORAGE_1K.block());
        var power = DRIVE.west();
        t.setBlock(power, AEBlocks.CREATIVE_ENERGY_CELL.block());
        t.setBlock(power.south(), AEBlocks.PATTERN_PROVIDER.block());
        t.setBlock(power.south(2), AEBlocks.MOLECULAR_ASSEMBLER.block());
        DriveBlockEntity drive = t.getBlockEntity(DRIVE);
        drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
        PatternProviderBlockEntity provider = t.getBlockEntity(power.south());
        var recipe = t.getLevel().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream()
                .filter(r -> r.id().equals(ResourceLocation.withDefaultNamespace("oak_planks")))
                .findFirst().orElseThrow();
        ItemStack[] pattern = new ItemStack[9];
        Arrays.fill(pattern, ItemStack.EMPTY);
        pattern[0] = new ItemStack(Items.OAK_LOG);
        provider.getLogic().getPatternInv().setItemDirect(0, PatternDetailsHelper.encodeCraftingPattern(
                recipe, pattern, new ItemStack(Items.OAK_PLANKS, 4), false, false));
        mount(t, DRIVE, Direction.UP, "ae2:active_jobs");
        mount(t, DRIVE, Direction.DOWN, "ae2:completion");
        mount(t, DRIVE, Direction.SOUTH, "ae2:cpu_alarm");
        mount(t, CPU, Direction.UP, "ae2:crafting_progress");
        mount(t, CPU, Direction.DOWN, "ae2:backlog");
        mount(t, CPU, Direction.SOUTH, "ae2:cpu_usage");

        t.runAfterDelay(100, () -> {
            var node = GridHelper.getExposedNode(t.getLevel(), t.absolutePos(DRIVE), Direction.UP);
            t.assertTrue(node != null && node.isActive(), "Drive not connected");
            var grid = node.getGrid();
            value(t, DRIVE.above(), 0);
            value(t, DRIVE.below(), 0);
            value(t, CPU.south(), 0);
            long added = grid.getStorageService().getInventory().insert(AEItemKey.of(Items.OAK_LOG), 16,
                    Actionable.MODULATE, IActionSource.empty());
            t.assertTrue(added == 16, "Could not stock crafting inputs");
            // Plan on a later tick so the newly added stock is visible in the grid cache.
            t.runAfterDelay(5, () -> submit(t, grid, grid.getCraftingService().beginCraftingCalculation(
                    t.getLevel(), () -> IActionSource.ofMachine(grid::getPivot), AEItemKey.of(Items.OAK_PLANKS),
                    64, CalculationStrategy.REPORT_MISSING_ITEMS)));
        });
    }

    private static void submit(GameTestHelper t, IGrid grid, Future<ICraftingPlan> pending) {
        if (!pending.isDone()) {
            t.runAfterDelay(1, () -> submit(t, grid, pending));
            return;
        }
        ICraftingPlan plan;
        try {
            plan = pending.get();
        } catch (Exception error) {
            t.fail("Planning failed " + error);
            return;
        }
        t.assertTrue(!plan.simulation(), "Plan required missing items");
        var service = grid.getCraftingService();
        var result = service.submitJob(plan, null, null, true, IActionSource.ofMachine(grid::getPivot));
        t.assertTrue(result.successful(), "CPU rejected the plan " + result.errorCode());
        var cpu = (CraftingCPUCluster) service.getCpus().iterator().next();
        cpu.craftingLogic.setJobSuspended(true);
        t.startSequence().thenExecuteAfter(30, () -> {
            value(t, DRIVE.above(), 1);
            value(t, DRIVE.below(), 0);
            value(t, DRIVE.south(), 1);
            value(t, CPU.south(), 1);
            var status = cpu.getJobStatus();
            t.assertTrue(status != null && status.totalItems() > status.progress(), "Missing pending work");
            value(t, CPU.above(), status.progress());
            value(t, CPU.below(), status.totalItems() - status.progress());
            var progress = ComputerReadings.read(t.getBlockEntity(CPU.above()));
            t.assertTrue(Long.toString(status.totalItems()).equals(progress.get("capacityExact")),
                    "Wrong job length " + progress);
            cpu.craftingLogic.setJobSuspended(false);
        }).thenWaitUntil(() -> {
            value(t, DRIVE.below(), 1);
            var inventory = grid.getStorageService().getCachedInventory();
            t.assertTrue(inventory.get(AEItemKey.of(Items.OAK_PLANKS)) == 64
                    && inventory.get(AEItemKey.of(Items.OAK_LOG)) == 0, "Completion without crafted stock");
        }).thenExecuteAfter(35, () -> {
            value(t, DRIVE.above(), 0);
            value(t, DRIVE.below(), 0);
            value(t, DRIVE.south(), 0);
            value(t, CPU.below(), 0);
            value(t, CPU.south(), 0);
            var progress = ComputerReadings.read(t.getBlockEntity(CPU.above()));
            t.assertTrue("unavailable".equals(progress.get("status")), "Phantom idle job progress " + progress);
        }).thenSucceed();
    }
}
