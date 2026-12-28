package com.nstut.machinometry.ponder;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(modid = "machinometry", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class PonderClient {
    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        if (ModList.get().isLoaded("create")) event.enqueueWork(WorkshopScenes::register);
    }
}
