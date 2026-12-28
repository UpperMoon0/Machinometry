package com.nstut.machinometry.api;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;

public final class ProbeClient implements ClientModInitializer {
    public void onInitializeClient() {
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("ponder")) {
            com.nstut.machinometry.ponder.WorkshopScenes.register();
        }
        BlockEntityRendererRegistry.register(ProbeTypes.type, ProbeRenderer<ProbeBlockEntity>::new);
        BlockEntityRendererRegistry.register(ProbeTypes.gauge, ProbeRenderer::new);
        BlockEntityRendererRegistry.register(ProbeTypes.flow, InlineRenderer::new);
    }
}
