package rig;

import com.nstut.machinometry.api.ComputerReadings;
import com.refinedmods.refinedstorage.api.autocrafting.calculation.CancellationToken;
import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.autocrafting.AutocraftingNetworkComponent;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.common.api.autocrafting.Autocrafter;
import com.refinedmods.refinedstorage.common.autocrafting.CraftingPatternState;
import com.refinedmods.refinedstorage.common.autocrafting.ProcessingPatternState;
import com.refinedmods.refinedstorage.common.autocrafting.autocrafter.AutocrafterBlockEntity;
import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternGridBlockEntity;
import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternType;
import com.refinedmods.refinedstorage.common.content.Blocks;
import com.refinedmods.refinedstorage.common.content.DataComponents;
import com.refinedmods.refinedstorage.common.storage.ItemStorageVariant;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static rig.NetworkIsolation.mount;
import static rig.NetworkIsolation.value;

/** Distinguish running work, missing processing machines, successful output and cancellation. */
@GameTestHolder("inspection_rig")
@PrefixGameTestTemplate(false)
public final class StorageTasks {
    private static Autocrafter crafter(GameTestHelper t, BlockPos pos) {
        t.setBlock(pos, Blocks.INSTANCE.getAutocrafter().getDefault().rotated(Direction.DOWN));
        AutocrafterBlockEntity machine = t.getBlockEntity(pos);
        return (Autocrafter) machine.getContainerProvider().getContainers().iterator().next();
    }

    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void concurrentStorageTasks(GameTestHelper t) {
        var disk = new BlockPos(4, 2, 4);
        t.setBlock(disk.below(), Blocks.INSTANCE.getCreativeController().getDefault());
        t.setBlock(disk, Blocks.INSTANCE.getItemStorageBlock(ItemStorageVariant.ONE_K));
        var crafting = crafter(t, disk.west());
        var processing = crafter(t, disk.east());
        var logs = new ItemResource(Items.OAK_LOG);
        var planks = new ItemResource(Items.OAK_PLANKS);
        var ore = new ItemResource(Items.IRON_ORE);
        var iron = new ItemResource(Items.IRON_INGOT);

        var pattern = PatternGridBlockEntity.createPatternStack(PatternType.CRAFTING);
        var matrix = CraftingInput.ofPositioned(1, 1, List.of(Items.OAK_LOG.getDefaultInstance()));
        pattern.set(DataComponents.INSTANCE.getCraftingPatternState(), new CraftingPatternState(false, matrix));
        crafting.getPatternContainer().setItem(0, pattern);
        // Leave air below the processing face. RS must report a missing sink until cancellation.
        var external = PatternGridBlockEntity.createPatternStack(PatternType.PROCESSING);
        var input = new ProcessingPatternState.ProcessingIngredient(new ResourceAmount(ore, 1), List.of());
        external.set(DataComponents.INSTANCE.getProcessingPatternState(), new ProcessingPatternState(
                List.of(Optional.of(input)), List.of(Optional.of(new ResourceAmount(iron, 1)))));
        processing.getPatternContainer().setItem(0, external);
        var tasks = mount(t, disk, Direction.UP, "refined_storage:crafting_monitor");
        var backlog = mount(t, disk, Direction.SOUTH, "refined_storage:crafting_backlog");
        var errors = mount(t, disk.east(), Direction.SOUTH, "refined_storage:crafting_errors");
        var progress = mount(t, disk.west(), Direction.SOUTH, "refined_storage:crafting_progress");
        var patterns = mount(t, disk.west(), Direction.UP, "refined_storage:pattern_index");
        t.runAfterDelay(65, () -> {
            var machine = (AutocrafterBlockEntity) t.getBlockEntity(disk.west());
            var network = machine.getContainerProvider().getContainers().iterator().next().getNode().getNetwork();
            var storage = network.getComponent(StorageNetworkComponent.class);
            var jobs = network.getComponent(AutocraftingNetworkComponent.class);
            value(t, patterns, 2);
            value(t, tasks, 0);
            t.assertTrue(storage.insert(logs, 32, Action.EXECUTE, Actor.EMPTY) == 32
                    && storage.insert(ore, 1, Action.EXECUTE, Actor.EMPTY) == 1, "Rejected crafting inputs");
            var pending = jobs.startTask(iron, 1, Actor.EMPTY, false, CancellationToken.NONE).orElseThrow();
            t.startSequence().thenWaitUntil(() -> {
                value(t, tasks, 1);
                value(t, errors, 1);
                value(t, backlog, 1);
            }).thenExecute(() -> {
                t.assertTrue(jobs.startTask(planks, 128, Actor.EMPTY, false, CancellationToken.NONE).isPresent(),
                        "RS rejected oak plank task");
            }).thenWaitUntil(() -> {
                value(t, tasks, 2);
                value(t, errors, 1);
                value(t, backlog, 129);
                var data = ComputerReadings.read(t.getBlockEntity(progress));
                t.assertTrue(data.get("value") instanceof Number n && n.doubleValue() > 0 && n.doubleValue() < 100,
                        "Missing intermediate task progress " + data);
            }).thenWaitUntil(() -> {
                t.assertTrue(storage.get(planks) == 128 && storage.get(logs) == 0, "Wrong crafting output");
                value(t, tasks, 1);
                value(t, errors, 1);
                value(t, backlog, 1);
            }).thenExecute(() -> jobs.cancel(pending)).thenWaitUntil(() -> {
                t.assertTrue(jobs.getStatuses().isEmpty() && storage.get(iron) == 0 && storage.get(ore) == 1,
                        "Pending task did not cancel cleanly");
                value(t, tasks, 0);
                value(t, errors, 0);
                value(t, backlog, 0);
                var data = ComputerReadings.read(t.getBlockEntity(progress));
                t.assertTrue("unavailable".equals(data.get("status")), "Progress survived cancellation " + data);
            }).thenSucceed();
        });
    }
}
