package rig;

import com.nstut.machinometry.api.ComputerReadings;
import com.nstut.machinometry.api.ProbeBlock;
import com.nstut.machinometry.core.ConfiguratorScreen;
import com.nstut.openui.api.ButtonWidget;
import com.nstut.openui.api.UIComponent;
import com.nstut.openui.controls.Select;
import com.nstut.openui.controls.TextField;
import com.nstut.openui.minecraft.UiScreen;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = "inspection_rig")
public final class RedstoneInspection {
    private static int ticks;
    private static boolean rendered;

    @SubscribeEvent
    public static void frame(net.neoforged.neoforge.client.event.RenderFrameEvent.Post event) {
        rendered = true;
    }
    private static BlockPos target;

    private static void collect(UIComponent root, List<UIComponent> all) {
        all.add(root);
        for (var child : root.children()) collect(child, all);
    }

    @SubscribeEvent
    public static void inspect(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var server = mc.getSingleplayerServer();
        if (mc.player == null || mc.level == null || server == null) return;
        if (System.getProperty("rig.reload", "").matches("Inspection-[0-9]+")) {
            checkReload(mc, server);
            return;
        }
        // A slow software renderer may run several client ticks between layout passes.
        if (!rendered) return;
        rendered = false;
        int tick = ++ticks;
        if (tick == 90 || tick == 180) server.execute(() -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var level = player.serverLevel();
            if (tick == 90) {
                target = player.blockPosition().north(3).above();
                level.setBlockAndUpdate(target.south(), BuiltInRegistries.BLOCK.get(
                        ResourceLocation.parse("mekanism:basic_chemical_tank")).defaultBlockState());
                level.setBlockAndUpdate(target, BuiltInRegistries.BLOCK.get(
                        ResourceLocation.parse("machinometry_mekanism:chemical_tank")).defaultBlockState()
                        .setValue(ProbeBlock.FACING, Direction.NORTH));
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(target.getCenter(), Direction.SOUTH, target, false));
        });
        if (tick >= 94 && tick <= 104 && tick % 2 == 0) {
            var ui = (UiScreen) mc.screen;
            var all = new ArrayList<UIComponent>();
            collect(ui.uiRuntime().root(), all);
            var numbers = all.stream().filter(TextField.class::isInstance).map(TextField.class::cast).toList();
            int expected = switch (tick) {
                case 96, 100 -> 4;
                case 104 -> 1;
                default -> 3;
            };
            if (numbers.size() != expected) throw new AssertionError("Fields at " + tick + ": " + numbers.size());
            if (tick == 102 || tick == 104) {
                if (tick == 104) Screenshot.grab(mc.gameDirectory, "disabled.png", mc.getMainRenderTarget(),
                        message -> System.out.println("RIG " + message));
                var toggle = all.stream().filter(com.nstut.openui.controls.SwitchControl.class::isInstance)
                        .findFirst().orElseThrow();
                var alarm = all.stream().filter(ButtonWidget.class::isInstance).map(ButtonWidget.class::cast)
                        .filter(b -> b.getLabel().getString().equals("Alarm")).findFirst().orElseThrow();
                int x = tick == 102 ? alarm.getX() + 6 : toggle.getX() + 4;
                int y = alarm.getY() + alarm.getHeight() / 2;
                if (ui.uiRuntime().root().hitTest(x, y) != alarm || alarm.tooltip() == null)
                    throw new AssertionError("Alarm label and switch must share one button");
                ui.mouseClicked(x, y, 0);
                ui.mouseReleased(x, y, 0);
            } else {
                if (tick == 96) numbers.get(2).setValue("12");
                if (tick == 100 && !numbers.get(2).getValue().equals("12"))
                    throw new AssertionError("Pulse draft was lost");
                var select = all.stream().filter(Select.class::isInstance).map(Select.class::cast)
                        .filter(v -> List.of("level", "pulse", "latch").contains(v.getValue())).findFirst().orElseThrow();
                select.setValue(tick == 100 ? "level" : tick == 96 ? "latch" : "pulse");
            }
        }
        if (tick == 105 || tick == 108 || tick == 110 || tick == 112 || tick == 118 || tick == 120 || tick == 133 || tick == 143 || tick == 149 || tick == 150 || tick == 199 || tick == 205) {
            if (!(mc.screen instanceof UiScreen ui)) throw new AssertionError("Expected OpenUI, got " + mc.screen);
            var all = new ArrayList<UIComponent>();
            collect(ui.uiRuntime().root(), all);
            if (tick == 105) {
                for (var child : all) {
                    if (child instanceof ButtonWidget button && button.getVariant() == ButtonWidget.Variant.GHOST)
                        throw new AssertionError("Button has no resting outline: " + button.getLabel().getString());
                }
            }
            String sideAction = switch (tick) {
                case 105 -> "Select all";
                case 108 -> "Clear all";
                case 110 -> "North";
                case 112 -> "Up";
                default -> null;
            };
            if (sideAction != null) {
                click(ui, all, sideAction);
                return;
            }
            var fields = all.stream().filter(TextField.class::isInstance).map(TextField.class::cast).toList();
            if (fields.size() != 3 || fields.stream().anyMatch(field -> field.getEditBox().getTextShadow()))
                throw new AssertionError("Expected three shadow-free numeric fields");
            if (tick == 118) {
                var scale = fields.get(2);
                double x = scale.getX() + 5, y = scale.getY() + 6;
                ui.mouseClicked(x, y, 0);
                ui.mouseReleased(x, y, 0);
                ui.keyPressed(69, 0, 0);
                if (mc.screen != ui) throw new AssertionError("Inventory key interrupted editing");
                if (!scale.isFocused() || !scale.getValue().isEmpty())
                    throw new AssertionError("Full scale must accept focus with no value");
                return;
            }
            if (tick == 143 || tick == 149) {
                var modes = all.stream().filter(Select.class::isInstance).map(Select.class::cast)
                        .filter(select -> "level".equals(select.getValue())).findFirst().orElseThrow();
                if (tick == 143) modes.openDropdown();
                else modes.closeDropdown();
                return;
            }
            if (tick == 120) {
                fields.get(0).setValue("80");
                fields.get(1).setValue("5");
                for (var field : fields)
                    if (field.tooltip() == null) throw new AssertionError("Missing numeric help");
                return;
            }
            if (tick == 150 || tick == 199) {
                if (!ui.uiRuntime().theme().equals(com.nstut.openui.theme.Theme.light()))
                    throw new AssertionError("Light theme was not retained");
                if (!fields.get(0).getValue().equals("80")) throw new AssertionError("Theme lost threshold");
            }
            if (tick == 205) {
                if (!ui.uiRuntime().theme().equals(com.nstut.openui.theme.Theme.dark()))
                    throw new AssertionError("Dark theme was not restored");
                if (!fields.get(0).getValue().equals("80")) throw new AssertionError("Did not restore threshold");
                fields.get(0).setValue("10");
            }
            if (tick == 205) {
                ui.keyPressed(69, 0, 0);
                return;
            }
            String label = tick == 150 ? "Apply" : "Switch theme";
            click(ui, all, label);
        }
        if (tick == 119) Screenshot.grab(mc.gameDirectory, "focus.png", mc.getMainRenderTarget(),
                message -> System.out.println("RIG " + message));
        if (tick == 116) Screenshot.grab(mc.gameDirectory, "sides.png", mc.getMainRenderTarget(),
                message -> System.out.println("RIG " + message));
        if (tick == 147) Screenshot.grab(mc.gameDirectory, "modes.png", mc.getMainRenderTarget(),
                message -> System.out.println("RIG " + message));
        if (tick == 127 || tick == 141) Screenshot.grab(mc.gameDirectory, tick == 141 ? "controls-light.png" : "controls.png", mc.getMainRenderTarget(),
                message -> System.out.println("RIG " + message));
        if (tick == 170 || tick == 225) {
            if (mc.screen != null || mc.player.containerMenu != mc.player.inventoryMenu)
                throw new AssertionError("Menu did not close");
            String rule = server.submit(() -> ComputerReadings.read(server.overworld().getBlockEntity(target))
                    .get("redstone").toString()).join();
            if (!rule.startsWith(">=80% h=5 north,up ")) throw new AssertionError("Unexpected rule " + rule);
            System.out.println("RIG redstone " + tick + " " + rule);
        }
        if (tick == 225) server.submit(() -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var level = player.serverLevel();
            var data = ComputerReadings.read(level.getBlockEntity(target));
            if (!"machine".equals(data.get("scope")) || !"level".equals(data.get("measurement"))
                    || !(data.get("sampleTick") instanceof Number))
                throw new AssertionError("Chemical tank measurement metadata " + data);
            System.out.println("RIG measurement " + data);
            level.setBlockAndUpdate(target.east(), level.getBlockState(target).setValue(ProbeBlock.FACING, Direction.EAST));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.get(
                    ResourceLocation.parse("machinometry:gauge_configurator"))));
            player.setShiftKeyDown(true);
            try {
                player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                        new BlockHitResult(target.getCenter(), Direction.NORTH, target, false));
            } finally {
                player.setShiftKeyDown(false);
            }
            player.setXRot(-90);
            player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
        }).join();
        if (tick == 240 || tick == 243 || tick == 270 || tick == 275 || tick == 278) {
            if (!(mc.screen instanceof ConfiguratorScreen ui))
                throw new AssertionError("Expected configurator at " + tick + ", got " + mc.screen);
            var all = new ArrayList<UIComponent>();
            collect(ui.uiRuntime().root(), all);
            if (tick == 240 || tick == 275) Screenshot.grab(mc.gameDirectory,
                    tick == 240 ? "relative.png" : "absolute.png", mc.getMainRenderTarget(),
                    message -> System.out.println("RIG " + message));
            if (tick == 270) click(ui, all, "Absolute");
            if (tick == 243 || tick == 278) click(ui, all, "Apply");
        }
        if (tick == 255 || tick == 290) {
            if (mc.screen != null || mc.player.containerMenu != mc.player.inventoryMenu)
                throw new AssertionError("Configurator did not close");
            server.submit(() -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                var level = player.serverLevel();
                var dst = target.east();
                player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                        new BlockHitResult(dst.getCenter(), Direction.EAST, dst, false));
                String rule = ComputerReadings.read(level.getBlockEntity(dst)).get("redstone").toString();
                String expected = tick == 255 ? "east,up" : "north,up";
                if (!rule.startsWith(">=80% h=5 " + expected + " "))
                    throw new AssertionError("Expected " + expected + ", got " + rule);
                System.out.println("RIG configurator " + tick + " " + rule);
                player.setXRot(-90);
                if (tick == 255) player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
            }).join();
        }
        if (tick == 295) server.submit(() -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var level = player.serverLevel();
            level.setBlockAndUpdate(target, BuiltInRegistries.BLOCK.get(
                    ResourceLocation.parse("machinometry_create:overstress_indicator")).defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                    new BlockHitResult(target.getCenter(), Direction.NORTH, target, false));
        }).join();
        if (tick == 315 || tick == 322) {
            if (!(mc.screen instanceof UiScreen ui)) throw new AssertionError("Expected binary alarm screen");
            var all = new ArrayList<UIComponent>();
            collect(ui.uiRuntime().root(), all);
            if (all.stream().anyMatch(TextField.class::isInstance))
                throw new AssertionError("Binary state editor exposed numeric threshold controls");
            if (tick == 315) Screenshot.grab(mc.gameDirectory, "binary.png", mc.getMainRenderTarget(),
                    message -> System.out.println("RIG " + message));
            else click(ui, all, "Cancel");
        }
        if (tick == 330) {
            if (mc.screen != null) throw new AssertionError("Binary menu did not close");
            server.submit(() -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                var level = player.serverLevel();
                level.setBlockAndUpdate(target, BuiltInRegistries.BLOCK.get(
                        ResourceLocation.parse("machinometry:inventory_gauge")).defaultBlockState());
                level.setBlockAndUpdate(target.east(2), net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState());
                level.setBlockAndUpdate(target.west(2), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
                var panel = (com.nstut.machinometry.api.OffsetPanel) level.getBlockEntity(target);
                if (!panel.bind(target.east(2), Direction.NORTH)) throw new AssertionError("Missing target");
                var held = new ItemStack(net.minecraft.world.item.Items.IRON_INGOT);
                player.setItemInHand(InteractionHand.MAIN_HAND, held);
                player.gameMode.useItemOn(player, level, held, InteractionHand.MAIN_HAND,
                        new BlockHitResult(target.getCenter(), Direction.NORTH, target, false));
            }).join();
        }
        if (tick == 345 || tick == 358 || tick == 360 || tick == 365 || tick == 370 || tick == 373 || tick == 375 || tick == 390) {
            if (!(mc.screen instanceof UiScreen ui)) throw new AssertionError("Missing mount editor");
            var all = new ArrayList<UIComponent>();
            collect(ui.uiRuntime().root(), all);
            switch (tick) {
                case 345 -> click(ui, all, "Target");
                case 358 -> Screenshot.grab(mc.gameDirectory, "target.png", mc.getMainRenderTarget(),
                        message -> System.out.println("RIG " + message));
                case 360 -> {
                    var axes = all.stream().filter(TextField.class::isInstance).map(TextField.class::cast).toList();
                    if (axes.size() != 3 || !"2".equals(axes.getFirst().getValue()))
                        throw new AssertionError("Target offset did not load");
                    axes.getFirst().setValue("-2");
                }
                case 370 -> {
                    if (!mc.player.containerMenu.getSlot(11).getItem().is(net.minecraft.world.item.Items.CHEST))
                        throw new AssertionError("Target icon did not change");
                    Screenshot.grab(mc.gameDirectory, "target-draft.png", mc.getMainRenderTarget(),
                            message -> System.out.println("RIG " + message));
                }
                case 365 -> click(ui, all, "East");
                case 373 -> click(ui, all, "Locate"); // A dirty draft must stay open.
                case 375 -> click(ui, all, "Save target");
                case 390 -> click(ui, all, "Locate");
            }
        }
        if (tick == 395) {
            if (mc.screen != null || mc.player.containerMenu != mc.player.inventoryMenu)
                throw new AssertionError("Locate retained a screen or container");
            mc.player.setYRot(146);
            mc.player.setXRot(5);
        }
        if (tick == 401) Screenshot.grab(mc.gameDirectory, "locate.png", mc.getMainRenderTarget(),
                message -> System.out.println("RIG " + message));
        if (tick == 405) {
            server.submit(() -> {
                var panel = (com.nstut.machinometry.api.OffsetPanel) server.overworld().getBlockEntity(target);
                if (!panel.isOffset() || panel.mount().x() != target.getX() - 2 || panel.mount().face() != Direction.EAST.ordinal())
                    throw new AssertionError("Target edit was lost");
            }).join();
            mc.stop();
        }
    }

    private static void click(UiScreen ui, List<UIComponent> all, String label) {
        var button = all.stream().filter(ButtonWidget.class::isInstance).map(ButtonWidget.class::cast)
                .filter(b -> label.equals(b.getLabel().getString())).findFirst()
                .orElseThrow(() -> new AssertionError("Missing button " + label + " at " + ticks));
        if (button.tooltip() == null) throw new AssertionError("Missing tooltip " + label);
        double x = button.getX() + button.getWidth() / 2.0, y = button.getY() + button.getHeight() / 2.0;
        var root = ui.uiRuntime().root();
        if (button.getY() + button.getHeight() > root.getY() + root.getHeight()
                || button.getX() + button.getWidth() > root.getX() + root.getWidth())
            throw new AssertionError("Clipped button " + label);
        ui.mouseClicked(x, y, 0);
        ui.mouseReleased(x, y, 0);
    }

    private static void checkReload(Minecraft mc, net.minecraft.server.MinecraftServer server) {
        int tick = ++ticks;
        if (tick == 40) server.submit(() -> {
            var world = server.overworld();
            var pos = server.getPlayerList().getPlayers().getFirst().blockPosition().north(3).above();
            var panel = (com.nstut.machinometry.api.OffsetPanel) world.getBlockEntity(pos);
            if (panel == null || !panel.isOffset() || panel.mount().x() != pos.getX()-2 ||
                    panel.mount().face() != Direction.EAST.ordinal() || !panel.canSample(pos.west(2)))
                throw new AssertionError("Link failed after restart " + pos);
            System.out.println("RIG RESTART OK " + pos);
            target = new BlockPos(1039, 71, 1024);
            world.setBlockAndUpdate(target,world.getBlockState(pos));
            world.setBlockAndUpdate(target.east(),net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState());
            var remote = (com.nstut.machinometry.api.OffsetPanel)world.getBlockEntity(target);
            if (!remote.bind(target.east(),Direction.NORTH)) throw new AssertionError("Could not bind");
        }).join();
        if (tick > 40 && tick % 20 == 0 && server.submit(() -> {
            var world = server.overworld();
            if (world.hasChunkAt(target) || world.hasChunkAt(target.east())) return false;
            System.out.println("RIG BOTH CHUNKS UNLOADED");
            world.setBlockAndUpdate(target.east(),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            world.setBlockAndUpdate(target.east(),net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState());
            var restored = (com.nstut.machinometry.api.OffsetPanel)world.getBlockEntity(target);
            if (restored == null || !restored.isOffset() || restored.canSample(target.east()))
                throw new AssertionError("Replacement inherited old link");
            System.out.println("RIG REPLACEMENT REJECTED");
            return true;
        }).join()) mc.stop();
        if (tick > 900) throw new AssertionError("Timed out waiting for natural unload");
    }
}
