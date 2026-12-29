package com.nstut.machinometry.core;

import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.ScreenEvent;

@EventBusSubscriber(modid = "machinometry", value = Dist.CLIENT)
public final class RedstoneScreenEvents {
    @SubscribeEvent
    public static void opening(ScreenEvent.Opening event) {
        if (!(event.getNewScreen() instanceof ContainerScreen chest) || !ModList.get().isLoaded("openui_mc")) return;
        // Replace the pending screen before it is installed. Closing an
        // already visible chest would also close the server's menu.
        var replacement = OpenUiBridge.replacement(chest);
        if (replacement != null) event.setNewScreen(replacement);
    }
}
