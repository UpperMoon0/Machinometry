package com.nstut.machinometry.forge;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.world.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid = "machinometry", value = Side.CLIENT)
public final class ClientSmoke {
    private static boolean started;

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (!Boolean.getBoolean("machinometry.smoke") || event.phase != TickEvent.Phase.END) return;
        Minecraft client = Minecraft.getMinecraft();
        if (MeterSmoke.passed) {
            client.shutdown();
        } else if (!started && client.currentScreen instanceof GuiMainMenu) {
            started = true;
            String name = "Machinometry-" + System.currentTimeMillis();
            client.launchIntegratedServer(name, name, new WorldSettings(101L, GameType.CREATIVE, false, false, WorldType.FLAT));
        }
    }
}
