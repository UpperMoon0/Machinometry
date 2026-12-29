package com.nstut.machinometry.forge;

import com.nstut.machinometry.api.VisualSmoke;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.MainMenuScreen;
import net.minecraft.util.registry.DynamicRegistries;
import net.minecraft.world.*;
import net.minecraft.world.gen.settings.DimensionGeneratorSettings;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "machinometry", value = Dist.CLIENT)
public final class ClientSmoke {
    private static boolean started;
    private static final VisualSmoke inspection = new VisualSmoke();

    private static void capture(Minecraft client, String name) throws java.io.IOException {
        java.io.File file = new java.io.File(name + ".png");
        try (net.minecraft.client.renderer.texture.NativeImage frame = net.minecraft.util.ScreenShotHelper.takeScreenshot(
                client.getWindow().getWidth(), client.getWindow().getHeight(), client.getMainRenderTarget())) {
            frame.writeToFile(file);
        }
    }

    private static boolean inspect(Minecraft client) {
        Object dial = VisualSmoke.display == null || client.level == null ? null
                : client.level.getBlockEntity(VisualSmoke.display);
        return inspection.inspect(dial, client.screen, "ChestScreen", name -> capture(client, name), () -> {
            if (!(client.hitResult instanceof net.minecraft.util.math.BlockRayTraceResult)
                    || !VisualSmoke.display.equals(((net.minecraft.util.math.BlockRayTraceResult) client.hitResult).getBlockPos()))
                throw new AssertionError("Gauge outside crosshair");
            client.player.inventory.selected = 8;
            if (client.player.getMainHandItem().isEmpty())
                throw new AssertionError("Expected a held block when opening the gauge");
            client.gameMode.useItemOn(client.player, client.level, net.minecraft.util.Hand.MAIN_HAND,
                    (net.minecraft.util.math.BlockRayTraceResult) client.hitResult);
        });
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (!Boolean.getBoolean("machinometry.smoke") || event.phase != TickEvent.Phase.END) return;
        Minecraft client = Minecraft.getInstance();
        if (MeterSmoke.passed) {
            if (VisualSmoke.ENABLED && !inspect(client)) return;
            if ("openui".equals(System.getenv("MACHINOMETRY_VISUAL"))) {
                client.screen.keyPressed(client.options.keyInventory.getKey().getValue(), 0, 0);
                if (client.screen != null) throw new AssertionError("Inventory key left settings open");
                System.out.println("MACHINOMETRY_INVENTORY_KEY_PASS");
            }
            client.stop();
        } else if (!started && client.screen instanceof MainMenuScreen) {
            started = true;
            String name = "Machinometry-" + System.currentTimeMillis();
            DynamicRegistries.Impl registries = DynamicRegistries.builtin();
            java.util.Properties settings = new java.util.Properties();
            settings.setProperty("level-seed", "101");
            settings.setProperty("level-type", "flat");
            settings.setProperty("generate-structures", "false");
            client.createLevel(name, new WorldSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL,
                    true, new GameRules(), new net.minecraft.util.datafix.codec.DatapackCodec(
                    java.util.Collections.singletonList("vanilla"), java.util.Collections.emptyList())),
                    registries, DimensionGeneratorSettings.create(registries, settings));
        }
    }
}
