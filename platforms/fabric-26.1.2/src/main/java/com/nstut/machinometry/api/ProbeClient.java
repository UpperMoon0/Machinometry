package com.nstut.machinometry.api;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;

public final class ProbeClient implements ClientModInitializer {
    public void onInitializeClient() {
        BlockEntityRendererRegistry.register(ProbeTypes.type, ProbeRenderer<ProbeBlockEntity>::new);
        BlockEntityRendererRegistry.register(ProbeTypes.gauge, ProbeRenderer::new);
    }
}
