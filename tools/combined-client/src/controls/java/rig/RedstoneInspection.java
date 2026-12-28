package rig;

import com.nstut.machinometry.api.ComputerReadings;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = "inspection_rig")
public final class RedstoneInspection {
    private static int ticks;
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
        int tick = ++ticks;
        if (tick == 90 || tick == 180) server.execute(() -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var level = player.serverLevel();
            if (tick == 90) {
                target = player.blockPosition().north(2).above();
                level.setBlockAndUpdate(target, BuiltInRegistries.BLOCK.get(
                        ResourceLocation.parse("machinometry_mekanism:chemical_tank")).defaultBlockState());
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.PAPER));
            player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(target.getCenter(), Direction.SOUTH, target, false));
        });
        if (tick == 120 || tick == 133 || tick == 143 || tick == 149 || tick == 150 || tick == 199 || tick == 205) {
            if (!(mc.screen instanceof UiScreen ui)) throw new AssertionError("Expected OpenUI, got " + mc.screen);
            var all = new ArrayList<UIComponent>();
            collect(ui.uiRuntime().root(), all);
            var fields = all.stream().filter(TextField.class::isInstance).map(TextField.class::cast).toList();
            if (fields.size() != 4 || fields.stream().anyMatch(field -> field.getEditBox().getTextShadow()))
                throw new AssertionError("Expected four shadow-free numeric fields");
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
                for (var c : all) {
                    if (c instanceof Select<?> select && "all".equals(select.getValue())) north(select);
                }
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
            String label = tick == 150 ? "Apply" : tick == 205 ? "Cancel" : "Switch theme";
            var button = all.stream().filter(ButtonWidget.class::isInstance).map(ButtonWidget.class::cast)
                    .filter(b -> label.equals(b.getLabel().getString())).findFirst().orElseThrow();
            double x = button.getX() + button.getWidth() / 2.0, y = button.getY() + button.getHeight() / 2.0;
            if (y >= mc.screen.height || x >= mc.screen.width) throw new AssertionError("Clipped button");
            ui.mouseClicked(x, y, 0);
            ui.mouseReleased(x, y, 0);
        }
        if (tick == 147) Screenshot.grab(mc.gameDirectory, "modes.png", mc.getMainRenderTarget(),
                message -> System.out.println("RIG " + message));
        if (tick == 127 || tick == 141) Screenshot.grab(mc.gameDirectory, tick == 141 ? "controls-light.png" : "controls.png", mc.getMainRenderTarget(),
                message -> System.out.println("RIG " + message));
        if (tick == 170 || tick == 225) {
            if (mc.screen != null || mc.player.containerMenu != mc.player.inventoryMenu)
                throw new AssertionError("Menu did not close");
            String rule = server.submit(() -> ComputerReadings.read(server.overworld().getBlockEntity(target))
                    .get("redstone").toString()).join();
            if (!rule.startsWith(">=80% h=5 north ")) throw new AssertionError("Unexpected rule " + rule);
            System.out.println("RIG redstone " + tick + " " + rule);
            if (tick == 225) mc.stop();
        }
    }

    @SuppressWarnings("unchecked")
    private static void north(Select<?> select) { ((Select<String>) select).setValue("north"); }
}
