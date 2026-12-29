package rig;

import appeng.api.config.Actionable;
import appeng.api.networking.GridHelper;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEItems;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity;
import com.simibubi.create.content.trains.display.FlapDisplayBlockEntity;
import com.nstut.machinometry.api.ProbeBlock;
import com.nstut.machinometry.api.ProbeBlockEntity;
import com.nstut.machinometry.api.ComputerReadings;
import com.nstut.machinometry.api.MeasurementProfile;
import com.nstut.machinometry.api.OffsetPanel;
import com.nstut.machinometry.core.RedstoneControl;
import com.nstut.machinometry.core.RedstoneMenu;
import com.nstut.machinometry.neoforge.MachinometryNeoForge.FlowMeterBlockEntity;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.tile.TileEntityEnergyCube;
import mekanism.common.tile.TileEntityFluidTank;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.common.registries.MekanismChemicals;
import mekanism.common.tile.TileEntityChemicalTank;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@Mod("inspection_rig")
@GameTestHolder("inspection_rig")
@PrefixGameTestTemplate(false)
public final class ServerPanel {
    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    }

    // FakePlayer normally refuses to open menus. Capture the real provider's
    // server menu without needing a network transport or a connected client.
    private static FakePlayer operator(GameTestHelper test) {
        return operator(test, message -> {});
    }

    private static FakePlayer operator(GameTestHelper test, java.util.function.Consumer<Component> messages) {
        return new FakePlayer(test.getLevel(), new com.mojang.authlib.GameProfile(
                java.util.UUID.randomUUID(), "PanelTester")) {
            @Override public void displayClientMessage(Component message, boolean overlay) {
                messages.accept(message);
            }
            @Override public void sendSystemMessage(Component message, boolean overlay) {
                messages.accept(message);
            }
            @Override public java.util.OptionalInt openMenu(net.minecraft.world.MenuProvider provider) {
                containerMenu = provider.createMenu(1, getInventory(), this);
                return java.util.OptionalInt.of(1);
            }
        };
    }

    @GameTest(template = "empty")
    public static void configuratorSelection(GameTestHelper test) {
        var actor = operator(test);
        var hand = InteractionHand.OFF_HAND;
        var stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("machinometry:gauge_configurator")));
        actor.setItemInHand(hand, stack);
        // The GameTest barrier roof would turn an air click into a block hit.
        var sky = test.absolutePos(new BlockPos(3, 20, 3));
        actor.setPos(sky.getX() + .5, sky.getY(), sky.getZ() + .5);
        actor.setXRot(-90);
        actor.gameMode.useItem(actor, test.getLevel(), stack, hand);
        var menu = actor.containerMenu;
        test.assertTrue(menu instanceof com.nstut.machinometry.core.ConfiguratorMenu, "Missing selector");
        var original = stack.copy();
        test.assertTrue(!menu.clickMenuButton(actor, 14) && !menu.clickMenuButton(operator(test), 15),
                "Accepted an invalid choice or different player");
        test.assertTrue(ItemStack.isSameItemSameComponents(stack, original), "Invalid choice changed the tool");
        menu.clicked(15, 0, net.minecraft.world.inventory.ClickType.PICKUP, actor);
        test.assertTrue(!ItemStack.isSameItemSameComponents(stack, original) && menu.getCarried().isEmpty(),
                "Vanilla selector did not change mode cleanly");
        var replacement = stack.copy();
        actor.setItemInHand(hand, replacement);
        test.assertTrue(!menu.stillValid(actor) && !menu.clickMenuButton(actor, 11), "Accepted a stale menu");
        menu.clicked(11, 0, net.minecraft.world.inventory.ClickType.PICKUP, actor);
        test.assertTrue(ItemStack.isSameItemSameComponents(stack, replacement), "Changed a replacement tool");
        test.succeed();
    }

    private static void chooseTool(GameTestHelper test, FakePlayer actor, ItemStack tool, int mode) {
        var sky = test.absolutePos(new BlockPos(3, 20, 3));
        actor.setPos(sky.getX() + .5, sky.getY(), sky.getZ() + .5);
        actor.setXRot(-90);
        actor.setItemInHand(InteractionHand.MAIN_HAND, tool);
        actor.gameMode.useItem(actor, test.getLevel(), tool, InteractionHand.MAIN_HAND);
        var menu = actor.containerMenu;
        test.assertTrue(menu instanceof com.nstut.machinometry.core.ConfiguratorMenu
                && menu.clickMenuButton(actor, mode), "Cannot select Configurator mode " + mode);
        actor.containerMenu = actor.inventoryMenu;
    }

    private static void clickTool(FakePlayer actor, ItemStack tool, BlockPos pos, boolean sneak) {
        actor.setPos(pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5);
        actor.setItemInHand(InteractionHand.MAIN_HAND, tool);
        actor.setShiftKeyDown(sneak);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        actor.gameMode.useItemOn(actor, actor.level(), tool, InteractionHand.MAIN_HAND, hit);
        actor.setShiftKeyDown(false);
    }

    @GameTest(template = "empty", timeoutTicks = 650)
    public static void expiredSelectionCannotPaste(GameTestHelper test) {
        var level = test.getLevel();
        var actor = operator(test);
        var machine = test.absolutePos(new BlockPos(2, 2, 2));
        var source = machine.south(2);
        var destination = machine.east(2);
        var state = block("machinometry:inventory_gauge").defaultBlockState();
        level.setBlockAndUpdate(machine, Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(source, state);
        level.setBlockAndUpdate(destination, state);
        var from = ((RedstoneControl.Target) level.getBlockEntity(source)).control();
        var to = ((RedstoneControl.Target) level.getBlockEntity(destination)).control();
        var panel = (OffsetPanel) level.getBlockEntity(destination);
        from.configure(">=50% south");
        var original = to.save();
        test.assertTrue(!original.equals(from.save()), "Wrong fixture for clipboard test");
        var tool = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("machinometry:gauge_configurator")));
        clickTool(actor, tool, source, true);
        chooseTool(test, actor, tool, 4);
        clickTool(actor, tool, machine, true);
        test.runAfterDelay(601, () -> {
            clickTool(actor, tool, destination, false);
            test.assertTrue(!panel.isOffset() && original.equals(to.save()), "Expired link pasted alarm or bound machine");
            chooseTool(test, actor, tool, 2);
            clickTool(actor, tool, destination, false);
            test.assertTrue(from.save().equals(to.save()), "Changing mode destroyed the copied rule");
            test.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void separateConfiguratorTools(GameTestHelper test) {
        var level = test.getLevel();
        var actor = operator(test);
        var barrel = test.absolutePos(new BlockPos(2, 2, 2));
        var source = barrel.south(2);
        var dest = barrel.east(2);
        level.setBlockAndUpdate(barrel, Blocks.BARREL.defaultBlockState());
        ((BarrelBlockEntity) level.getBlockEntity(barrel)).setItem(0, new ItemStack(Items.COAL, 23));
        var state = block("machinometry:inventory_gauge").defaultBlockState();
        level.setBlockAndUpdate(source, state);
        level.setBlockAndUpdate(dest, state);
        var from = ((RedstoneControl.Target) level.getBlockEntity(source)).control();
        var to = ((RedstoneControl.Target) level.getBlockEntity(dest)).control();
        var panel = (OffsetPanel) level.getBlockEntity(dest);
        from.configure(">=5 east");
        var tool = BuiltInRegistries.ITEM.get(ResourceLocation.parse("machinometry:gauge_configurator"));
        var clipboard = new ItemStack(tool);
        clickTool(actor, clipboard, source, true);
        // Both tools carry the same copy. Only the tool in Link mode can bind a machine.
        var selector = clipboard.copy();
        chooseTool(test, actor, selector, 4);
        String initial = to.save();
        clickTool(actor, selector, dest, false);
        test.assertTrue(to.save().equals(initial), "An empty Link selection pasted a rule");
        clickTool(actor, selector, barrel, true);
        clickTool(actor, selector, barrel, true);
        clickTool(actor, selector, dest, false);
        test.assertTrue(!panel.isOffset() && to.save().equals(initial), "Cancelled selection pasted a rule");
        clickTool(actor, selector, barrel, true);
        clickTool(actor, clipboard, dest, false);
        test.assertTrue(!panel.isOffset() && to.save().equals(from.save()),
                "A pending machine on one tool intercepted a rule paste on another");
        // Make a fresh selection, independent of whether swapping tools cancelled the first one.
        var fresh = new ItemStack(tool);
        chooseTool(test, actor, fresh, 4);
        clickTool(actor, fresh, barrel, true);
        clickTool(actor, fresh, dest, false);
        test.assertTrue(panel.isOffset() && to.save().equals(from.save()), "Binding changed the alarm rule");
        String link = panel.mount().save();
        clickTool(actor, clipboard, dest, false);
        test.assertTrue(link.equals(panel.mount().save()), "Pasting a rule changed the target");
        clickTool(actor, new ItemStack(Items.IRON_INGOT), dest, false);
        var menu = actor.containerMenu;
        test.assertTrue(menu instanceof RedstoneMenu && menu.clickMenuButton(actor, 124), "No target menu");
        test.assertTrue(menu.getSlot(1).getItem().getHoverName().getString().contains("-2"),
                "Target editor did not load the Configurator offset");
        level.setBlockAndUpdate(dest.west(), state);
        menu.clickMenuButton(actor, 112);
        test.assertTrue(menu.getSlot(11).getItem().is(Items.BARRIER), "Another gauge shown as a machine");
        test.assertTrue(menu.getSlot(15).getItem().getHoverName().getContents() instanceof
                net.minecraft.network.chat.contents.TranslatableContents message
                && message.getKey().equals("machinometry.mount.ui.instrument"), "Expected gauge-specific error");
        menu.clickMenuButton(actor, 122);
        test.assertTrue(link.equals(panel.mount().save()), "A gauge replaced the linked machine");
        level.removeBlock(dest.west(), false);
        menu.clickMenuButton(actor, 122);
        test.assertTrue(link.equals(panel.mount().save()), "Missing target replaced the link");
        menu.clickMenuButton(actor, 110);
        menu.clickMenuButton(actor, 119);
        menu.clickMenuButton(actor, 122);
        test.assertTrue(panel.mount().face() != Direction.UP.ordinal() && panel.mount().x() == barrel.getX(),
                "Editor failed to change selected machine face");
        menu.clickMenuButton(actor, 113);
        menu.clickMenuButton(actor, 124);
        menu.clickMenuButton(actor, 124);
        menu.clickMenuButton(actor, 123);
        menu.clickMenuButton(actor, 122);
        test.assertTrue(!panel.isOffset(), "Direct mode did not remove link");
        menu.clickMenuButton(actor, 124);
        actor.containerMenu = actor.inventoryMenu;
        clickTool(actor, fresh, barrel, true);
        clickTool(actor, fresh, dest, false);
        test.assertTrue(panel.mount().save().equals(link) && to.save().equals(from.save()),
                "Configurator failed after UI edit or changed alarm");
        test.runAfterDelay(12, () -> {
            var reading = ComputerReadings.read(level.getBlockEntity(dest));
            test.assertTrue("23".equals(reading.get("valueExact")), "Failed remote barrel read " + reading);
            level.removeBlock(barrel, false);
            level.setBlockAndUpdate(barrel, Blocks.BARREL.defaultBlockState());
        });
        test.runAfterDelay(24, () -> {
            var reading = ComputerReadings.read(level.getBlockEntity(dest));
            test.assertTrue("unavailable".equals(reading.get("status")) && !reading.containsKey("valueExact"),
                    "Replacement mistaken for an unloaded machine or empty storage " + reading);
            chooseTool(test, actor, fresh, 6);
            clickTool(actor, fresh, dest, false);
            test.assertTrue(!panel.isOffset(), "Failed to restore direct mount");
            test.succeed();
        });
    }

    // Recreate block entities from their real save data without a forced chunk unload in the test area.
    @GameTest(template = "empty", timeoutTicks = 80)
    public static void offsetIdentityAfterReload(GameTestHelper test) {
        var level = test.getLevel();
        var access = level.registryAccess();
        var barrel = test.absolutePos(new BlockPos(2, 2, 2));
        var first = barrel.south(2);
        var second = barrel.east(2);
        var gauge = block("machinometry:inventory_gauge").defaultBlockState();
        level.setBlockAndUpdate(barrel, Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(first, gauge);
        level.setBlockAndUpdate(second, gauge);
        var original = (BarrelBlockEntity) level.getBlockEntity(barrel);
        original.setItem(0, new ItemStack(Items.IRON_INGOT, 13));
        var a = (OffsetPanel) level.getBlockEntity(first);
        var b = (OffsetPanel) level.getBlockEntity(second);
        var inline = barrel.south();
        level.setBlockAndUpdate(inline, block("machinometry:item_flow_meter").defaultBlockState());
        test.assertTrue(!a.canSample(inline) && !a.canBind(inline, Direction.SOUTH),
                "Storage gauge can read a forwarding meter as a storage target");
        level.removeBlock(inline, false);
        test.assertTrue(a.canBind(barrel, Direction.SOUTH)
                && !original.getPersistentData().contains("machinometry:host_id"), "Preview wrote an identity");
        test.assertTrue(a.bind(barrel, Direction.SOUTH), "First observer failed");
        var machine = original.saveWithoutMetadata(access);
        test.assertTrue(b.bind(barrel, Direction.EAST), "Second observer failed");
        var dial = level.getBlockEntity(first).saveWithoutMetadata(access);
        level.removeBlock(first, false);
        b.mount().unloaded();
        level.removeBlock(barrel, false);
        level.setBlockAndUpdate(barrel, Blocks.BARREL.defaultBlockState());
        level.getBlockEntity(barrel).loadWithComponents(machine, access);
        level.setBlockAndUpdate(first, gauge);
        level.getBlockEntity(first).loadWithComponents(dial, access);
        test.runAfterDelay(12, () -> {
            for (var pos : java.util.List.of(first, second)) {
                var reading = ComputerReadings.read(level.getBlockEntity(pos));
                test.assertTrue("13".equals(reading.get("valueExact")), "Lost unchanged host " + reading);
            }
            test.assertTrue(b.bind(barrel, Direction.NORTH), "Face change failed");
            test.assertTrue(!ComputerReadings.read(level.getBlockEntity(second)).containsKey("valueExact"),
                    "New face inherited a cached reading");
            level.removeBlock(first, false);
            b.mount().unloaded();
            level.removeBlock(barrel, false);
            level.setBlockAndUpdate(barrel, Blocks.BARREL.defaultBlockState());
            ((BarrelBlockEntity) level.getBlockEntity(barrel)).setItem(0, new ItemStack(Items.COAL, 19));
            level.setBlockAndUpdate(first, gauge);
            level.getBlockEntity(first).loadWithComponents(dial, access);
        });
        test.runAfterDelay(24, () -> {
            for (var pos : java.util.List.of(first, second)) {
                var reading = ComputerReadings.read(level.getBlockEntity(pos));
                test.assertTrue("unavailable".equals(reading.get("status")) && !reading.containsKey("valueExact"),
                        "Replacement inherited an existing observer " + reading);
            }
            test.assertTrue(b.bind(barrel, Direction.EAST), "Explicit rebind failed");
        });
        test.runAfterDelay(36, () -> {
            test.assertTrue("19".equals(ComputerReadings.read(level.getBlockEntity(second)).get("valueExact")),
                    "Rebound observer did not resume");
            test.assertTrue("unavailable".equals(ComputerReadings.read(level.getBlockEntity(first)).get("status")),
                    "Rebinding one observer revived another");
            test.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void receiverMasks(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(3, 3, 3));
        var faces = new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH,
                Direction.WEST, Direction.UP, Direction.DOWN};
        level.setBlockAndUpdate(pos, block("machinometry:item_flow_meter").defaultBlockState());
        var meter = (com.nstut.machinometry.core.RedstoneControl.Target) level.getBlockEntity(pos);
        for (var face : faces) level.setBlockAndUpdate(pos.relative(face), Blocks.REDSTONE_LAMP.defaultBlockState());
        for (int i = 0; i < 64; i++) {
            int mask = i;
            int start = 10 + 8 * mask;
            test.runAfterDelay(start, () -> meter.control().configure(">=0 "
                    + com.nstut.machinometry.core.RedstoneControl.sideName(mask)));
            // Leave time for the meter tick and the vanilla lamp's four-tick off delay.
            test.runAfterDelay(start + 7, () -> {
                for (int side = 0; side < faces.length; side++) {
                    var lamp = level.getBlockState(pos.relative(faces[side]));
                    test.assertTrue(lamp.getValue(BlockStateProperties.LIT) == ((mask & (1 << side)) != 0),
                            "Lamp mismatch for mask " + mask + " on " + faces[side]);
                }
                test.assertTrue(level.getBlockState(pos).getAnalogOutputSignal(level, pos) == 0,
                        "Output mask affected comparator " + mask);
                if (mask == 63) test.succeed();
            });
        }
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void housingCatalogue(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(3, 2, 3));
        int checked = 0;
        for (var id : BuiltInRegistries.BLOCK.keySet()) {
            if (!id.getNamespace().startsWith("machinometry")) continue;
            var block = BuiltInRegistries.BLOCK.get(id);
            int volume = -1;
            for (Direction face : Direction.values()) {
                var state = block.defaultBlockState().setValue(ProbeBlock.FACING, face);
                var outline = state.getShape(level, pos);
                var collision = state.getCollisionShape(level, pos);
                test.assertTrue(!net.minecraft.world.phys.shapes.Shapes.joinIsNotEmpty(outline, collision,
                        net.minecraft.world.phys.shapes.BooleanOp.NOT_SAME), "Collision mismatch " + id + " " + face);
                var boxes = outline.toAabbs();
                test.assertTrue(boxes.size() > 1, "Missing housing " + id + " " + face);
                double total = 0;
                for (var box : boxes) {
                    test.assertTrue(box.minX >= 0 && box.minY >= 0 && box.minZ >= 0
                            && box.maxX <= 1 && box.maxY <= 1 && box.maxZ <= 1, "Host intrusion " + id);
                    total += box.getXsize() * box.getYsize() * box.getZsize() * 4096;
                }
                if (volume < 0) volume = (int) total;
                test.assertTrue(volume == total, "Rotated volume " + id + " " + face);
                checked++;
            }
        }
        test.assertTrue(checked == 121 * 6, "Unexpected pose count " + checked);
        test.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void configuratorCatalogue(GameTestHelper test) {
        var level = test.getLevel();
        var actor = operator(test);
        var pos = test.absolutePos(new BlockPos(3, 2, 3));
        actor.setPos(pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5);
        var hand = InteractionHand.MAIN_HAND;
        var tool = BuiltInRegistries.ITEM.get(ResourceLocation.parse("machinometry:gauge_configurator"));
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        actor.setItemInHand(hand, new ItemStack(tool));
        int tested = 0;
        for (var id : BuiltInRegistries.BLOCK.keySet()) {
            if (!id.getNamespace().startsWith("machinometry")) continue;
            var state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
            level.setBlockAndUpdate(pos, state);
            var source = ((com.nstut.machinometry.core.RedstoneControl.Target) level.getBlockEntity(pos)).control();
            test.assertTrue(MeasurementProfile.registered(id.toString()), "Undeclared measurement profile " + id);
            var snapshot = ComputerReadings.read(level.getBlockEntity(pos));
            test.assertTrue(id.toString().equals(snapshot.get("id")), "Mismatched instrument " + id);
            for (var key : java.util.List.of("mount", "scope", "direction", "measurement", "estimated", "displayUnit"))
                test.assertTrue(snapshot.containsKey(key), "Missing " + key + " on " + id);
            boolean inline = "flow".equals(snapshot.get("kind"));
            test.assertTrue((inline ? "digital" : "needle").equals(snapshot.get("displayStyle"))
                    && Boolean.valueOf(inline).equals(snapshot.get("selectableWindow")), "Display contract " + id);
            if (!id.getNamespace().equals("machinometry")) {
                test.assertTrue(snapshot.get("historyCapacity") instanceof Integer capacity && capacity > 0
                        && Integer.valueOf(0).equals(snapshot.get("samples")), "Initial history " + id);
            }
            if (inline) {
                var facing = state.getValue(ProbeBlock.FACING);
                test.assertTrue(facing.toString().equals(snapshot.get("outputFace"))
                        && facing.getOpposite().toString().equals(snapshot.get("inputFace")), "Ports " + id);
            }
            source.configure(">=33% h=5 north,up pulse=7 missing=hold");
            String wanted = source.save();
            actor.setShiftKeyDown(true);
            actor.gameMode.useItemOn(actor, level, actor.getItemInHand(hand), hand, hit);
            actor.setShiftKeyDown(false);
            for (int attempt = 0; attempt < 2; attempt++) {
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(pos, state);
                var dest = ((com.nstut.machinometry.core.RedstoneControl.Target) level.getBlockEntity(pos)).control();
                test.assertTrue(!dest.save().equals(wanted), "Invalid fixture " + id);
                actor.gameMode.useItemOn(actor, level, actor.getItemInHand(hand), hand, hit);
                test.assertTrue(dest.save().equals(wanted), "Failed paste " + id + " attempt " + attempt);
            }
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            tested++;
        }
        test.assertTrue(tested == 121, "Expected 121 instruments, found " + tested);
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void emptyHandSettings(GameTestHelper test) {
        var level = test.getLevel();
        var messages = new java.util.ArrayList<Component>();
        var player = operator(test, messages::add);
        var pos = test.absolutePos(new BlockPos(3, 2, 3));
        player.setPos(pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        for (String id : new String[]{"machinometry:item_flow_meter", "machinometry_mekanism:chemical_tank"}) {
            level.setBlockAndUpdate(pos, block(id).defaultBlockState());
            var entity = level.getBlockEntity(pos);
            var before = entity.saveWithoutMetadata(level.registryAccess());
            for (boolean shift : new boolean[]{false, true}) {
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.containerMenu = player.inventoryMenu;
                player.setShiftKeyDown(shift);
                messages.clear();
                var result = player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
                String action = (shift ? "Shift-click " : "Click ") + id;
                test.assertTrue(result.consumesAction() && player.containerMenu instanceof RedstoneMenu
                                && player.containerMenu.stillValid(player), action + " did not open settings");
                test.assertTrue(messages.isEmpty(), action + " sent a message " + messages);
                test.assertTrue(before.equals(entity.saveWithoutMetadata(level.registryAccess())),
                        action + " changed the saved settings");
            }
            var held = new ItemStack(Items.COBBLESTONE);
            held.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal(">=22 west"));
            player.containerMenu = player.inventoryMenu;
            clickTool(player, held, pos, false);
            test.assertTrue(player.containerMenu instanceof RedstoneMenu
                    && before.equals(entity.saveWithoutMetadata(level.registryAccess())),
                    "Named building block was consumed as a preset or did not open " + id);
            test.assertTrue(player.containerMenu.clickMenuButton(player, 124) == (entity instanceof OffsetPanel),
                    "Unexpected target editor availability " + id);
        }
        test.succeed();
    }

    private static void paper(GameTestHelper test, FakePlayer player, BlockPos pos, String edit) {
        var level = test.getLevel();
        var stack = new ItemStack(Items.PAPER);
        if (!edit.isEmpty()) stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                net.minecraft.network.chat.Component.literal(edit));
        player.setPos(pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var state = level.getBlockState(pos);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        var result = state.useItemOn(stack, level, player, InteractionHand.MAIN_HAND, hit);
        if (result == net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION)
            state.useWithoutItem(level, player, hit);
        if (edit.isEmpty()) {
            test.assertTrue(player.containerMenu instanceof RedstoneMenu && player.containerMenu.stillValid(player),
                    "Plain paper did not open a usable redstone menu at " + pos);
        }
    }

    private static void verifyOutput(GameTestHelper test, BlockPos pos, int comparator, Direction output, Direction... additional) {
        var level = test.getLevel();
        var state = level.getBlockState(pos);
        var sample = ComputerReadings.read(level.getBlockEntity(pos));
        test.assertTrue(state.getAnalogOutputSignal(level, pos) == comparator
                        && Integer.valueOf(comparator).equals(sample.get("signal"))
                        && Boolean.valueOf(output != null).equals(sample.get("alarm")),
                "Unexpected comparator or computer reading at " + pos + " " + sample);
        for (var face : Direction.values()) {
            test.assertTrue(state.getSignal(level, pos, face.getOpposite()) == (face == output || java.util.Arrays.asList(additional).contains(face) ? 15 : 0),
                    "Wrong output on " + face + " at " + pos + " " + sample);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 110)
    public static void redstoneControls(GameTestHelper test) {
        var level = test.getLevel();
        var player = operator(test);
        var gauge = test.absolutePos(new BlockPos(1, 2, 3));
        var flow = gauge.east(2);
        var probe = gauge.east(4);
        level.setBlockAndUpdate(gauge.south(), Blocks.BARREL.defaultBlockState());
        var barrel = (BarrelBlockEntity) level.getBlockEntity(gauge.south());
        barrel.setItem(0, new ItemStack(Items.IRON_INGOT, 8));
        level.setBlockAndUpdate(gauge, block("machinometry:inventory_gauge").defaultBlockState());
        level.setBlockAndUpdate(flow.north(), Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(flow, block("machinometry:item_flow_meter").defaultBlockState());
        var tank = new BlockPos(5, 2, 4);
        test.setBlock(tank, block("mekanism:basic_chemical_tank"));
        fill(test, tank);
        level.setBlockAndUpdate(probe, block("machinometry_mekanism:chemical_tank").defaultBlockState()
                .setValue(ProbeBlock.FACING, Direction.NORTH));
        paper(test, player, gauge, ">=8 east scale=16");
        paper(test, player, flow, ">=8 west,down latch scale=16");
        paper(test, player, probe, ">=32000 up,north scale=64000");
        var input = level.getCapability(Capabilities.ItemHandler.BLOCK, flow, Direction.SOUTH);
        test.assertTrue(input != null && input.insertItem(0, new ItemStack(Items.IRON_INGOT, 8), true).isEmpty(),
                "Missing flow fixture");
        test.runAfterDelay(20, () -> {
            verifyOutput(test, gauge, 7, Direction.EAST);
            verifyOutput(test, flow, 0, null);
            verifyOutput(test, probe, 7, Direction.UP, Direction.NORTH);
            paper(test, player, gauge, "");
            player.containerMenu.clicked(3, 0, ClickType.PICKUP, player); // east to south
            test.assertTrue(player.containerMenu.getCarried().isEmpty(), "Panel leaked a button item");
        });
        test.runAfterDelay(35, () -> {
            verifyOutput(test, gauge, 7, Direction.SOUTH);
            player.containerMenu.clicked(11, 0, ClickType.PICKUP, player); // threshold 8 to 9
            test.assertTrue(input.insertItem(0, new ItemStack(Items.IRON_INGOT, 8), false).isEmpty(),
                    "Committed transfer rejected");
            level.removeBlock(probe.south(), false);
        });
        test.runAfterDelay(55, () -> {
            verifyOutput(test, gauge, 7, null);
            verifyOutput(test, probe, 0, null);
            verifyOutput(test, flow, 0, Direction.WEST, Direction.DOWN); // transfer ended, latch remains
            var entity = level.getBlockEntity(flow);
            var saved = entity.saveWithoutMetadata(level.registryAccess());
            // A stray display key must never cause a world save to be treated as a client packet.
            saved.putString("RateLabel", "stale");
            level.removeBlock(flow, false);
            level.setBlockAndUpdate(flow, block("machinometry:item_flow_meter").defaultBlockState());
            level.getBlockEntity(flow).loadWithComponents(saved, level.registryAccess());
            barrel.setItem(0, new ItemStack(Items.IRON_INGOT, 9));
        });
        test.runAfterDelay(70, () -> {
            verifyOutput(test, gauge, 8, Direction.SOUTH);
            verifyOutput(test, flow, 0, Direction.WEST, Direction.DOWN);
            player.containerMenu = player.inventoryMenu;
            paper(test, player, flow, "");
            player.containerMenu.clicked(7, 0, ClickType.PICKUP, player);
        });
        test.runAfterDelay(85, () -> {
            verifyOutput(test, flow, 0, null);
            test.assertTrue("8".equals(ComputerReadings.read(level.getBlockEntity(flow)).get("totalExact")),
                    "Reset or reload corrupted the committed counter");
            test.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void passiveMeters(GameTestHelper test) {
        var level = test.getLevel();
        var item = test.absolutePos(new BlockPos(1, 2, 3));
        var fluid = item.east(2);
        var energy = item.east(4);
        for (var pos : new BlockPos[]{item.north(), item.south()})
            level.setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState());
        for (var pos : new BlockPos[]{fluid.north(), fluid.south()})
            level.setBlockAndUpdate(pos, block("mekanism:basic_fluid_tank").defaultBlockState());
        for (var pos : new BlockPos[]{energy.north(), energy.south()}) {
            level.setBlockAndUpdate(pos, block("mekanism:basic_energy_cube").defaultBlockState());
            var cube = (TileEntityEnergyCube) level.getBlockEntity(pos);
            cube.setFacing(Direction.NORTH);
            var ports = cube.getConfig().getConfig(TransmissionType.ENERGY);
            ports.setDataType(mekanism.common.tile.component.config.DataType.OUTPUT, mekanism.api.RelativeSide.FRONT);
            ports.setDataType(mekanism.common.tile.component.config.DataType.INPUT, mekanism.api.RelativeSide.BACK);
            cube.getConfig().getConfig(TransmissionType.ENERGY).setEjecting(false);
        }
        var source = (BarrelBlockEntity) level.getBlockEntity(item.south());
        var tank = (TileEntityFluidTank) level.getBlockEntity(fluid.south());
        var battery = (TileEntityEnergyCube) level.getBlockEntity(energy.south());
        source.setItem(0, new ItemStack(Items.IRON_INGOT, 13));
        tank.fluidTank.setStack(new FluidStack(Fluids.WATER, 4000));
        battery.getEnergyContainer().setEnergy(10000);
        level.setBlockAndUpdate(item, block("machinometry:item_flow_meter").defaultBlockState());
        level.setBlockAndUpdate(fluid, block("machinometry:fluid_flow_meter").defaultBlockState());
        level.setBlockAndUpdate(energy, block("machinometry:energy_flow_meter").defaultBlockState());

        test.runAfterDelay(40, () -> {
            test.assertTrue(source.getItem(0).getCount() == 13 &&
                    ((BarrelBlockEntity) level.getBlockEntity(item.north())).isEmpty(), "Idle item transfer");
            test.assertTrue(tank.fluidTank.getFluidAmount() == 4000 &&
                    ((TileEntityFluidTank) level.getBlockEntity(fluid.north())).fluidTank.isEmpty(), "Idle fluid transfer");
            test.assertTrue(battery.getEnergyContainer().getEnergy() == 10000 &&
                    ((TileEntityEnergyCube) level.getBlockEntity(energy.north())).getEnergyContainer().isEmpty(), "Idle energy transfer");
            // Prove the endpoints really are usable without committing a transfer.
            test.assertTrue(level.getCapability(Capabilities.ItemHandler.BLOCK, item, Direction.NORTH)
                    .extractItem(0, 1, true).getCount() == 1 && level.getCapability(Capabilities.ItemHandler.BLOCK, item, Direction.SOUTH)
                    .insertItem(0, new ItemStack(Items.IRON_INGOT), true).isEmpty(), "Unusable item ports");
            test.assertTrue(level.getCapability(Capabilities.FluidHandler.BLOCK, fluid, Direction.NORTH)
                    .drain(100, FluidAction.SIMULATE).getAmount() == 100 && level.getCapability(Capabilities.FluidHandler.BLOCK, fluid, Direction.SOUTH)
                    .fill(new FluidStack(Fluids.WATER, 100), FluidAction.SIMULATE) == 100, "Unusable fluid ports");
            test.assertTrue(level.getCapability(Capabilities.EnergyStorage.BLOCK, energy, Direction.NORTH)
                    .extractEnergy(10, true) > 0 && level.getCapability(Capabilities.EnergyStorage.BLOCK, energy, Direction.SOUTH)
                    .receiveEnergy(10, true) > 0, "Unusable energy ports");
            for (var pos : new BlockPos[]{item, fluid, energy})
                test.assertTrue(((FlowMeterBlockEntity) level.getBlockEntity(pos)).readout().contains("total 0 "),
                        "Idle or simulated transfer counted at " + pos);
            int accepted = level.getCapability(Capabilities.EnergyStorage.BLOCK, energy, Direction.SOUTH)
                    .receiveEnergy(10, false);
            test.assertTrue(accepted > 0, "No committed power");
            test.assertTrue(level.getCapability(Capabilities.ItemHandler.BLOCK, item, Direction.SOUTH)
                    .insertItem(0, new ItemStack(Items.IRON_INGOT, 3), false).isEmpty(), "No committed items");
            test.assertTrue(level.getCapability(Capabilities.FluidHandler.BLOCK, fluid, Direction.SOUTH)
                    .fill(new FluidStack(Fluids.WATER, 100), FluidAction.EXECUTE) == 100, "No committed fluid");
            // The transfer belongs to the preceding completed tick for exactly one sample.
            test.runAfterDelay(1, () -> {
                checkRate(test, item, "3 items/t");
                checkRate(test, fluid, "100 mB/t");
                checkRate(test, energy, accepted + " FE/t");
                test.runAfterDelay(1, () -> {
                    checkRate(test, item, "0 items/t");
                    checkRate(test, fluid, "0 mB/t");
                    checkRate(test, energy, "0 FE/t");
                    test.succeed();
                });
            });
        });
    }

    private static void checkRate(GameTestHelper test, BlockPos pos, String expected) {
        var meter = (FlowMeterBlockEntity) test.getLevel().getBlockEntity(pos);
        String label = meter.displayRate();
        test.assertTrue(label.equals(expected), "Expected " + expected + " at " + pos + ", got " + label);
        var tag = meter.getUpdateTag(test.getLevel().registryAccess());
        test.assertTrue(expected.equals(tag.getString("RateLabel")) && !tag.contains("RedstoneControl"),
                "Incorrect client payload " + tag);
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void refitLegacyShaftGauge(GameTestHelper test) {
        var level = test.getLevel();
        var shaft = test.absolutePos(new BlockPos(3, 2, 3));
        var meter = shaft.south();
        var plain = block("machinometry_create:precision_tachometer").defaultBlockState()
                .setValue(ProbeBlock.FACING, Direction.SOUTH);
        var axis = net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS;
        level.setBlockAndUpdate(shaft, block("create:shaft").defaultBlockState().setValue(axis, Direction.Axis.X));
        level.setBlockAndUpdate(meter, plain);
        test.runAfterDelay(15, () -> {
            var fitted = level.getBlockState(meter);
            test.assertTrue(!fitted.equals(plain), "Missing initial bearing");
            // Emulate a saved pre-collar block after the placement tick has already passed.
            level.setBlock(meter, plain, Block.UPDATE_CLIENTS);
            level.removeBlockEntity(meter);
            level.setBlockEntity(new ProbeBlockEntity(meter, plain));
            test.assertTrue(level.getBlockState(meter).equals(plain), "Expected a plain pre-upgrade dial");
            test.runAfterDelay(15, () -> {
                test.assertTrue(level.getBlockState(meter).equals(fitted), "First reading did not refit bearing");
                test.assertTrue(level.getBlockState(shaft).getValue(axis) == Direction.Axis.X, "Replaced shaft");
                test.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 320)
    public static void combined(GameTestHelper test) {
        var world = test.getLevel();
        var origin = new BlockPos(1, 2, 3);
        var machines = new String[]{"create:creative_motor", "ae2:creative_energy_cell", "ae2:drive",
                "ae2:1k_crafting_storage", "mekanism:basic_chemical_tank", "refinedstorage:creative_controller"};
        var instruments = new String[]{"machinometry_create:precision_tachometer", "machinometry_ae2:cell_occupancy",
                "machinometry_ae2:storage_bytes", "machinometry_ae2:cpu_usage",
                "machinometry_mekanism:chemical_tank", "machinometry_refined_storage:node_activity"};
        for (int i = 0; i < machines.length; i++) {
            test.setBlock(origin.east(i), block(machines[i]));
            test.setBlock(origin.east(i).south(), block(instruments[i]).defaultBlockState()
                    .setValue(ProbeBlock.FACING, Direction.SOUTH));
        }
        DriveBlockEntity drive = test.getBlockEntity(origin.east(2));
        drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
        var tank = origin.east(4);
        var dial = tank.south();
        test.runAfterDelay(80, () -> {
            var node = GridHelper.getExposedNode(world, test.absolutePos(origin.east(2)), Direction.SOUTH);
            test.assertTrue(node != null && node.isActive(), "ME grid did not start");
            long accepted = node.getGrid().getStorageService().getInventory().insert(
                    AEItemKey.of(Items.IRON_INGOT), 4000, Actionable.MODULATE, IActionSource.empty());
            test.assertTrue(accepted == 4000, "Unexpected ME insertion");
            fill(test, tank);
        });
        test.runAfterDelay(130, () -> {
            int[] values = {-16, 1, 508, 0, 32000, 1};
            for (int i = 0; i < values.length; i++) {
                ProbeBlockEntity probe = test.getBlockEntity(origin.east(i).south());
                test.assertTrue(probe.reading().available() && probe.reading().value().intValueExact() == values[i],
                        instruments[i] + " returned " + probe.reading());
            }
            outputs(test, dial, 7, false);
            fill(test, tank);
        });
        test.runAfterDelay(160, () -> {
            outputs(test, dial, 15, true);
            test.setBlock(tank, Blocks.AIR);
        });
        test.runAfterDelay(190, () -> {
            ProbeBlockEntity probe = test.getBlockEntity(dial);
            test.assertTrue(!probe.reading().available(), "Removed tank retained a reading");
            outputs(test, dial, 0, false);
            test.setBlock(tank, block(machines[4]));
        });
        test.runAfterDelay(220, () -> {
            ProbeBlockEntity probe = test.getBlockEntity(dial);
            test.assertTrue(probe.reading().available() && probe.reading().value().signum() == 0,
                    "Empty replacement tank should report zero");
            outputs(test, dial, 0, false);
            // No tick intervenes between removal and replacement. The local
            // sample remains valid but now belongs to a different machine.
            test.setBlock(tank, Blocks.AIR);
            test.setBlock(tank, block(machines[4]));
            fill(test, tank);
        });
        test.runAfterDelay(250, () -> {
            ProbeBlockEntity probe = test.getBlockEntity(dial);
            test.assertTrue(probe.reading().available() && probe.reading().value().intValueExact() == 32000,
                    "Gauge did not follow immediate replacement");
            test.assertTrue(probe.sampleCount() > 0 && probe.sampleCount() <= 3, "Mixed histories across tank replacement");
            test.succeed();
        });
    }

    private static DisplaySource instrumentSource(GameTestHelper test) {
        var source = DisplaySource.get(ResourceLocation.parse("machinometry_create:instrument_reading"));
        test.assertTrue(source != null, "Machinometry Display Source missing");
        return source;
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void displaySourceCatalogue(GameTestHelper test) {
        var level = test.getLevel();
        var stand = test.absolutePos(new BlockPos(3, 2, 3));
        var source = instrumentSource(test);
        int count = 0;
        var namespaces = java.util.Set.of("machinometry", "machinometry_create", "machinometry_mekanism",
                "machinometry_ae2", "machinometry_refined_storage");
        for (var id : BuiltInRegistries.BLOCK.keySet()) {
            if (!namespaces.contains(id.getNamespace())) continue;
            level.setBlockAndUpdate(stand, BuiltInRegistries.BLOCK.get(id).defaultBlockState());
            var state = level.getBlockState(stand);
            test.assertTrue(state.isSignalSource() && state.hasAnalogOutputSignal()
                            && ComputerReadings.read(level.getBlockEntity(stand)).containsKey("redstone"),
                    "Missing instrument output controls for " + id);
            test.assertTrue(java.util.Collections.frequency(DisplaySource.getAll(level, stand), source) == 1,
                    "Missing or duplicate instrument source for " + id);
            level.setBlockAndUpdate(stand, Blocks.AIR.defaultBlockState());
            count++;
        }
        test.assertTrue(count == 121, "Expected 121 installed instruments, found " + count);
        test.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void chemicalDisplayBoard(GameTestHelper test) {
        var board = new BlockPos(2, 2, 2);
        var tank = new BlockPos(3, 2, 5);
        var dial = tank.north();
        test.setBlock(tank, block("mekanism:basic_chemical_tank"));
        test.setBlock(dial, block("machinometry_mekanism:chemical_tank").defaultBlockState()
                .setValue(ProbeBlock.FACING, Direction.NORTH));
        installDisplay(test, board, dial);
        // Only the upstream Display Link's passive refresh may update the board.
        test.runAfterDelay(65, () -> {
            boardText(test, board, "0 mB");
            fill(test, tank);
        });
        test.runAfterDelay(110, () -> {
            boardText(test, board, "32000 mB");
            test.setBlock(tank, Blocks.AIR);
        });
        test.runAfterDelay(155, () -> {
            boardText(test, board, "--");
            test.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void rollingFlowBoard(GameTestHelper test) {
        var board = new BlockPos(2, 2, 2);
        var dial = new BlockPos(3, 2, 4);
        var pos = test.absolutePos(dial);
        var level = test.getLevel();
        test.setBlock(dial.south(), block("mekanism:basic_fluid_tank"));
        test.setBlock(dial, block("machinometry:fluid_flow_meter").defaultBlockState()
                .setValue(ProbeBlock.FACING, Direction.SOUTH));
        installDisplay(test, board, dial);
        paper(test, operator(test), pos, "window=10s >=50% scale=0.6 west");
        test.runAfterDelay(100, () -> {
            boardText(test, board, "--");
            checkRate(test, pos, "...");
            verifyOutput(test, pos, 0, null);
            var input = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.NORTH);
            test.assertTrue(input != null && input.fill(new FluidStack(Fluids.WATER, 3), FluidAction.EXECUTE) == 3,
                    "Tank did not accept test burst");
        });
        // The Display Link refreshes asynchronously. Sample in the middle of each plateau.
        test.runAfterDelay(260, () -> {
            var meter = (FlowMeterBlockEntity) level.getBlockEntity(pos);
            var sample = ComputerReadings.read(meter);
            test.assertTrue("0".equals(sample.get("valueExact")) && "0.3".equals(sample.get("displayValueExact"))
                    && "0.6".equals(sample.get("outputScaleExact")) && "mB/s".equals(sample.get("displayUnit"))
                    && Long.valueOf(level.getGameTime() - 1).equals(sample.get("sampleTick"))
                    && Long.valueOf(level.getGameTime() - 200).equals(sample.get("windowStartTick")),
                    "Unexpected rolling snapshot " + sample);
            test.assertTrue(meter.readout().contains("0.30 mB/s (10s)"), "Incorrect inspection " + meter.readout());
            checkRate(test, pos, "0.30 mB/s");
            boardText(test, board, "0.3 mB/s");
            verifyOutput(test, pos, 7, Direction.WEST);
        });
        test.runAfterDelay(370, () -> {
            checkRate(test, pos, "0 mB/s");
            boardText(test, board, "0.0 mB/s");
            verifyOutput(test, pos, 0, null);
            test.succeed();
        });
    }

    private static void installDisplay(GameTestHelper test, BlockPos board, BlockPos dial) {
        var motor = board.west().south();
        var link = dial.above();
        for (int x = 0; x < 4; x++) {
            test.setBlock(board.east(x), block("create:display_board").defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        }
        test.setBlock(board.west(), block("create:cogwheel").defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        test.setBlock(motor, block("create:creative_motor").defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.NORTH));
        test.setBlock(link, block("create:display_link").defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.UP));
        test.runAfterDelay(5, () -> {
            CreativeMotorBlockEntity drive = test.getBlockEntity(motor);
            drive.generatedSpeed.setValue(64);
            DisplayLinkBlockEntity transmitter = test.getBlockEntity(link);
            transmitter.target(test.absolutePos(board));
            transmitter.activeSource = instrumentSource(test);
            test.assertTrue(transmitter.getSourcePosition().equals(test.absolutePos(dial)), "Display Link faces away");
        });
    }

    private static void boardText(GameTestHelper test, BlockPos board, String expected) {
        FlapDisplayBlockEntity panel = test.getBlockEntity(board);
        var controller = panel.getController();
        test.assertTrue(controller != null && controller.xSize == 4 && controller.isSpeedRequirementFulfilled(),
                "Display Board did not form or reach operating speed");
        var text = controller.getLines().get(0).getSections().get(0).getText();
        test.assertTrue(text != null && expected.equals(text.getString()),
                "Expected Display Board to read " + expected + ", got " + text);
    }

    private static void fill(GameTestHelper test, BlockPos tank) {
        TileEntityChemicalTank entity = test.getBlockEntity(tank);
        var remainder = entity.getChemicalTank().insert(MekanismChemicals.HYDROGEN.asStack(32000),
                Action.EXECUTE, AutomationType.EXTERNAL);
        test.assertTrue(remainder.isEmpty(), "Chemical tank declined hydrogen");
    }

    private static void outputs(GameTestHelper test, BlockPos dial, int expected, boolean alarm) {
        var pos = test.absolutePos(dial);
        var state = test.getLevel().getBlockState(pos);
        test.assertTrue(state.getAnalogOutputSignal(test.getLevel(), pos) == expected, "Wrong comparator output");
        test.assertTrue(state.getSignal(test.getLevel(), pos, Direction.DOWN) == (alarm ? 15 : 0),
                "Wrong redstone alarm");
    }
}
