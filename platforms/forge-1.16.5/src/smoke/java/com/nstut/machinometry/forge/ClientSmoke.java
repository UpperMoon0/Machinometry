package com.nstut.machinometry.forge;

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
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (!Boolean.getBoolean("machinometry.smoke") || event.phase != TickEvent.Phase.END) return;
        Minecraft client = Minecraft.getInstance();
        if (MeterSmoke.passed) {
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
