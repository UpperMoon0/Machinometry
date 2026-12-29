package com.nstut.machinometry.api;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = "machinometry", value = Dist.CLIENT)
public final class InstrumentTooltip {
    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        InstrumentHelp.append(event.getItemStack(), event.getToolTip(),
                net.minecraft.client.Minecraft.getInstance().hasShiftDown(), false);
    }
}
