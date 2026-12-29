package com.nstut.machinometry.ponder;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "machinometry", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class PonderClient {
    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        if (ModList.get().isLoaded("ponder")) WorkshopScenes.register();
    }
}
