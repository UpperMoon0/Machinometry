package com.nstut.machinometry.core;

import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid = "machinometry", value = Dist.CLIENT)
public final class RedstoneScreenEvents {
    @SubscribeEvent
    public static void opening(ScreenEvent.Opening event) {
        if (!(event.getNewScreen() instanceof ContainerScreen chest) || !ModList.get().isLoaded("openui_mc")) return;
        // Replace the pending screen before it is installed. Closing an
        // already visible chest would also close the server's menu.
        // NeoForge passes an explicit shadow flag, bypassing OpenUI's vanilla drawString override.
        var replacement = OpenUiBridge.replacement(chest, field -> field.setTextShadow(false));
        if (replacement != null) event.setNewScreen(replacement);
    }
}
