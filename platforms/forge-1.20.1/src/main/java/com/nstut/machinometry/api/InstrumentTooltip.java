package com.nstut.machinometry.api;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = "machinometry", value = Dist.CLIENT)
public final class InstrumentTooltip {
    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        InstrumentHelp.append(event.getItemStack(), event.getToolTip(),
                net.minecraft.client.gui.screens.Screen.hasShiftDown(), false);
    }
}
