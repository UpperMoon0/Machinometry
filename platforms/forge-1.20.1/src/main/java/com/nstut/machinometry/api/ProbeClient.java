package com.nstut.machinometry.api;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(modid = "machinometry", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ProbeClient {
    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ProbeTypes.type, ProbeRenderer<ProbeBlockEntity>::new);
        event.registerBlockEntityRenderer(com.nstut.machinometry.forge.MachinometryForge.GAUGE_BLOCK_ENTITY.get(), ProbeRenderer::new);
        event.registerBlockEntityRenderer(com.nstut.machinometry.forge.MachinometryForge.FLOW_METER_BLOCK_ENTITY.get(), InlineRenderer::new);
    }
}
