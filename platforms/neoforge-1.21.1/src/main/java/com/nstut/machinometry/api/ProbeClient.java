package com.nstut.machinometry.api;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "machinometry", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ProbeClient {
    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ProbeTypes.type, ProbeRenderer::new);
    }
}
