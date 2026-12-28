package com.nstut.machinometry.api;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "machinometry", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ProbeClient {
    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ProbeTypes.type, ProbeRenderer<ProbeBlockEntity>::new);
        event.registerBlockEntityRenderer(com.nstut.machinometry.neoforge.MachinometryNeoForge.GAUGE_BLOCK_ENTITY.get(), ProbeRenderer::new);
        event.registerBlockEntityRenderer(com.nstut.machinometry.neoforge.MachinometryNeoForge.FLOW_METER_BLOCK_ENTITY.get(), InlineRenderer::new);
    }
}
